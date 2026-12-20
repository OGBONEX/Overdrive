package com.overdrive.client;

import com.overdrive.client.gui.OverdriveTitleScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.minecraft.client.gui.screens.TitleScreen;

public final class OverdriveClient implements ClientModInitializer {
    @Override
    public void onInitializeClient() {
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.screen instanceof TitleScreen
                    && !(client.screen instanceof OverdriveTitleScreen)) {
                client.setScreen(new OverdriveTitleScreen());
            }
        });
    }
}
