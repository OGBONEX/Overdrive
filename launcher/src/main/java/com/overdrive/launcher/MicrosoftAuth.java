package com.overdrive.launcher;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.awt.Desktop;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.function.Consumer;

/**
 * Official Microsoft device-code authentication for Minecraft Java Edition.
 * Tokens are kept in memory only; the launcher never asks for a Microsoft password.
 */
final class MicrosoftAuth {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(15))
            .build();
    private static volatile String minecraftAccessToken;
    private static volatile MinecraftAccount currentAccount;
    private static volatile long expiresAtMillis;
    private static String refreshToken;
    private static String refreshClientId;

    private MicrosoftAuth() {}

    static boolean isSignedIn() {
        return minecraftAccessToken != null && !minecraftAccessToken.isBlank() && System.currentTimeMillis() < expiresAtMillis;
    }

    static synchronized void signOut() {
        refreshToken = null;
        refreshClientId = null;
        minecraftAccessToken = null;
        currentAccount = null;
        expiresAtMillis = 0;
    }

    static String accessTokenForLaunch() {
        return isSignedIn() ? minecraftAccessToken : null;
    }

    static MinecraftAccount currentAccount() { return isSignedIn() ? currentAccount : null; }

    static MinecraftAccount signIn(String clientId, Consumer<DeviceCode> showDeviceCode) throws Exception {
        return signIn(clientId, showDeviceCode, stage -> {});
    }

    static MinecraftAccount signIn(String clientId, Consumer<DeviceCode> showDeviceCode, Consumer<String> stage) throws Exception {
        stage.accept("Requesting sign-in code");
        if (clientId == null || clientId.isBlank()) {
            throw new IllegalArgumentException("Enter the Microsoft application client ID first.");
        }

        JsonObject device = postForm(
                "https://login.microsoftonline.com/consumers/oauth2/v2.0/devicecode",
                "client_id=" + form(clientId.trim()) +
                        "&scope=" + form("XboxLive.signin offline_access")
        );
        String deviceCode = required(device, "device_code");
        String userCode = required(device, "user_code");
        String verificationUri = device.has("verification_uri")
                ? device.get("verification_uri").getAsString()
                : "https://microsoft.com/devicelogin";
        int interval = device.has("interval") ? device.get("interval").getAsInt() : 5;
        int expiresIn = device.has("expires_in") ? device.get("expires_in").getAsInt() : 900;

        showDeviceCode.accept(new DeviceCode(userCode, verificationUri,
                device.has("message") ? device.get("message").getAsString() : "Enter the code in your browser."));

        long deadline = System.nanoTime() + Duration.ofSeconds(expiresIn).toNanos();
        JsonObject tokenResponse = null;
        while (System.nanoTime() < deadline) {
            Thread.sleep(Math.max(1, interval) * 1000L);
            JsonObject poll = postForm(
                    "https://login.microsoftonline.com/consumers/oauth2/v2.0/token",
                    "grant_type=" + form("urn:ietf:params:oauth:grant-type:device_code") +
                            "&client_id=" + form(clientId.trim()) +
                            "&device_code=" + form(deviceCode),
                    true
            );
            if (poll.has("access_token")) {
                tokenResponse = poll;
                break;
            }
            String error = poll.has("error") ? poll.get("error").getAsString() : "unknown_error";
            if ("authorization_pending".equals(error)) continue;
            if ("slow_down".equals(error)) { interval += 5; continue; }
            if ("authorization_declined".equals(error) || "access_denied".equals(error)) {
                throw new IllegalStateException("Microsoft sign-in was declined.");
            }
            if ("expired_token".equals(error)) {
                throw new IllegalStateException("The sign-in code expired. Please try again.");
            }
            throw new IllegalStateException(poll.has("error_description")
                    ? poll.get("error_description").getAsString() : "Microsoft sign-in failed: " + error);
        }
        if (tokenResponse == null) throw new IllegalStateException("The sign-in code expired. Please try again.");

        return completeLogin(clientId.trim(), tokenResponse, stage);
    }

    private static MinecraftAccount completeLogin(String clientId, JsonObject tokenResponse, Consumer<String> stage) throws Exception {
        stage.accept("Connecting to Xbox Live");
        String microsoftToken = required(tokenResponse, "access_token");
        JsonObject xbl = new JsonObject();
        JsonObject xblProperties = new JsonObject();
        xblProperties.addProperty("AuthMethod", "RPS");
        xblProperties.addProperty("SiteName", "user.auth.xboxlive.com");
        xblProperties.addProperty("RpsTicket", "d=" + microsoftToken);
        xbl.add("Properties", xblProperties);
        xbl.addProperty("RelyingParty", "http://auth.xboxlive.com");
        xbl.addProperty("TokenType", "JWT");
        JsonObject xblResponse = postJson("https://user.auth.xboxlive.com/user/authenticate", xbl);
        String xblToken = required(xblResponse, "Token");

        stage.accept("Verifying Xbox session");
        JsonObject xsts = new JsonObject();
        JsonObject xstsProperties = new JsonObject();
        xstsProperties.addProperty("SandboxId", "RETAIL");
        JsonArray userTokens = new JsonArray();
        userTokens.add(xblToken);
        xstsProperties.add("UserTokens", userTokens);
        xsts.add("Properties", xstsProperties);
        xsts.addProperty("RelyingParty", "rp://api.minecraftservices.com/");
        xsts.addProperty("TokenType", "JWT");
        JsonObject xstsResponse = postJson("https://xsts.auth.xboxlive.com/xsts/authorize", xsts);
        String xstsToken = required(xstsResponse, "Token");
        JsonArray xui = xstsResponse.getAsJsonObject("DisplayClaims").getAsJsonArray("xui");
        String userHash = xui.get(0).getAsJsonObject().get("uhs").getAsString();

        stage.accept("Connecting to Minecraft Services");
        JsonObject minecraftLogin = new JsonObject();
        minecraftLogin.addProperty("identityToken", "XBL3.0 x=" + userHash + ";" + xstsToken);
        JsonObject minecraftResponse = postJson(
                "https://api.minecraftservices.com/authentication/login_with_xbox", minecraftLogin);
        String minecraftToken = required(minecraftResponse, "access_token");

        stage.accept("Checking Minecraft ownership");
        JsonObject entitlements = getJson("https://api.minecraftservices.com/entitlements/mcstore", minecraftToken);
        JsonArray items = entitlements.has("items") ? entitlements.getAsJsonArray("items") : new JsonArray();
        if (items.isEmpty()) {
            throw new IllegalStateException("This Microsoft account does not have Minecraft Java Edition entitlement.");
        }

        stage.accept("Loading Minecraft profile");
        JsonObject profile = getJson("https://api.minecraftservices.com/minecraft/profile", minecraftToken);
        String uuid = required(profile, "id");
        String name = required(profile, "name");
        long lifetime = minecraftResponse.has("expires_in") ? minecraftResponse.get("expires_in").getAsLong() : 3600;
        expiresAtMillis = System.currentTimeMillis() + Math.max(0, lifetime - 60) * 1000L;
        if (tokenResponse.has("refresh_token")) refreshToken = tokenResponse.get("refresh_token").getAsString();
        refreshClientId = clientId;
        currentAccount = new MinecraftAccount(name, uuid);
        minecraftAccessToken = minecraftToken;
        return currentAccount;
    }

    // Refresh only within this launcher session; never persist tokens to disk.
    static synchronized MinecraftAccount refreshForLaunch(Consumer<String> stage) throws Exception {
        if (isSignedIn()) return currentAccount;
        if (refreshToken == null || refreshClientId == null)
            throw new IllegalStateException("Sign in under Accounts before launching Minecraft.");
        stage.accept("Refreshing Microsoft session");
        try {
            JsonObject response = postForm(
                    "https://login.microsoftonline.com/consumers/oauth2/v2.0/token",
                    "grant_type=refresh_token&client_id=" + form(refreshClientId)
                            + "&refresh_token=" + form(refreshToken)
                            + "&scope=" + form("XboxLive.signin offline_access"));
            return completeLogin(refreshClientId, response, stage);
        } catch (Exception ex) {
            signOut();
            throw new IllegalStateException("Session refresh failed. Sign in again under Accounts.", ex);
        }
    }

    private static JsonObject postForm(String url, String body) throws Exception {
        return postForm(url, body, false);
    }

    private static JsonObject postForm(String url, String body, boolean allowOAuthError) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/x-www-form-urlencoded")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        JsonObject json = parseObject(response.body());
        if (response.statusCode() >= 200 && response.statusCode() < 300) return json;
        if (allowOAuthError && json.has("error")) return json;
        throw apiError("Microsoft OAuth", response.statusCode(), json);
    }

    private static JsonObject postJson(String url, JsonObject body) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(25))
                .header("Content-Type", "application/json")
                .header("Accept", "application/json")
                .POST(HttpRequest.BodyPublishers.ofString(body.toString()))
                .build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        JsonObject json = parseObject(response.body());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw apiError("Xbox/Minecraft authentication", response.statusCode(), json);
        }
        return json;
    }

    private static JsonObject getJson(String url, String bearer) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(25))
                .header("Authorization", "Bearer " + bearer)
                .header("Accept", "application/json")
                .GET().build();
        HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
        JsonObject json = parseObject(response.body());
        if (response.statusCode() < 200 || response.statusCode() >= 300) {
            throw apiError("Minecraft profile service", response.statusCode(), json);
        }
        return json;
    }

    private static JsonObject parseObject(String body) {
        if (body == null || body.isBlank()) return new JsonObject();
        try { return JsonParser.parseString(body).getAsJsonObject(); }
        catch (RuntimeException ex) { return new JsonObject(); }
    }

    private static String required(JsonObject object, String key) {
        if (object == null || !object.has(key) || object.get(key).isJsonNull()
                || object.get(key).getAsString().isBlank()) {
            throw new IllegalStateException("The authentication service did not return " + key + ".");
        }
        return object.get(key).getAsString();
    }

    private static IllegalStateException apiError(String service, int status, JsonObject body) {
        String detail = body.has("errorMessage") ? body.get("errorMessage").getAsString()
                : body.has("error_description") ? body.get("error_description").getAsString()
                : body.has("Message") ? body.get("Message").getAsString() : "Request failed.";
        return new IllegalStateException(service + " returned HTTP " + status + ": " + detail);
    }

    private static String form(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }

    record DeviceCode(String userCode, String verificationUri, String message) {}
    record MinecraftAccount(String username, String uuid) {}
}
