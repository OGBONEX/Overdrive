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
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

public final class OverdriveTextures {
    private static final HttpClient HTTP = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<UUID, Identifier> SKINS = new ConcurrentHashMap<>();
    private static final Map<UUID, Identifier> CAPES = new ConcurrentHashMap<>();
    private static final Set<UUID> LOADING = ConcurrentHashMap.newKeySet();
    private static final AtomicLong GENERATION = new AtomicLong();

    public static void load(UUID minecraftId, UUID overdriveId) {
        if (!LOADING.add(minecraftId)) return;
        long generation = GENERATION.get();
        String base = OverdriveIdentity.baseUrl();
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest profileRequest = HttpRequest.newBuilder(
                        URI.create(base + "/v1/players/" + overdriveId))
                        .timeout(Duration.ofSeconds(12)).GET().build();
                HttpResponse<String> profileResponse = HTTP.send(
                        profileRequest, HttpResponse.BodyHandlers.ofString());
                if (profileResponse.statusCode() != 200 || !isCurrent(minecraftId, generation)) return;

                JsonObject profile = JsonParser.parseString(profileResponse.body()).getAsJsonObject();
                if (profile.has("hasSkin") && profile.get("hasSkin").getAsBoolean()) {
                    download(base + "/v1/players/" + overdriveId + "/skin", minecraftId, false, generation);
                }
                if (profile.has("hasCape") && profile.get("hasCape").getAsBoolean()) {
                    download(base + "/v1/players/" + overdriveId + "/cape", minecraftId, true, generation);
                }
            } catch (Exception ignored) {
                // A missing or unreachable OverDrive profile must never interrupt gameplay.
            } finally {
                LOADING.remove(minecraftId);
            }
        });
    }

    private static void download(String url, UUID minecraftId, boolean cape, long generation) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(12)).GET().build();
        HttpResponse<byte[]> response = HTTP.send(request, HttpResponse.BodyHandlers.ofByteArray());
        if (response.statusCode() != 200 || response.body().length == 0
                || response.body().length > 1_000_000 || !isCurrent(minecraftId, generation)) return;

        NativeImage image = NativeImage.read(new ByteArrayInputStream(response.body()));
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (!isCurrent(minecraftId, generation)) {
                image.close();
                return;
            }
            try {
                Identifier id = client.getTextureManager().registerDynamicTexture(
                        "overdrive_" + (cape ? "cape_" : "skin_") + minecraftId,
                        new NativeImageBackedTexture(image));
                Identifier previous = (cape ? CAPES : SKINS).put(minecraftId, id);
                if (previous != null) client.getTextureManager().destroyTexture(previous);
            } catch (Exception ex) {
                image.close();
            }
        });
    }

    private static boolean isCurrent(UUID minecraftId, long generation) {
        return GENERATION.get() == generation
                && OverdriveIdentity.identityFor(minecraftId) != null;
    }

    public static Identifier skin(UUID playerId) { return SKINS.get(playerId); }
    public static Identifier cape(UUID playerId) { return CAPES.get(playerId); }

    public static void remove(UUID playerId) {
        LOADING.remove(playerId);
        Identifier skin = SKINS.remove(playerId);
        Identifier cape = CAPES.remove(playerId);
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (skin != null) client.getTextureManager().destroyTexture(skin);
            if (cape != null) client.getTextureManager().destroyTexture(cape);
        });
    }

    public static void clear() {
        GENERATION.incrementAndGet();
        LOADING.clear();
        Set<Identifier> oldTextures = new HashSet<>(SKINS.values());
        oldTextures.addAll(CAPES.values());
        SKINS.clear();
        CAPES.clear();

        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> oldTextures.forEach(client.getTextureManager()::destroyTexture));
    }

    private OverdriveTextures() { }
}
