package com.overdrive.client.module.impl;

import com.overdrive.client.OverdriveClient;
import com.overdrive.client.hud.HudLayout;
import com.overdrive.client.module.BooleanSetting;
import com.overdrive.client.module.ClientModule;
import com.overdrive.client.module.ModuleCategory;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class CoordinatesModule extends ClientModule {
    private final BooleanSetting showDimension = addSetting(new BooleanSetting(
            "show_dimension", "Show dimension", "Display the current dimension beside coordinates.", true
    ));

    public CoordinatesModule() {
        super("coordinates", "Coordinates", "Displays your current position on the HUD.", ModuleCategory.HUD);
        HudRenderCallback.EVENT.register((context, tickDelta) -> {
            if (!isEnabled()) return;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null || client.world == null) return;
            int x = (int) Math.floor(client.player.getX());
            int y = (int) Math.floor(client.player.getY());
            int z = (int) Math.floor(client.player.getZ());
            String value = "XYZ  " + x + "  " + y + "  " + z;
            if (showDimension.getValue()) {
                value += "  ·  " + client.world.getRegistryKey().getValue().getPath();
            }
            context.drawTextWithShadow(client.textRenderer, Text.literal(value),
                    HudLayout.getX(getId()), HudLayout.getY(getId()), OverdriveClient.getAccentColor());
        });
    }
}
