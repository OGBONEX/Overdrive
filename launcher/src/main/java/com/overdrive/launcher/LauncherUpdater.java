package com.overdrive.launcher;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import javax.swing.*;
import java.awt.*;
import java.io.*;
import java.net.URI;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.Locale;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

final class LauncherUpdater {
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL).build();
    private static final Path UPDATE_DIR=Path.of(System.getProperty("user.home"),".overdrive","updates");

    static void check(Component parent, boolean automatic) {
        new SwingWorker<JsonObject,Void>() {
            String failure;
            @Override protected JsonObject doInBackground() {
                try {
                    String feedUrl=System.getProperty("astrax.update.feed.url",
                            System.getenv().getOrDefault("ASTRAX_UPDATE_FEED_URL",
                                    "https://raw.githubusercontent.com/OGBONEX/Overdrive/main/updates/latest.json"));
                    URI feedUri=URI.create(feedUrl);
                    if(!"https".equalsIgnoreCase(feedUri.getScheme())||feedUri.getHost()==null||feedUri.getUserInfo()!=null)
                        throw new IOException("The AstraX update feed must use a valid HTTPS URL.");
                    HttpRequest req=HttpRequest.newBuilder(feedUri)
                            .timeout(Duration.ofSeconds(20)).header("Accept","application/json").GET().build();
                    HttpResponse<String> res=HTTP.send(req,HttpResponse.BodyHandlers.ofString());
                    if(res.statusCode()!=200) throw new IOException("Update feed request failed (HTTP "+res.statusCode()+").");
                    JsonObject obj=JsonParser.parseString(res.body()).getAsJsonObject();
                    if(!obj.has("version")) throw new IOException("The update feed is incomplete.");
                    return obj;
                } catch(Exception ex) { failure=ex.getMessage(); return null; }
            }
            @Override protected void done() {
                try {
                    JsonObject update=get();
                    if(update==null) {
                        if(!automatic) JOptionPane.showMessageDialog(parent,failure,"AstraX updates",JOptionPane.WARNING_MESSAGE);
                        return;
                    }
                    String latest=update.get("version").getAsString();
                    if(!latest.matches("[0-9A-Za-z.+_-]{1,64}")) throw new IOException("The update feed contains an invalid version string.");
                    String current=OverdriveLauncher.class.getPackage().getImplementationVersion();
                    if(current==null||current.isBlank()) current="0.1.0-alpha";
                    if(compareVersions(latest,current)<=0) {
                        if(!automatic) JOptionPane.showMessageDialog(parent,"AstraX is up to date ("+current+").","AstraX updates",JOptionPane.INFORMATION_MESSAGE);
                        return;
                    }
                    JsonObject packageInfo=update;
                    String platform=platformKey();
                    if(update.has("downloads")&&update.get("downloads").isJsonObject()){
                        JsonObject downloads=update.getAsJsonObject("downloads");
                        if(!downloads.has(platform)) throw new IOException("No AstraX update package is published for "+platform+".");
                        packageInfo=downloads.getAsJsonObject(platform);
                    }
                    if(!packageInfo.has("downloadUrl")||!packageInfo.has("sha256")) throw new IOException("The update feed has no package for "+platform+".");
                    String expectedHash=packageInfo.get("sha256").getAsString();
                    if(!expectedHash.matches("(?i)[a-f0-9]{64}")) throw new IOException("The update feed contains an invalid SHA-256 digest.");
                    URI downloadUri=URI.create(packageInfo.get("downloadUrl").getAsString());
                    if(!"https".equalsIgnoreCase(downloadUri.getScheme()) || downloadUri.getHost()==null || downloadUri.getUserInfo()!=null)
                        throw new IOException("Update downloads must use a valid HTTPS URL.");
                    String notes=update.has("notes")?update.get("notes").getAsString():"A newer version is available.";
                    int choice=JOptionPane.showConfirmDialog(parent,"AstraX "+latest+" is available.\n\n"+notes+"\n\nDownload and install now?","AstraX update",JOptionPane.YES_NO_OPTION,JOptionPane.INFORMATION_MESSAGE);
                    if(choice==JOptionPane.YES_OPTION) install(parent,latest,downloadUri.toString(),expectedHash);
                } catch(Exception ex) {
                    if(!automatic) JOptionPane.showMessageDialog(parent,"Could not check updates: "+ex.getMessage(),"AstraX updates",JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    private static void install(Component parent,String version,String url,String expectedHash) {
        new SwingWorker<Path,Void>() {
            String failure;
            @Override protected Path doInBackground() {
                Path archive=null;
                try {
                    Files.createDirectories(UPDATE_DIR);
                    URI uri=URI.create(url);
                    if(!"https".equalsIgnoreCase(uri.getScheme())) throw new IOException("Update downloads must use HTTPS.");
                    if(!version.matches("[0-9A-Za-z.+_-]{1,64}") || !expectedHash.matches("(?i)[a-f0-9]{64}"))
                        throw new IOException("Invalid update metadata.");
                    HttpRequest req=HttpRequest.newBuilder(uri).timeout(Duration.ofMinutes(3)).header("Accept","application/zip").GET().build();
                    Path partial=UPDATE_DIR.resolve("launcher-"+version+".zip.part");
                    archive=UPDATE_DIR.resolve("launcher-"+version+".zip");
                    Files.deleteIfExists(partial);
                    HttpResponse<Path> response=HTTP.send(req,HttpResponse.BodyHandlers.ofFile(partial));
                    if(response.statusCode()!=200||!"https".equalsIgnoreCase(response.uri().getScheme())) {
                        Files.deleteIfExists(partial);
                        throw new IOException("Update download failed (HTTP "+response.statusCode()+").");
                    }
                    if(Files.size(partial)>500L*1024*1024) throw new IOException("The update archive is larger than the 500 MB safety limit.");
                    MessageDigest digest=MessageDigest.getInstance("SHA-256");
                    try(InputStream input=Files.newInputStream(partial)){byte[] buffer=new byte[8192];int count;while((count=input.read(buffer))!=-1)digest.update(buffer,0,count);}
                    String actual=hex(digest.digest());
                    if(!actual.equalsIgnoreCase(expectedHash)) {
                        Files.deleteIfExists(partial);
                        throw new IOException("The downloaded update failed SHA-256 verification.");
                    }
                    try { Files.move(partial,archive,StandardCopyOption.REPLACE_EXISTING,StandardCopyOption.ATOMIC_MOVE); }
                    catch(AtomicMoveNotSupportedException ignored) { Files.move(partial,archive,StandardCopyOption.REPLACE_EXISTING); }
                    Path staged=UPDATE_DIR.resolve("staged-"+version);
                    if(Files.exists(staged)) deleteTree(staged);
                    Files.createDirectories(staged);
                    if(isMac())extractMacZip(archive,staged);
                    else extractSafely(archive,staged);
                    Path distribution=findDistribution(staged);
                    if(distribution==null) throw new IOException("The update archive is not a valid AstraX launcher distribution.");
                    if(!isWindows()) makeUnixDistributionExecutable(distribution);
                    Path installRoot=installationRoot();
                    if(installRoot==null) throw new IOException("Automatic replacement is supported when running from the packaged launcher distribution.");
                    Path script=createRestartScript(installRoot,distribution);
                    launchScript(script);
                    return script;
                } catch(Exception ex) { failure=ex.getMessage(); return null; }
            }
            @Override protected void done() {
                try {
                    Path script=get();
                    if(script==null) {
                        JOptionPane.showMessageDialog(parent,"Update could not be installed: "+failure,"AstraX update",JOptionPane.ERROR_MESSAGE);
                    } else {
                        JOptionPane.showMessageDialog(parent,"Update downloaded and verified. AstraX will restart to finish installing it.","AstraX update",JOptionPane.INFORMATION_MESSAGE);
                        System.exit(0);
                    }
                } catch(Exception ex) { JOptionPane.showMessageDialog(parent,"Update failed: "+ex.getMessage(),"AstraX update",JOptionPane.ERROR_MESSAGE); }
            }
        }.execute();
    }

    private static Path installationRoot() {
        try {
            Path jar=Path.of(OverdriveLauncher.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toAbsolutePath();
            if(!jar.toString().toLowerCase(Locale.ROOT).endsWith(".jar")) return null;
            Path root=jar.getParent()==null?null:jar.getParent().getParent();
            if(root!=null&&"Contents".equals(root.getFileName().toString()))root=root.getParent();
            return root!=null && (Files.isRegularFile(root.resolve("AstraX.exe"))
                    || Files.isRegularFile(root.resolve("bin").resolve("launcher.bat"))
                    || Files.isRegularFile(root.resolve("bin").resolve("launcher"))
                    || Files.isRegularFile(root.resolve("Contents").resolve("MacOS").resolve("AstraX")))?root:null;
        } catch(Exception ex) { return null; }
    }

    private static void extractSafely(Path archive,Path target)throws IOException {
        long total=0;
        int entries=0;
        try(ZipInputStream in=new ZipInputStream(Files.newInputStream(archive))) {
            ZipEntry entry;
            while((entry=in.getNextEntry())!=null) {
                if(++entries>20000) throw new IOException("Update archive contains too many entries.");
                String name=entry.getName();
                if(name.isBlank()||name.startsWith("/")||name.startsWith("\\")||name.contains("\\")||name.matches("^[A-Za-z]:.*"))
                    throw new IOException("Unsafe path in update archive.");
                Path relative=Path.of(name).normalize();
                if(relative.isAbsolute() || relative.startsWith("..")) throw new IOException("Unsafe path in update archive.");
                Path out=target.resolve(relative).normalize();
                if(!out.startsWith(target)) throw new IOException("Unsafe path in update archive.");
                if(entry.isDirectory()) Files.createDirectories(out);
                else {
                    Files.createDirectories(out.getParent());
                    try(OutputStream output=Files.newOutputStream(out,StandardOpenOption.CREATE_NEW,StandardOpenOption.WRITE)) {
                        byte[] buffer=new byte[8192];int count;
                        while((count=in.read(buffer))!=-1){total+=count;if(total>500L*1024*1024)throw new IOException("Expanded update archive exceeds the 500 MB safety limit.");output.write(buffer,0,count);}
                    }
                }
                in.closeEntry();
            }
        }
    }

    private static void extractMacZip(Path archive,Path target)throws Exception {
        long total=0;
        int entries=0;
        try(java.util.zip.ZipFile zip=new java.util.zip.ZipFile(archive.toFile())) {
            var all=zip.entries();
            while(all.hasMoreElements()) {
                java.util.zip.ZipEntry entry=all.nextElement();
                if(++entries>30000)throw new IOException("Update archive contains too many entries.");
                String name=entry.getName();
                if(name.isBlank()||name.startsWith("/")||name.startsWith("\\")||name.contains("\\")||name.matches("^[A-Za-z]:.*"))
                    throw new IOException("Unsafe path in macOS update archive.");
                Path relative=Path.of(name).normalize(),output=target.resolve(relative).normalize();
                if(relative.isAbsolute()||relative.startsWith("..")||!output.startsWith(target.normalize()))
                    throw new IOException("Unsafe path in macOS update archive.");
                if(!entry.isDirectory()) {
                    try(InputStream input=zip.getInputStream(entry)) {
                        byte[] buffer=new byte[8192];
                        int count;
                        while((count=input.read(buffer))!=-1) {
                            total+=count;
                            if(total>500L*1024*1024)
                                throw new IOException("Expanded update archive exceeds the 500 MB safety limit.");
                        }
                    }
                }
            }
        }
        Process ditto=new ProcessBuilder("/usr/bin/ditto","-x","-k",archive.toString(),target.toString()).redirectErrorStream(true).start();
        if(!ditto.waitFor(5,java.util.concurrent.TimeUnit.MINUTES)){ditto.destroyForcibly();throw new IOException("macOS update extraction timed out.");}
        if(ditto.exitValue()!=0)throw new IOException("macOS could not extract the update package.");
    }

    private static void makeUnixDistributionExecutable(Path distribution)throws IOException {
        Path launcher=distribution.resolve("bin/launcher");
        if(Files.isRegularFile(launcher)&&!launcher.toFile().setExecutable(true,true))
            throw new IOException("Could not mark the updated launcher start script as executable.");
        Path java=distribution.resolve("runtime/bin/java");
        if(Files.isRegularFile(java)&&!java.toFile().setExecutable(true,true))
            throw new IOException("Could not mark the bundled Java runtime as executable.");
        if(!Files.isRegularFile(launcher)&&!Files.isRegularFile(distribution.resolve("Contents/MacOS/AstraX")))
            throw new IOException("The update package is missing its Unix launcher entry point.");
    }

    private static Path findDistribution(Path staged)throws IOException {
        try(var paths=Files.walk(staged,5)) {
            return paths.filter(Files::isDirectory).filter(p ->
                    Files.isRegularFile(p.resolve("AstraX.exe"))
                    || Files.isRegularFile(p.resolve("bin").resolve("launcher.bat"))
                    || Files.isRegularFile(p.resolve("bin").resolve("launcher"))
                    || Files.isRegularFile(p.resolve("Contents").resolve("MacOS").resolve("AstraX")))
                    .findFirst().orElse(null);
        }
    }

    private static Path createRestartScript(Path target,Path staged)throws IOException {
        long pid=ProcessHandle.current().pid();
        Path script=UPDATE_DIR.resolve(isWindows()?"apply-update.ps1":"apply-update.sh");
        String t=target.toAbsolutePath().toString(), s=staged.toAbsolutePath().toString(), backup=t+".old";
        if(isWindows()) {
            String launcher=Files.isRegularFile(staged.resolve("AstraX.exe"))?"AstraX.exe":"bin\\launcher.bat";
            String body="$ErrorActionPreference = 'Stop'\r\n"
                    +"while (Get-Process -Id "+pid+" -ErrorAction SilentlyContinue) { Start-Sleep -Milliseconds 500 }\r\n"
                    +"$target = '"+powershellQuote(t)+"'\r\n$staged = '"+powershellQuote(s)+"'\r\n$backup = '"+powershellQuote(backup)+"'\r\n"
                    +"if (Test-Path -LiteralPath $backup) { Remove-Item -LiteralPath $backup -Recurse -Force }\r\n"
                    +"Move-Item -LiteralPath $target -Destination $backup\r\n"
                    +"try { Move-Item -LiteralPath $staged -Destination $target } catch { Move-Item -LiteralPath $backup -Destination $target; throw }\r\n"
                    +"Start-Process -FilePath (Join-Path $target '"+powershellQuote(launcher)+"')\r\n"
                    +"Start-Sleep -Seconds 2\r\nif (Test-Path -LiteralPath $backup) { Remove-Item -LiteralPath $backup -Recurse -Force }\r\n";
            Files.writeString(script,body);
        } else {
            String launcher=Files.isRegularFile(staged.resolve("Contents").resolve("MacOS").resolve("AstraX"))
                    ?t+"/Contents/MacOS/AstraX":t+"/bin/launcher";
            String body="#!/bin/sh\nwhile kill -0 "+pid+" 2>/dev/null; do sleep 1; done\n"
                    +"rm -rf "+shellQuote(backup)+"\n"
                    +"mv "+shellQuote(t)+" "+shellQuote(backup)+"\n"
                    +"if ! mv "+shellQuote(s)+" "+shellQuote(t)+"; then mv "+shellQuote(backup)+" "+shellQuote(t)+"; exit 1; fi\n"
                    +"nohup "+shellQuote(launcher)+" >/dev/null 2>&1 &\n"
                    +"rm -rf "+shellQuote(backup)+"\n";
            Files.writeString(script,body);
            script.toFile().setExecutable(true);
        }
        return script;
    }

    private static String powershellQuote(String value){return value.replace("'","''");}

    private static void launchScript(Path script)throws IOException {
        if(isWindows()) new ProcessBuilder("powershell.exe","-NoProfile","-ExecutionPolicy","Bypass","-File",script.toString()).start();
        else new ProcessBuilder("sh","-c","nohup "+shellQuote(script.toString())+" >/dev/null 2>&1 &").start();
    }
    private static String shellQuote(String value){return "'"+value.replace("'","'\\''")+"'";}
    private static String platformKey() {
        String os=System.getProperty("os.name","").toLowerCase(Locale.ROOT);
        String arch=System.getProperty("os.arch","").toLowerCase(Locale.ROOT);
        String platform=os.contains("win")?"windows":os.contains("mac")||os.contains("darwin")?"macos":os.contains("linux")?"linux":"unknown";
        String architecture=arch.equals("aarch64")||arch.equals("arm64")?"arm64":"x64";
        if("macos".equals(platform)&&"x64".equals(architecture))return "macos-intel-x64";
        return platform+"-"+architecture;
    }
    private static boolean isMac(){String os=System.getProperty("os.name","").toLowerCase(Locale.ROOT);return os.contains("mac")||os.contains("darwin");}
    private static boolean isWindows(){return System.getProperty("os.name","").toLowerCase(Locale.ROOT).contains("win");}
    private static String hex(byte[] bytes){StringBuilder b=new StringBuilder();for(byte x:bytes)b.append(String.format("%02x",x));return b.toString();}
    private static int compareVersions(String a,String b) {
        String[] x=a.split("[-+]",2)[0].split("\\."), y=b.split("[-+]",2)[0].split("\\.");
        for(int i=0;i<Math.max(x.length,y.length);i++) {
            int left=i<x.length?parseNumber(x[i]):0, right=i<y.length?parseNumber(y[i]):0;
            if(left!=right)return Integer.compare(left,right);
        }
        return a.equals(b)?0:(a.contains("-")?-1:b.contains("-")?1:0);
    }
    private static int parseNumber(String s){try{return Integer.parseInt(s);}catch(Exception ex){return 0;}}
    private static void deleteTree(Path path)throws IOException {
        if(!Files.exists(path))return;
        try(var paths=Files.walk(path)){for(Path p:paths.sorted(java.util.Comparator.reverseOrder()).toList())Files.deleteIfExists(p);}
    }
    private LauncherUpdater(){}
}
