package com.overdrive.launcher;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.prefs.Preferences;

final class OverDriveApi {
    private static final Preferences PREFS=Preferences.userRoot().node("com/overdrive/launcher");
    private static final HttpClient HTTP=HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static volatile String token;
    private static volatile String username;
    private static String baseUrl(){
        String configured=System.getProperty("overdrive.api.url",System.getenv().getOrDefault("OVERDRIVE_API_URL",PREFS.get("apiBaseUrl","http://127.0.0.1:8080")));
        return configured.replaceAll("/+$","");
    }
    static boolean signedIn(){return token!=null&&!token.isBlank();}
    static String username(){return username==null?"":username;}
    static void setBaseUrl(String value){
        String normalized=value==null?"":value.trim().replaceAll("/+$","");
        if(!normalized.startsWith("https://")&&!normalized.equals("http://127.0.0.1:8080")&&!normalized.equals("http://localhost:8080"))
            throw new IllegalArgumentException("Use an HTTPS service URL.");
        PREFS.put("apiBaseUrl",normalized);
    }
    static String baseUrlValue(){return baseUrl();}
    static synchronized void register(String name,String password)throws IOException,InterruptedException{
        JsonObject body=new JsonObject();body.addProperty("username",name);body.addProperty("password",password);
        authenticate("/v1/accounts",body);
    }
    static synchronized void login(String name,String password)throws IOException,InterruptedException{
        JsonObject body=new JsonObject();body.addProperty("username",name);body.addProperty("password",password);
        authenticate("/v1/sessions",body);
    }
    private static void authenticate(String route,JsonObject body)throws IOException,InterruptedException{
        HttpRequest request=HttpRequest.newBuilder(URI.create(baseUrl()+route)).timeout(Duration.ofSeconds(20))
                .header("Content-Type","application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
        HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());
        JsonObject result=parse(response);
        token=result.get("accessToken").getAsString();
        username=result.getAsJsonObject("player").get("username").getAsString();
    }
    static synchronized void logout()throws IOException,InterruptedException{
        if(!signedIn())return;
        HttpRequest request=HttpRequest.newBuilder(URI.create(baseUrl()+"/v1/sessions/current")).timeout(Duration.ofSeconds(15))
                .header("Authorization","Bearer "+token).DELETE().build();
        HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=204)throw new IOException("Sign-out failed (HTTP "+response.statusCode()+").");
        token=null;username=null;
    }
    static void upload(String kind,byte[] bytes)throws IOException,InterruptedException{
        requireSession();
        String boundary="----OverDrive"+java.util.UUID.randomUUID();
        byte[] prefix=("--"+boundary+"\r\nContent-Disposition: form-data; name=\"file\"; filename=\""+kind+".png\"\r\nContent-Type: image/png\r\n\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] suffix=("\r\n--"+boundary+"--\r\n").getBytes(StandardCharsets.UTF_8);
        byte[] payload=new byte[prefix.length+bytes.length+suffix.length];
        System.arraycopy(prefix,0,payload,0,prefix.length);System.arraycopy(bytes,0,payload,prefix.length,bytes.length);System.arraycopy(suffix,0,payload,prefix.length+bytes.length,suffix.length);
        HttpRequest request=HttpRequest.newBuilder(URI.create(baseUrl()+"/v1/me/"+kind)).timeout(Duration.ofSeconds(30))
                .header("Authorization","Bearer "+token).header("Content-Type","multipart/form-data; boundary="+boundary)
                .POST(HttpRequest.BodyPublishers.ofByteArray(payload)).build();
        HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=204)throw new IOException(errorMessage(response));
    }
    static void remove(String kind)throws IOException,InterruptedException{
        requireSession();
        HttpRequest request=HttpRequest.newBuilder(URI.create(baseUrl()+"/v1/me/"+kind)).timeout(Duration.ofSeconds(20))
                .header("Authorization","Bearer "+token).DELETE().build();
        HttpResponse<String> response=HTTP.send(request,HttpResponse.BodyHandlers.ofString());
        if(response.statusCode()!=204)throw new IOException(errorMessage(response));
    }
    static JsonObject me()throws IOException,InterruptedException{
        requireSession();
        HttpRequest request=HttpRequest.newBuilder(URI.create(baseUrl()+"/v1/me")).timeout(Duration.ofSeconds(15))
                .header("Authorization","Bearer "+token).GET().build();
        return parse(HTTP.send(request,HttpResponse.BodyHandlers.ofString())).getAsJsonObject("player");
    }
    private static void requireSession()throws IOException{if(!signedIn())throw new IOException("Sign in to an OverDrive account first.");}
    private static JsonObject parse(HttpResponse<String> response)throws IOException{
        JsonObject obj;
        try{obj=JsonParser.parseString(response.body().isBlank()?"{}":response.body()).getAsJsonObject();}
        catch(Exception ex){throw new IOException("The OverDrive service returned an invalid response.");}
        if(response.statusCode()<200||response.statusCode()>=300)throw new IOException(errorMessage(response,obj));
        return obj;
    }
    private static String errorMessage(HttpResponse<String> response){try{return errorMessage(response,JsonParser.parseString(response.body()).getAsJsonObject());}catch(Exception ex){return "Service request failed (HTTP "+response.statusCode()+").";}}
    private static String errorMessage(HttpResponse<String> response,JsonObject obj){return obj.has("detail")?obj.get("detail").getAsString():"Service request failed (HTTP "+response.statusCode()+").";}
    private OverDriveApi(){}
}
