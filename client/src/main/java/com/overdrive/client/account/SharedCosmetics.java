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
import java.util.Base64;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.atomic.AtomicLong;

/** Public cosmetic lookup by Minecraft profile name. This is not an identity verification system. */
public final class SharedCosmetics {
    private static final String BASE = "https://overdriveclient.pages.dev/api/cosmetics/";
    private static final HttpClient HTTP = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private static final Map<String, Entry> CACHE = new ConcurrentHashMap<>();
    private static final AtomicLong GENERATION = new AtomicLong();
    private static final long TTL = 5 * 60 * 1000L;
    private static final class Entry {
        volatile Identifier skin, cape;
        volatile long expires;
        Entry() { expires = System.currentTimeMillis() + TTL; }
    }

    private static Entry lookup(String name) {
        if (name == null || !name.matches("[A-Za-z0-9_]{3,16}")) return null;
        String key = name.toLowerCase(Locale.ROOT);
        Entry old = CACHE.get(key);
        if (old != null && old.expires > System.currentTimeMillis()) return old;
        Entry entry = new Entry();
        if (old != null) {
            if (!CACHE.replace(key, old, entry)) return CACHE.get(key);
            dispose(old);
        } else if (CACHE.putIfAbsent(key, entry) != null) return CACHE.get(key);
        long generation = GENERATION.get();
        CompletableFuture.runAsync(() -> {
            try {
                HttpRequest request = HttpRequest.newBuilder(URI.create(BASE + key))
                        .timeout(Duration.ofSeconds(12)).GET().build();
                HttpResponse<String> response = HTTP.send(request, HttpResponse.BodyHandlers.ofString());
                if (response.statusCode() != 200 || response.body().length() > 3000000) return;
                JsonObject data = JsonParser.parseString(response.body()).getAsJsonObject();
                NativeImage skin = decode(data, "skin", 64);
                NativeImage cape = decode(data, "cape", 32);
                MinecraftClient client = MinecraftClient.getInstance();
                client.execute(() -> {
                    if (GENERATION.get() != generation || CACHE.get(key) != entry) {
                        if (skin != null) skin.close();
                        if (cape != null) cape.close();
                        return;
                    }
                    entry.skin = register(client, key, "skin", skin);
                    entry.cape = register(client, key, "cape", cape);
                });
            } catch (Exception ignored) {
                // Keep vanilla textures if the service is unavailable.
            }
        });
        return entry;
    }

    private static NativeImage decode(JsonObject data, String field, int height) throws Exception {
        if (!data.has(field) || data.get(field).isJsonNull()) return null;
        String value = data.get(field).getAsString(), prefix = "data:image/png;base64,";
        if (!value.startsWith(prefix) || value.length() > 1400000) return null;
        byte[] bytes = Base64.getDecoder().decode(value.substring(prefix.length()));
        NativeImage image = NativeImage.read(new ByteArrayInputStream(bytes));
        if (image.getWidth() != 64 || image.getHeight() != height) { image.close(); return null; }
        return image;
    }

    private static Identifier register(MinecraftClient client, String key, String kind, NativeImage image) {
        if (image == null) return null;
        try {
            return client.getTextureManager().registerDynamicTexture(
                    "overdrive_shared_" + kind + "_" + key + "_" + java.util.UUID.randomUUID().toString().replace("-", ""),
                    new NativeImageBackedTexture(image));
        } catch (Exception ex) { image.close(); return null; }
    }

    public static Identifier skin(String name) { Entry e = lookup(name); return e == null ? null : e.skin; }
    public static Identifier cape(String name) { Entry e = lookup(name); return e == null ? null : e.cape; }

    private static void dispose(Entry entry) {
        MinecraftClient client = MinecraftClient.getInstance();
        client.execute(() -> {
            if (entry.skin != null) client.getTextureManager().destroyTexture(entry.skin);
            if (entry.cape != null) client.getTextureManager().destroyTexture(entry.cape);
        });
    }
    public static void clear() {
        GENERATION.incrementAndGet();
        CACHE.values().forEach(SharedCosmetics::dispose);
        CACHE.clear();
    }
    private SharedCosmetics() { }
}
