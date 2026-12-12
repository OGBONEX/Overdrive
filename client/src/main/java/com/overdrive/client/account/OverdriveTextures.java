package com.overdrive.client.account;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.texture.NativeImage;
import net.minecraft.client.texture.NativeImageBackedTexture;
import net.minecraft.util.Identifier;

import java.io.ByteArrayInputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;

public final class OverdriveTextures {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<UUID, Identifier> SKINS = new ConcurrentHashMap<>();
    private static final Map<UUID, Identifier> CAPES = new ConcurrentHashMap<>();
    private static final Set<UUID> LOADING = ConcurrentHashMap.newKeySet();

    public static void load(UUID minecraftId, UUID overdriveId) {
        if (!LOADING.add(minecraftId)) return;
        String base = OverdriveIdentity.baseUrl();
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest profileRequest = HttpRequest.newBuilder(
                        URI.create(base + "/v1/players/" + overdriveId)).timeout(Duration.ofSeconds(12)).GET().build();
                HttpResponse<String> profileResponse = HTTP.send(profileRequest, HttpResponse.BodyHandlers.ofString());
                if (profileResponse.statusCode() != 200) return;
                JsonObject profile = JsonParser.parseString(profileResponse.body()).getAsJsonObject();
                if (profile.has("hasSkin") && profile.get("hasSkin").getAsBoolean()) {
                    download(base + "/v1/players/" + overdriveId + "/skin", minecraftId, false);
                }
                if (profile.has("hasCape") && profile.get("hasCape").getAsBoolean()) {
                    download(base + "/v1/players/" + overdriveId + "/cape", minecraftId, true);
                }
            } catch (Exception ignored) {
                // A missing or unreachable OverDrive profile must never interrupt gameplay.
            } finally {
                LOADING.remove(minecraftId);
            }
        });
    }

    private static void download(String url, UUID minecraftId, boolean cape) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url)).timeout(Duration.ofSeconds(12)).GET().build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200 || response.body().length == 0 || response.body().length > 1_000_000) return;
        NativeImage image = NativeImage.read(new ByteArrayInputStream(response.body()));
        MinecraftClient.getInstance().execute(() -> {
            try {
                Identifier id = MinecraftClient.getInstance().getTextureManager().registerDynamicTexture(
                        "overdrive_" + (cape ? "cape_" : "skin_") + minecraftId,
                        new NativeImageBackedTexture(image));
                (cape ? CAPES : SKINS).put(minecraftId, id);
            } catch (Exception ex) {
                image.close();
            }
        });
    }

    public static Identifier skin(UUID playerId) { return SKINS.get(playerId); }
    public static Identifier cape(UUID playerId) { return CAPES.get(playerId); }

    public static void clear() {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            SKINS.values().forEach(client.getTextureManager()::destroyTexture);
            CAPES.values().forEach(client.getTextureManager()::destroyTexture);
            SKINS.clear();
            CAPES.clear();
            LOADING.clear();
        });
    }

    private OverdriveTextures() { }
}
