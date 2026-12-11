package com.overdrive.client.hud;

import com.overdrive.client.config.ClientConfig;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

public final class HudLayout {
    private static final Map<String, int[]> DEFAULTS = Map.of(
            "coordinates", new int[]{8, 8},
            "fps", new int[]{8, 22},
            "ping", new int[]{8, 36},
            "direction", new int[]{8, 50}
    );

    private static final Map<String, int[]> SESSION_POSITIONS = new ConcurrentHashMap<>();

    private HudLayout() {
    }

    public static int getX(String id) {
        int[] position = SESSION_POSITIONS.get(id);
        if (position != null) {
            return position[0];
        }
        int[] fallback = DEFAULTS.getOrDefault(id, new int[]{8, 8});
        return ClientConfigAccess.getX(id, fallback[0]);
    }

    public static int getY(String id) {
        int[] position = SESSION_POSITIONS.get(id);
        if (position != null) {
            return position[1];
        }
        int[] fallback = DEFAULTS.getOrDefault(id, new int[]{8, 8});
        return ClientConfigAccess.getY(id, fallback[1]);
    }

    public static void movePosition(String id, int x, int y) {
        SESSION_POSITIONS.put(id, new int[]{Math.max(0, x), Math.max(0, y)});
    }

    public static void savePosition(String id) {
        int[] position = getPosition(id);
        ClientConfigAccess.setPosition(id, position[0], position[1]);
    }

    public static void setPosition(String id, int x, int y) {
        movePosition(id, x, y);
        savePosition(id);
    }

    public static int[] getPosition(String id) {
        return new int[]{getX(id), getY(id)};
    }

    private static final class ClientConfigAccess {
        private static int getX(String id, int fallback) {
            return com.overdrive.client.OverdriveClient.getHudX(id, fallback);
        }

        private static int getY(String id, int fallback) {
            return com.overdrive.client.OverdriveClient.getHudY(id, fallback);
        }

        private static void setPosition(String id, int x, int y) {
            com.overdrive.client.OverdriveClient.saveHudPosition(id, x, y);
        }
    }
}
