package com.overdrive.client.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

public final class ClientConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("OVERDRIVE/Config");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final int DEFAULT_ACCENT = 0xFF6C9EFF;

    private final Path file = FabricLoader.getInstance().getConfigDir().resolve("overdrive.json");
    private JsonObject root = new JsonObject();

    public void load() {
        if (!Files.exists(file)) {
            return;
        }

        try {
            JsonObject loaded = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
            root = loaded;
        } catch (IOException | RuntimeException exception) {
            LOGGER.warn("Could not read client configuration; using defaults.", exception);
            root = new JsonObject();
        }
    }

    public void save() {
        try {
            Files.createDirectories(file.getParent());
            Files.writeString(file, GSON.toJson(root));
        } catch (IOException exception) {
            LOGGER.error("Could not save client configuration.", exception);
        }
    }

    public int getAccentColor() {
        return root.has("accentColor") ? root.get("accentColor").getAsInt() : DEFAULT_ACCENT;
    }

    public void setAccentColor(int color) {
        root.addProperty("accentColor", color);
        save();
    }

    public int getGuiX() {
        return root.has("guiX") ? root.get("guiX").getAsInt() : -1;
    }

    public int getGuiY() {
        return root.has("guiY") ? root.get("guiY").getAsInt() : -1;
    }

    public void setGuiPosition(int x, int y) {
        root.addProperty("guiX", x);
        root.addProperty("guiY", y);
        save();
    }

    public boolean isModuleEnabled(String moduleId) {
        JsonObject modules = objectAt("modules");
        return modules.has(moduleId) && modules.get(moduleId).getAsBoolean();
    }

    public void setModuleEnabled(String moduleId, boolean enabled) {
        objectAt("modules").addProperty(moduleId, enabled);
        save();
    }

    public boolean getBooleanSetting(String moduleId, String settingId, boolean fallback) {
        JsonObject moduleSettings = objectAt("settings");
        if (!moduleSettings.has(moduleId) || !moduleSettings.get(moduleId).isJsonObject()) {
            return fallback;
        }
        JsonObject settings = moduleSettings.getAsJsonObject(moduleId);
        return settings.has(settingId) ? settings.get(settingId).getAsBoolean() : fallback;
    }

    public void setBooleanSetting(String moduleId, String settingId, boolean value) {
        JsonObject settings = objectAt("settings");
        JsonObject moduleSettings = settings.has(moduleId) && settings.get(moduleId).isJsonObject()
                ? settings.getAsJsonObject(moduleId)
                : new JsonObject();
        moduleSettings.addProperty(settingId, value);
        settings.add(moduleId, moduleSettings);
        save();
    }


    public int getHudX(String moduleId, int fallback) {
        JsonObject positions = objectAt("hudPositions");
        if (!positions.has(moduleId) || !positions.get(moduleId).isJsonObject()) {
            return fallback;
        }
        JsonObject position = positions.getAsJsonObject(moduleId);
        return position.has("x") ? position.get("x").getAsInt() : fallback;
    }

    public int getHudY(String moduleId, int fallback) {
        JsonObject positions = objectAt("hudPositions");
        if (!positions.has(moduleId) || !positions.get(moduleId).isJsonObject()) {
            return fallback;
        }
        JsonObject position = positions.getAsJsonObject(moduleId);
        return position.has("y") ? position.get("y").getAsInt() : fallback;
    }

    public void setHudPosition(String moduleId, int x, int y) {
        JsonObject positions = objectAt("hudPositions");
        JsonObject position = new JsonObject();
        position.addProperty("x", Math.max(0, x));
        position.addProperty("y", Math.max(0, y));
        positions.add(moduleId, position);
        save();
    }

    private JsonObject objectAt(String key) {
        if (!root.has(key) || !root.get(key).isJsonObject()) {
            root.add(key, new JsonObject());
        }
        return root.getAsJsonObject(key);
    }
}
