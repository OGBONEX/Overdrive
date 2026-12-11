package com.overdrive.client;

import com.overdrive.client.config.ClientConfig;
import com.overdrive.client.gui.ClickGuiScreen;
import com.overdrive.client.gui.HudEditorScreen;
import com.overdrive.client.gui.OverdriveTitleScreen;
import com.overdrive.client.module.BooleanSetting;
import com.overdrive.client.module.ClientModule;
import com.overdrive.client.module.ModuleManager;
import com.overdrive.client.module.impl.CoordinatesModule;
import com.overdrive.client.module.impl.DirectionModule;
import com.overdrive.client.module.impl.FpsModule;
import com.overdrive.client.module.impl.PingModule;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class OverdriveClient implements ClientModInitializer {
    private static final ModuleManager MODULES = new ModuleManager();
    private static final ClientConfig CONFIG = new ClientConfig();
    private static KeyBinding openClickGui;
    private static KeyBinding openHudEditor;

    @Override
    public void onInitializeClient() {
        CONFIG.load();
        MODULES.register(new CoordinatesModule());
        MODULES.register(new FpsModule());
        MODULES.register(new PingModule());
        MODULES.register(new DirectionModule());
        restoreModuleState();

        openClickGui = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.overdrive.open_click_gui", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT, "category.overdrive"
        ));
        openHudEditor = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.overdrive.open_hud_editor", InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_CONTROL, "category.overdrive"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.currentScreen instanceof TitleScreen) {
                client.setScreen(new OverdriveTitleScreen());
            }
            while (openClickGui.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new ClickGuiScreen());
            }
            while (openHudEditor.wasPressed()) {
                if (client.currentScreen == null) client.setScreen(new HudEditorScreen());
            }
        });
    }

    private static void restoreModuleState() {
        for (ClientModule module : MODULES.getAll()) {
            for (BooleanSetting setting : module.getSettings()) {
                setting.setValue(CONFIG.getBooleanSetting(module.getId(), setting.getId(), setting.getValue()));
            }
            module.setEnabled(CONFIG.isModuleEnabled(module.getId()));
        }
    }

    public static void saveModuleState(ClientModule module) {
        CONFIG.setModuleEnabled(module.getId(), module.isEnabled());
    }

    public static void saveSetting(ClientModule module, BooleanSetting setting) {
        CONFIG.setBooleanSetting(module.getId(), setting.getId(), setting.getValue());
    }

    public static int getAccentColor() {
        return CONFIG.getAccentColor();
    }

    public static void setAccentColor(int color) {
        CONFIG.setAccentColor(color);
    }

    public static int getGuiX() {
        return CONFIG.getGuiX();
    }

    public static int getGuiY() {
        return CONFIG.getGuiY();
    }

    public static void saveGuiPosition(int x, int y) {
        CONFIG.setGuiPosition(x, y);
    }

    public static int getHudX(String id, int fallback) {
        return CONFIG.getHudX(id, fallback);
    }

    public static int getHudY(String id, int fallback) {
        return CONFIG.getHudY(id, fallback);
    }

    public static void saveHudPosition(String id, int x, int y) {
        CONFIG.setHudPosition(id, x, y);
    }

    public static ModuleManager getModules() {
        return MODULES;
    }
}
