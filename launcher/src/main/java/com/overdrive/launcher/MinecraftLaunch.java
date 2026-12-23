package com.overdrive.launcher;

import com.google.gson.*;
import java.io.*;
import java.net.*;
import java.net.http.*;
import java.nio.file.*;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.*;
import java.util.function.Consumer;
import java.util.zip.*;

/** Official Mojang release installer and native process launcher (vanilla). */
final class MinecraftLaunch {
    private static final Gson JSON = new Gson();
    private static final HttpClient HTTP = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(20)).build();
    private static final String MANIFEST = "https://piston-meta.mojang.com/mc/game/version_manifest_v2.json";
    private static String os() { String s=System.getProperty("os.name").toLowerCase(Locale.ROOT); return s.contains("win")?"windows":s.contains("mac")?"osx":"linux"; }
    private static String str(JsonObject o,String k,String d){return o.has(k)&&!o.get(k).isJsonNull()?o.get(k).getAsString():d;}
    private static JsonObject json(String url) throws Exception {return JsonParser.parseString(new String(get(url),java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();}
    private static byte[] get(String url) throws Exception {
        if(!url.startsWith("https://")) throw new IOException("HTTPS required");
        var r=HTTP.send(HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(3)).GET().build(),HttpResponse.BodyHandlers.ofByteArray());
        if(r.statusCode()!=200)throw new IOException("Download failed: HTTP "+r.statusCode());
        return r.body();
    }
    private static String hash(byte[] bytes) throws Exception {return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(bytes));}
    private static Path safe(Path root,String relative) throws IOException {
        Path p=root.resolve(relative).normalize();
        if(!p.startsWith(root.normalize())||Path.of(relative).isAbsolute())throw new IOException("Invalid download path");
        return p;
    }
    private static void download(Path file,String url,String sha,Consumer<String> progress) throws Exception {
        if(Files.isRegularFile(file)&&(sha.isEmpty()||hash(Files.readAllBytes(file)).equalsIgnoreCase(sha)))return;
        Files.createDirectories(file.getParent());
        Path tmp=Files.createTempFile(file.getParent(),"download-",".tmp");
        try {
            HttpRequest request=HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofMinutes(5)).GET().build();
            HttpResponse<InputStream> response=HTTP.send(request,HttpResponse.BodyHandlers.ofInputStream());
            if(response.statusCode()!=200)throw new IOException("Download failed: HTTP "+response.statusCode()+" ("+file.getFileName()+")");
            long total=response.headers().firstValueAsLong("Content-Length").orElse(-1), received=0,last=0;
            try(InputStream in=response.body();OutputStream out=Files.newOutputStream(tmp)) {
                byte[] buffer=new byte[65536];int n;
                while((n=in.read(buffer))!=-1) {
                    out.write(buffer,0,n);received+=n;long now=System.nanoTime();
                    if(now-last>150_000_000L) {
                        String detail=total>0?file.getFileName()+" · "+(int)Math.min(100,received*100.0/total)+"%":"Downloading "+file.getFileName()+"…";
                        progress.accept(detail);last=now;
                    }
                }
            }
            if(!sha.isEmpty()&&!hash(Files.readAllBytes(tmp)).equalsIgnoreCase(sha))throw new IOException("Checksum mismatch: "+file.getFileName());
            Files.move(tmp,file,StandardCopyOption.REPLACE_EXISTING);
        } finally { Files.deleteIfExists(tmp); }
    }
    private static boolean allowed(JsonObject item){
        if(!item.has("rules"))return true;
        boolean result=false;
        for(JsonElement e:item.getAsJsonArray("rules")){
            JsonObject rule=e.getAsJsonObject();boolean match=true;
            if(rule.has("os")){JsonObject o=rule.getAsJsonObject("os");
                if(o.has("name")&&!os().equals(o.get("name").getAsString()))match=false;
                if(o.has("arch")&&!System.getProperty("os.arch").matches(o.get("arch").getAsString()))match=false;
                if(o.has("version")&&!System.getProperty("os.version").matches(o.get("version").getAsString()))match=false;
            }
            if(rule.has("features"))for(var f:rule.getAsJsonObject("features").entrySet())if(f.getValue().getAsBoolean())match=false;
            if(match)result="allow".equals(str(rule,"action",""));
        }return result;
    }
    static Process launch(String version,Path game,Path cache,String javaPath,int memory,String customJvmArgs,String username,String uuid,String token,Consumer<String> progress) throws Exception {
        return prepare(version,game,cache,javaPath,memory,customJvmArgs,username,uuid,token,true,progress);
    }

    static void install(String version,Path game,Path cache,String javaPath,int memory,String customJvmArgs,Consumer<String> progress) throws Exception {
        prepare(version,game,cache,javaPath,memory,customJvmArgs,"AstraX","00000000000000000000000000000000","",false,progress);
    }

    private static Process prepare(String version,Path game,Path cache,String javaPath,int memory,String customJvmArgs,String username,String uuid,String token,boolean startGame,Consumer<String> progress) throws Exception {
        if(startGame&&(token==null||token.isBlank()))throw new IOException("Sign in to Minecraft first.");
        if(!version.matches("[A-Za-z0-9._+-]+"))throw new IOException("Invalid version");
        progress.accept("Loading version manifest");
        JsonObject entry=null;
        for(JsonElement e:json(MANIFEST).getAsJsonArray("versions")){JsonObject o=e.getAsJsonObject();if(version.equals(str(o,"id",""))){entry=o;break;}}
        if(entry==null)throw new IOException("Official version not found: "+version);
        JsonObject meta=json(entry.get("url").getAsString());
        int requiredJava=meta.has("javaVersion")?meta.getAsJsonObject("javaVersion").get("majorVersion").getAsInt():8;
        String javaExe=javaPath==null||javaPath.isBlank()?JavaRuntimeManager.ensure(requiredJava,cache.resolve("runtimes"),progress):JavaRuntimeManager.validate(javaPath,requiredJava);
        JsonObject loaderProfile=null;
        String loaderType="Vanilla";
        Path instanceMetadata=game.getParent()==null?null:game.getParent().resolve("instance.json");
        if(instanceMetadata!=null&&Files.isRegularFile(instanceMetadata))try{
            loaderType=str(JsonParser.parseString(Files.readString(instanceMetadata)).getAsJsonObject(),"loader","Vanilla");
        }catch(Exception ignored){}
        Path profiles=game.resolve("versions");
        if(Files.isDirectory(profiles))try(var dirs=Files.list(profiles)){
            for(Path p:dirs.filter(Files::isDirectory).sorted().toList()){
                String id=p.getFileName().toString();
                Path profile=p.resolve(id+".json");
                if(!Files.isRegularFile(profile))continue;
                JsonObject candidate;
                try{candidate=JsonParser.parseString(Files.readString(profile)).getAsJsonObject();}catch(Exception ignored){continue;}
                if(!version.equals(str(candidate,"inheritsFrom","")))continue;
                String normalized=id.toLowerCase(Locale.ROOT);
                boolean matches=switch(loaderType.toLowerCase(Locale.ROOT)){
                    case "fabric" -> normalized.startsWith("fabric-loader-");
                    case "forge" -> normalized.contains("forge")&&!normalized.contains("neoforge");
                    case "neoforge" -> normalized.contains("neoforge");
                    case "quilt" -> normalized.startsWith("quilt-loader-");
                    default -> false;
                };
                if(matches)loaderProfile=candidate;
            }
        }
        if(!"Vanilla".equalsIgnoreCase(loaderType)&&loaderProfile==null)
            throw new IOException("The "+loaderType+" profile for Minecraft "+version+" was not found. Reinstall the loader from the instance manager.");
        Files.createDirectories(game);Files.createDirectories(cache);
        Path versionDir=safe(cache.resolve("versions"),version);
        JsonObject client=meta.getAsJsonObject("downloads").getAsJsonObject("client");
        Path jar=versionDir.resolve(version+".jar");
        progress.accept("Downloading Minecraft");
        download(jar,client.get("url").getAsString(),str(client,"sha1",""),progress);
        Path libraries=cache.resolve("libraries"), natives=versionDir.resolve("natives-"+UUID.randomUUID());
        Files.createDirectories(natives);
        List<String> cp=new ArrayList<>();
        progress.accept("Preparing libraries");
        for(JsonElement e:meta.getAsJsonArray("libraries")){
            JsonObject lib=e.getAsJsonObject();if(!allowed(lib)||!lib.has("downloads"))continue;
            JsonObject downloads=lib.getAsJsonObject("downloads");
            if(downloads.has("artifact")){
                JsonObject a=downloads.getAsJsonObject("artifact");Path file=safe(libraries,a.get("path").getAsString());
                download(file,a.get("url").getAsString(),str(a,"sha1",""),progress);cp.add(file.toString());
            }
            extractNativeClassifier(lib,libraries,natives,progress);
        }
        if(loaderProfile!=null){
            progress.accept("Preparing "+loaderType+" libraries");
            if(loaderProfile.has("libraries"))for(JsonElement e:loaderProfile.getAsJsonArray("libraries")){
                JsonObject lib=e.getAsJsonObject();if(!allowed(lib))continue;
                Path file=prepareLoaderLibrary(lib,libraries,game,progress);
                if(file!=null)cp.add(file.toString());
                extractNativeClassifier(lib,libraries,natives,progress);
            }
        }
        cp.add(jar.toString());
        progress.accept("Preparing game assets");
        JsonObject index=meta.getAsJsonObject("assetIndex");
        String indexId=index.get("id").getAsString();
        Path assets=cache.resolve("assets"), indexFile=safe(assets.resolve("indexes"),indexId+".json");
        download(indexFile,index.get("url").getAsString(),str(index,"sha1",""),progress);
        JsonObject objects=JsonParser.parseString(Files.readString(indexFile)).getAsJsonObject().getAsJsonObject("objects");
        int count=0;
        for(var obj:objects.entrySet()){
            String h=obj.getValue().getAsJsonObject().get("hash").getAsString();
            if(!h.matches("[a-f0-9]{40}"))throw new IOException("Invalid asset hash");
            String rel=h.substring(0,2)+"/"+h;
            download(safe(assets.resolve("objects"),rel),"https://resources.download.minecraft.net/"+rel,h,progress);
            if(++count%100==0)progress.accept("Preparing assets: "+count+" / "+objects.size());
        }
        Map<String,String> vars=new HashMap<>();
        vars.put("auth_player_name",username);vars.put("auth_uuid",uuid);vars.put("auth_access_token",token);
        vars.put("auth_session",token);vars.put("user_type","msa");vars.put("user_properties","{}");
        vars.put("version_name",loaderProfile==null?version:str(loaderProfile,"id",version));vars.put("version_type",str(meta,"type","release"));
        vars.put("game_directory",game.toAbsolutePath().toString());vars.put("assets_root",assets.toAbsolutePath().toString());
        vars.put("assets_index_name",indexId);vars.put("natives_directory",natives.toAbsolutePath().toString());
        vars.put("launcher_name","OverDrive");vars.put("launcher_version","0.1.0");
        vars.put("classpath",String.join(File.pathSeparator,cp));vars.put("classpath_separator",File.pathSeparator);
        vars.put("library_directory",libraries.toAbsolutePath().toString());vars.put("clientid","");vars.put("auth_xuid","");
        List<String> cmd=new ArrayList<>();cmd.add(javaExe);cmd.add("-Xmx"+Math.max(2,memory)+"G");
        cmd.addAll(splitArguments(customJvmArgs));
        if(!meta.has("arguments"))throw new IOException("This version uses unsupported legacy arguments.");
        JsonObject args=meta.getAsJsonObject("arguments");
        append(cmd,args.getAsJsonArray("jvm"),vars);
        if(loaderProfile!=null&&loaderProfile.has("arguments")){
            JsonObject extra=loaderProfile.getAsJsonObject("arguments");
            if(extra.has("jvm"))append(cmd,extra.getAsJsonArray("jvm"),vars);
        }
        cmd.add(loaderProfile==null?meta.get("mainClass").getAsString():str(loaderProfile,"mainClass",meta.get("mainClass").getAsString()));
        if(loaderProfile!=null&&loaderProfile.has("minecraftArguments")) {
            for(String argument:splitArguments(loaderProfile.get("minecraftArguments").getAsString()))add(cmd,argument,vars);
        } else {
            append(cmd,args.getAsJsonArray("game"),vars);
            if(loaderProfile!=null&&loaderProfile.has("arguments")){
                JsonObject extra=loaderProfile.getAsJsonObject("arguments");
                if(extra.has("game"))append(cmd,extra.getAsJsonArray("game"),vars);
            }
        }
        if(!startGame){progress.accept("Game files installed successfully");return null;}
        progress.accept("Starting Minecraft");
        ProcessBuilder pb=new ProcessBuilder(cmd).directory(game.toFile()).redirectErrorStream(true);
        Files.createDirectories(game.resolve("logs"));
        pb.redirectOutput(ProcessBuilder.Redirect.appendTo(game.resolve("logs/overdrive-launch.log").toFile()));
        return pb.start();
    }
    private static Path prepareLoaderLibrary(JsonObject lib,Path libraries,Path game,Consumer<String> progress)throws Exception {
        if(lib.has("downloads")&&lib.getAsJsonObject("downloads").has("artifact")) {
            JsonObject artifact=lib.getAsJsonObject("downloads").getAsJsonObject("artifact");
            String relative=str(artifact,"path","");
            if(relative.isBlank())throw new IOException("Loader library has no artifact path.");
            Path file=safe(libraries,relative);
            String url=str(artifact,"url","");
            if(!url.isBlank())download(file,url,str(artifact,"sha1",""),progress);
            else {
                Path installed=safe(game.resolve("libraries"),relative);
                if(!Files.isRegularFile(file)&&Files.isRegularFile(installed)) {
                    Files.createDirectories(file.getParent());
                    Files.copy(installed,file,StandardCopyOption.REPLACE_EXISTING);
                }
                if(!Files.isRegularFile(file))throw new IOException("Missing generated loader library: "+relative);
            }
            return file;
        }
        String[] parts=str(lib,"name","").split(":");
        if(parts.length<3)return null;
        String relative=parts[0].replace('.','/')+"/"+parts[1]+"/"+parts[2]+"/"+parts[1]+"-"+parts[2]+(parts.length>3?"-"+parts[3]:"")+".jar";
        Path file=safe(libraries,relative);
        Path installed=safe(game.resolve("libraries"),relative);
        if(!Files.isRegularFile(file)&&Files.isRegularFile(installed)) {
            Files.createDirectories(file.getParent());
            Files.copy(installed,file,StandardCopyOption.REPLACE_EXISTING);
        }
        if(!Files.isRegularFile(file)) {
            String base=str(lib,"url","https://libraries.minecraft.net/");
            if(!base.endsWith("/"))base+="/";
            download(file,base+relative,"",progress);
        }
        return file;
    }

    private static void extractNativeClassifier(JsonObject lib,Path libraries,Path natives,Consumer<String> progress)throws Exception {
        if(!lib.has("natives")||!lib.has("downloads")||!lib.getAsJsonObject("downloads").has("classifiers"))return;
        String classifier=str(lib.getAsJsonObject("natives"),os(),"")
                .replace("${arch}",System.getProperty("os.arch").contains("64")?"64":"32");
        JsonObject classifiers=lib.getAsJsonObject("downloads").getAsJsonObject("classifiers");
        if(classifier.isBlank()||!classifiers.has(classifier))return;
        JsonObject artifact=classifiers.getAsJsonObject(classifier);
        Path file=safe(libraries,artifact.get("path").getAsString());
        download(file,artifact.get("url").getAsString(),str(artifact,"sha1",""),progress);
        try(ZipInputStream zip=new ZipInputStream(Files.newInputStream(file))) {
            ZipEntry entry;
            while((entry=zip.getNextEntry())!=null) {
                if(entry.isDirectory()||entry.getName().startsWith("META-INF/"))continue;
                Path output=safe(natives,entry.getName());
                Files.createDirectories(output.getParent());
                Files.copy(zip,output,StandardCopyOption.REPLACE_EXISTING);
            }
        }
    }

    /** Split user JVM arguments without invoking a shell. Single or double quotes group whitespace. */
    private static List<String> splitArguments(String input) throws IOException {
        List<String> result = new ArrayList<>();
        if (input == null || input.isBlank()) return result;
        StringBuilder token = new StringBuilder();
        char quote = 0;
        boolean started = false;
        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);
            if (quote != 0) {
                if (c == quote) quote = 0;
                else token.append(c);
                started = true;
            } else if (c == '"' || c == 39) {
                quote = c;
                started = true;
            } else if (Character.isWhitespace(c)) {
                if (started) {
                    result.add(token.toString());
                    token.setLength(0);
                    started = false;
                }
            } else {
                token.append(c);
                started = true;
            }
        }
        if (quote != 0) throw new IOException("Unclosed quote in Additional JVM arguments.");
        if (started) result.add(token.toString());
        return result;
    }

    private static void append(List<String> out,JsonArray args,Map<String,String> vars) throws IOException {
        if(args==null)return;
        for(JsonElement e:args){
            if(e.isJsonPrimitive())add(out,e.getAsString(),vars);
            else if(e.isJsonObject()){
                JsonObject o=e.getAsJsonObject();if(!allowed(o)||!o.has("value"))continue;
                JsonElement v=o.get("value");if(v.isJsonArray())for(JsonElement x:v.getAsJsonArray())add(out,x.getAsString(),vars);
                else add(out,v.getAsString(),vars);
            }
        }
    }
    private static void add(List<String> out,String s,Map<String,String> vars) throws IOException {
        for(var e:vars.entrySet())s=s.replace("${"+e.getKey()+"}",e.getValue());
        if(s.contains("${"))throw new IOException("Unsupported launch argument");
        out.add(s);
    }
}
