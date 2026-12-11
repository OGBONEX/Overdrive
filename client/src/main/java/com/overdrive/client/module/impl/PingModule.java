package com.overdrive.client.module.impl;

import com.overdrive.client.OverdriveClient;
import com.overdrive.client.hud.HudLayout;
import com.overdrive.client.module.ClientModule;
import com.overdrive.client.module.ModuleCategory;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class PingModule extends ClientModule {
    public PingModule() {
        super("ping", "Ping", "Displays your current server latency.", ModuleCategory.HUD);
        HudRenderCallback.EVENT.register((context, tickDelta) -> {
            if (!isEnabled()) return;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.getNetworkHandler() == null) return;
            var entry = client.getNetworkHandler().getPlayerListEntry(client.player.getUuid());
            if (entry == null) return;
            String value = "PING  " + entry.getLatency() + " ms";
            context.drawTextWithShadow(client.textRenderer, Text.literal(value),
                    HudLayout.getX(getId()), HudLayout.getY(getId()), OverdriveClient.getAccentColor());
        });
    }
}
