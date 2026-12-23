package com.overdrive.launcher;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.nio.file.attribute.PosixFilePermission;
import java.time.Duration;
import java.util.*;
import java.util.zip.GZIPInputStream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/** Downloads and manages matching Temurin JREs for Minecraft versions. */
final class JavaRuntimeManager {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .followRedirects(HttpClient.Redirect.NORMAL)
            .connectTimeout(Duration.ofSeconds(20)).build();

    private JavaRuntimeManager() {}

    static String ensure(int major, Path runtimes, java.util.function.Consumer<String> progress) throws Exception {
        if (major < 8 || major > 99) throw new IOException("Minecraft requested an unsupported Java version: " + major);
        String os = osName();
        String arch = architecture();
        Path target = runtimes.resolve("temurin-" + major + "-" + os + "-" + arch).toAbsolutePath().normalize();
        Path executable = findJava(target);
        if (executable != null) {
            try { return validate(executable.toString(), major); }
            catch (Exception ignored) { deleteTree(target); }
        }

        Files.createDirectories(runtimes);
        Path staging = runtimes.resolve(".runtime-" + UUID.randomUUID()).normalize();
        Path archive = runtimes.resolve(".runtime-" + UUID.randomUUID() + (os.equals("windows") ? ".zip" : ".tar.gz"));
        try {
            progress.accept("Finding Java " + major + " runtime");
            String query = "https://api.adoptium.net/v3/assets/latest/" + major
                    + "/hotspot?architecture=" + arch + "&heap_size=normal&image_type=jre&jvm_impl=hotspot&os="
                    + os + "&vendor=eclipse";
            HttpRequest request = HttpRequest.newBuilder(URI.create(query)).timeout(Duration.ofSeconds(30)).GET().build();
            HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) throw new IOException("Java runtime service returned HTTP " + response.statusCode());
            JsonArray assets = JsonParser.parseString(response.body()).getAsJsonArray();
            if (assets.isEmpty()) throw new IOException("No Java " + major + " runtime is available for " + os + " " + arch);
            JsonObject binary = assets.get(0).getAsJsonObject().getAsJsonObject("binary");
            JsonObject pkg = binary.getAsJsonObject("package");
            String url = pkg.get("link").getAsString();
            if (!url.startsWith("https://")) throw new IOException("Java runtime download did not use HTTPS");

            progress.accept("Downloading Java " + major + " runtime");
            download(url, archive, progress);
            Files.createDirectories(staging);
            progress.accept("Installing Java " + major + " runtime");
            if (os.equals("windows")) extractZip(archive, staging);
            else extractTarGz(archive, staging);

            Path installedJava = findJava(staging);
            if (installedJava == null) throw new IOException("The downloaded Java runtime did not contain a Java executable");
            makeExecutable(installedJava);
            try { Files.move(staging, target, StandardCopyOption.ATOMIC_MOVE); }
            catch (AtomicMoveNotSupportedException ex) { Files.move(staging, target); }
            Path finalJava = target.resolve(staging.relativize(installedJava));
            progress.accept("Checking Java " + major + " runtime");
            return validate(finalJava.toString(), major);
        } finally {
            Files.deleteIfExists(archive);
            if (Files.exists(staging)) deleteTree(staging);
        }
    }

    static String validate(String configured, int requiredMajor) throws Exception {
        Path javaExecutable = Path.of(configured).toAbsolutePath().normalize();
        if (!Files.isRegularFile(javaExecutable)) throw new IOException("Java executable was not found: " + javaExecutable);
        Process process = new ProcessBuilder(javaExecutable.toString(), "-version").redirectErrorStream(true).start();
        String output;
        try (InputStream in = process.getInputStream()) {
            output = new String(in.readAllBytes(), StandardCharsets.UTF_8);
        }
        if (!process.waitFor(15, java.util.concurrent.TimeUnit.SECONDS)) {
            process.destroyForcibly();
            throw new IOException("Java version check timed out.");
        }
        if (process.exitValue() != 0) throw new IOException("The selected Java executable could not run: " + output.trim());
        java.util.regex.Matcher matcher = java.util.regex.Pattern
                .compile("(?:version\\s+\"|openjdk\\s+)(1\\.)?(\\d+)", java.util.regex.Pattern.CASE_INSENSITIVE)
                .matcher(output);
        if (!matcher.find()) throw new IOException("Could not determine the selected Java version: " + output.trim());
        int actual = Integer.parseInt(matcher.group(2));
        if (actual != requiredMajor) {
            throw new IOException("Minecraft requires Java " + requiredMajor + ", but the selected runtime is Java " + actual
                    + ". Clear the custom Java executable in Settings to let AstraX install the correct runtime.");
        }
        return javaExecutable.toString();
    }

    private static void download(String url, Path destination, java.util.function.Consumer<String> progress) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(10)).GET().build();
        HttpResponse<InputStream> response = HTTP.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) throw new IOException("Java download failed: HTTP " + response.statusCode());
        long total = response.headers().firstValueAsLong("Content-Length").orElse(-1);
        try (InputStream in = response.body(); OutputStream out = Files.newOutputStream(destination)) {
            byte[] buffer = new byte[65536];
            long received = 0;
            int n;
            while ((n = in.read(buffer)) != -1) {
                out.write(buffer, 0, n);
                received += n;
                if (total > 0) progress.accept("Downloading Java " + (int)Math.min(100, received * 100.0 / total) + "%");
            }
        }
    }

    private static void extractZip(Path archive, Path root) throws IOException {
        try (ZipInputStream zip = new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while ((entry = zip.getNextEntry()) != null) {
                Path output = safe(root, entry.getName());
                if (entry.isDirectory()) Files.createDirectories(output);
                else {
                    Files.createDirectories(output.getParent());
                    Files.copy(zip, output, StandardCopyOption.REPLACE_EXISTING);
                }
                zip.closeEntry();
            }
        }
    }

    private static void extractTarGz(Path archive, Path root) throws IOException {
        try (InputStream in = new GZIPInputStream(Files.newInputStream(archive))) {
            byte[] header = new byte[512];
            while (readBlock(in, header)) {
                if (allZero(header)) break;
                String name = cString(header, 0, 100);
                String prefix = cString(header, 345, 155);
                if (!prefix.isEmpty()) name = prefix + "/" + name;
                long size = parseOctal(header, 124, 12);
                int type = header[156] & 255;
                Path output = safe(root, name);
                if (type == 0 || type == '0') {
                    Files.createDirectories(output.getParent());
                    try (OutputStream out = Files.newOutputStream(output)) { copyExactly(in, out, size); }
                } else if (type == '5') {
                    skipExactly(in, size);
                    Files.createDirectories(output);
                } else if (type == '2') {
                    skipExactly(in, size);
                    String linkName = cString(header, 157, 100);
                    Path link = Path.of(linkName);
                    Path resolved = output.getParent().resolve(link).normalize();
                    if (link.isAbsolute() || !resolved.startsWith(root.normalize()))
                        throw new IOException("Unsafe symbolic link in Java runtime archive");
                    Files.createDirectories(output.getParent());
                    Files.createSymbolicLink(output, link);
                } else if (type == '1') {
                    skipExactly(in, size);
                    String linkName = cString(header, 157, 100);
                    Path link = safe(root, linkName);
                    if (!Files.exists(link)) throw new IOException("Invalid hard link in Java runtime archive");
                    Files.createDirectories(output.getParent());
                    Files.createLink(output, link);
                } else {
                    skipExactly(in, size);
                }
                long padding = (512 - (size % 512)) % 512;
                skipExactly(in, padding);
            }
        }
    }

    private static Path safe(Path root, String name) throws IOException {
        Path relative = Path.of(name.replace('\\', '/'));
        Path output = root.resolve(relative).normalize();
        if (relative.isAbsolute() || !output.startsWith(root.normalize())) throw new IOException("Unsafe path in Java runtime archive");
        return output;
    }

    private static Path findJava(Path root) throws IOException {
        if (!Files.isDirectory(root)) return null;
        String executable = System.getProperty("os.name").toLowerCase(Locale.ROOT).contains("win") ? "java.exe" : "java";
        try (var paths = Files.walk(root)) {
            return paths.filter(Files::isRegularFile)
                    .filter(p -> p.getFileName().toString().equalsIgnoreCase(executable))
                    .filter(p -> p.getParent() != null && p.getParent().getFileName().toString().equalsIgnoreCase("bin"))
                    .findFirst().orElse(null);
        }
    }

    private static void makeExecutable(Path file) {
        try {
            Files.setPosixFilePermissions(file, Set.of(PosixFilePermission.OWNER_READ, PosixFilePermission.OWNER_WRITE,
                    PosixFilePermission.OWNER_EXECUTE, PosixFilePermission.GROUP_READ, PosixFilePermission.GROUP_EXECUTE,
                    PosixFilePermission.OTHERS_READ, PosixFilePermission.OTHERS_EXECUTE));
        } catch (Exception ignored) { file.toFile().setExecutable(true, false); }
    }

    private static boolean readBlock(InputStream in, byte[] block) throws IOException {
        int offset = 0;
        while (offset < block.length) {
            int n = in.read(block, offset, block.length - offset);
            if (n < 0) {
                if (offset == 0) return false;
                throw new EOFException("Truncated Java runtime archive");
            }
            offset += n;
        }
        return true;
    }

    private static boolean allZero(byte[] bytes) {
        for (byte value : bytes) if (value != 0) return false;
        return true;
    }

    private static String cString(byte[] bytes, int offset, int length) {
        int end = offset;
        while (end < offset + length && bytes[end] != 0) end++;
        return new String(bytes, offset, end - offset, StandardCharsets.UTF_8);
    }

    private static long parseOctal(byte[] bytes, int offset, int length) throws IOException {
        String value = cString(bytes, offset, length).trim();
        if (value.isEmpty()) return 0;
        try { return Long.parseLong(value, 8); }
        catch (NumberFormatException ex) { throw new IOException("Invalid Java archive entry size", ex); }
    }

    private static void copyExactly(InputStream in, OutputStream out, long size) throws IOException {
        byte[] buffer = new byte[65536];
        long remaining = size;
        while (remaining > 0) {
            int n = in.read(buffer, 0, (int)Math.min(buffer.length, remaining));
            if (n < 0) throw new EOFException("Truncated Java runtime archive");
            out.write(buffer, 0, n);
            remaining -= n;
        }
    }

    private static void skipExactly(InputStream in, long size) throws IOException {
        long remaining = size;
        while (remaining > 0) {
            long skipped = in.skip(remaining);
            if (skipped <= 0) {
                if (in.read() < 0) throw new EOFException("Truncated Java runtime archive");
                skipped = 1;
            }
            remaining -= skipped;
        }
    }

    private static String osName() {
        String os = System.getProperty("os.name").toLowerCase(Locale.ROOT);
        if (os.contains("win")) return "windows";
        if (os.contains("mac") || os.contains("darwin")) return "mac";
        if (os.contains("linux")) return "linux";
        throw new IllegalStateException("Automatic Java installation is not supported on " + os);
    }

    private static String architecture() {
        String arch = System.getProperty("os.arch").toLowerCase(Locale.ROOT);
        if (arch.equals("amd64") || arch.equals("x86_64") || arch.equals("x64")) return "x64";
        if (arch.equals("aarch64") || arch.equals("arm64")) return "aarch64";
        if (arch.startsWith("arm")) return "arm";
        throw new IllegalStateException("Automatic Java installation is not supported for CPU architecture " + arch);
    }

    private static void deleteTree(Path root) throws IOException {
        if (!Files.exists(root)) return;
        try (var paths = Files.walk(root)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) Files.deleteIfExists(path);
        }
    }
}
