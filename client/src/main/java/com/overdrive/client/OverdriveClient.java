package com.overdrive.client;

import com.overdrive.client.gui.ClickGuiScreen;
import com.overdrive.client.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import org.lwjgl.glfw.GLFW;

public final class OverdriveClient implements ClientModInitializer {
    private static final ModuleManager MODULES = new ModuleManager();
    private static KeyBinding openClickGui;

    @Override
    public void onInitializeClient() {
        openClickGui = KeyBindingHelper.registerKeyBinding(new KeyBinding(
                "key.overdrive.open_click_gui",
                InputUtil.Type.KEYSYM,
                GLFW.GLFW_KEY_RIGHT_SHIFT,
                "category.overdrive"
        ));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            while (openClickGui.wasPressed()) {
                if (client.currentScreen == null) {
                    client.setScreen(new ClickGuiScreen());
                }
            }
        });
    }

    public static ModuleManager getModules() {
        return MODULES;
    }
}
