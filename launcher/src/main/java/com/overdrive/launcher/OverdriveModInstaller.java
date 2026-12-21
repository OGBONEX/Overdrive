package com.overdrive.launcher;

import com.google.gson.*;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HexFormat;
import java.util.function.Consumer;

/** Resolves separately published client mods. Never installs a different loader or game version. */
final class OverdriveModInstaller {
    private static final String RELEASE = "https://api.github.com/repos/OGBONEX/Overdrive/releases/tags/fabric-distribution";
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(20)).followRedirects(HttpClient.Redirect.NORMAL).build();

    static void install(Path gameDir, String minecraft, String loader, Consumer<String> progress) throws Exception {
        String normalized = loader.toLowerCase(java.util.Locale.ROOT);
        if (!java.util.Set.of("fabric", "forge", "neoforge", "quilt").contains(normalized)) {
            throw new IOException("Unsupported mod loader: " + loader + ".");
        }
        if (!minecraft.matches("[0-9]+\\.[0-9]+(?:\\.[0-9]+)?")) throw new IOException("Unsupported Minecraft version.");
        String filename = "overdrive-" + normalized + "-" + minecraft + ".jar";
        progress.accept("Checking for compatible OverDrive mod…");
        var request = HttpRequest.newBuilder(URI.create(normalized.equals("fabric") ? RELEASE : "https://api.github.com/repos/OGBONEX/Overdrive/releases/tags/other-loader-distribution")).timeout(Duration.ofSeconds(30))
                .header("Accept", "application/vnd.github+json").header("User-Agent", "OverDrive-Launcher").GET().build();
        var response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() != 200) throw new IOException("No published OverDrive release available (HTTP " + response.statusCode() + ").");
        JsonObject release = JsonParser.parseString(response.body()).getAsJsonObject();
        JsonArray assets = release.getAsJsonArray("assets");
        JsonObject asset = null;
        if (assets != null) for (JsonElement item : assets) {
            JsonObject candidate = item.getAsJsonObject();
            if (filename.equals(candidate.get("name").getAsString())) { asset = candidate; break; }
        }
        if (asset == null) throw new IOException("No OverDrive " + normalized + " build published for Minecraft " + minecraft + ".");
        URI url = URI.create(asset.get("browser_download_url").getAsString());
        if (!"https".equals(url.getScheme()) || !"github.com".equals(url.getHost())
                || !url.getPath().startsWith("/OGBONEX/Overdrive/releases/download/")) throw new IOException("Invalid release URL.");
        String digest = asset.has("digest") && !asset.get("digest").isJsonNull() ? asset.get("digest").getAsString() : "";
        if (!digest.matches("sha256:[a-fA-F0-9]{64}")) throw new IOException("Release asset has no SHA-256 digest.");
        Path mods = gameDir.resolve("mods");
        Files.createDirectories(mods);
        Path destination = mods.resolve(filename);
        if (Files.isRegularFile(destination) && matches(Files.readAllBytes(destination), digest)) return;
        progress.accept("Downloading OverDrive mod for " + minecraft + "…");
        var download = HTTP.send(HttpRequest.newBuilder(url).timeout(Duration.ofMinutes(3)).GET().build(),
                HttpResponse.BodyHandlers.ofInputStream());
        byte[] bytes;
        try (var in = download.body()) {
            if (download.statusCode() != 200) throw new IOException("OverDrive download failed: HTTP " + download.statusCode());
            bytes = in.readNBytes(50_000_001);
        }
        if (bytes.length > 50_000_000 || !matches(bytes, digest)) throw new IOException("OverDrive mod checksum mismatch or size limit exceeded.");
        Path tmp = Files.createTempFile(mods, "overdrive-", ".tmp");
        try {
            Files.write(tmp, bytes);
            Files.move(tmp, destination, StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }

    private static boolean matches(byte[] bytes, String digest) throws Exception {
        return digest.substring(7).equalsIgnoreCase(HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(bytes)));
    }
    private OverdriveModInstaller() {}
}
