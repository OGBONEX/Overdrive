package com.overdrive.client.account;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class OverdriveIdentity {
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10)).build();
    private static final Map<UUID, ServerIdentity> IDENTITIES = new ConcurrentHashMap<>();
    private static volatile String baseUrl = System.getProperty("overdrive.api.url",
            System.getenv().getOrDefault("OVERDRIVE_API_URL", "http://127.0.0.1:8080"));
    private static volatile String token;
    private static volatile String username;
    private static final AtomicLong SESSION_REVISION = new AtomicLong();

    public static CompletableFuture<String> signIn(String serviceUrl, String accountName, String password) {
        return CompletableFuture.supplyAsync(() -> {
            try {
                String normalized = serviceUrl.trim().replaceAll("/+$", "");
                if (!normalized.startsWith("https://")
                        && !normalized.equals("http://127.0.0.1:8080")
                        && !normalized.equals("http://localhost:8080")) {
                    throw new IOException("Use an HTTPS OverDrive service URL.");
                }
                JsonObject body = new JsonObject();
                body.addProperty("username", accountName);
                body.addProperty("password", password);
                HttpRequest request = HttpRequest.newBuilder(URI.create(normalized + "/v1/sessions"))
                        .timeout(Duration.ofSeconds(20)).header("Content-Type", "application/json")
                        .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                JsonObject result = parse(response);
                baseUrl = normalized;
                token = result.get("accessToken").getAsString();
                username = result.getAsJsonObject("player").get("username").getAsString();
                clearServerIdentities();
                SESSION_REVISION.incrementAndGet();
                return "Signed in as " + username + ". Join a server with the OverDrive Paper plugin to share your identity.";
            } catch (Exception ex) {
                throw new java.util.concurrent.CompletionException(ex);
            }
        });
    }

    public static CompletableFuture<String> requestTicket() {
        String session = token;
        if (session == null || session.isBlank()) return CompletableFuture.completedFuture(null);
        return CompletableFuture.supplyAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(baseUrl + "/v1/server-tickets"))
                        .timeout(Duration.ofSeconds(15)).header("Authorization", "Bearer " + session)
                        .POST(HttpRequest.BodyPublishers.noBody()).build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                return parse(response).get("ticket").getAsString();
            } catch (Exception ex) {
                return null;
            }
        });
    }

    public static void signOut() {
        token = null;
        username = null;
        clearServerIdentities();
        SESSION_REVISION.incrementAndGet();
    }
    public static long sessionRevision() { return SESSION_REVISION.get(); }
    public static boolean isSignedIn() { return token != null && !token.isBlank(); }
    public static String username() { return username == null ? "" : username; }
    public static String baseUrl() { return baseUrl; }

    public static void recordServerIdentity(String minecraftId, String overdriveId, String accountName) {
        try {
            UUID minecraftUuid = UUID.fromString(minecraftId);
            UUID overdriveUuid = UUID.fromString(overdriveId);
            IDENTITIES.put(minecraftUuid, new ServerIdentity(overdriveUuid, accountName));
            OverdriveTextures.load(minecraftUuid, overdriveUuid);
        } catch (IllegalArgumentException ignored) { }
    }

    public static void removeServerIdentity(String minecraftId) {
        try {
            UUID minecraftUuid = UUID.fromString(minecraftId);
            IDENTITIES.remove(minecraftUuid);
            OverdriveTextures.remove(minecraftUuid);
        } catch (IllegalArgumentException ignored) { }
    }

    public static void clearServerIdentities() {
        IDENTITIES.clear();
        OverdriveTextures.clear();
    }

    public static ServerIdentity identityFor(UUID minecraftPlayerId) {
        return IDENTITIES.get(minecraftPlayerId);
    }

    private static JsonObject parse(HttpResponse<String> response) throws IOException {
        JsonObject result;
        try { result = JsonParser.parseString(response.body().isBlank() ? "{}" : response.body()).getAsJsonObject(); }
        catch (Exception ex) { throw new IOException("The OverDrive service returned an invalid response."); }
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            String message = result.has("detail") ? result.get("detail").getAsString() : "HTTP " + response.statusCode();
            throw new IOException(message);
        }
        return result;
    }

    public record ServerIdentity(UUID overdriveId, String username) { }
    private OverdriveIdentity() { }
}
