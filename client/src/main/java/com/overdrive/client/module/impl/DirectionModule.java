package com.overdrive.client.module.impl;

import com.overdrive.client.OverdriveClient;
import com.overdrive.client.hud.HudLayout;
import com.overdrive.client.module.ClientModule;
import com.overdrive.client.module.ModuleCategory;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class DirectionModule extends ClientModule {
    public DirectionModule() {
        super("direction", "Direction", "Displays the cardinal direction you are facing.", ModuleCategory.HUD);
        HudRenderCallback.EVENT.register((context, tickDelta) -> {
            if (!isEnabled()) return;
            MinecraftClient client = MinecraftClient.getInstance();
            if (client.player == null) return;
            float yaw = client.player.getYaw();
            String direction = switch (Math.floorMod(Math.round(yaw / 45.0f), 8)) {
                case 0 -> "SOUTH";
                case 1 -> "SOUTH-WEST";
                case 2 -> "WEST";
                case 3 -> "NORTH-WEST";
                case 4 -> "NORTH";
                case 5 -> "NORTH-EAST";
                case 6 -> "EAST";
                default -> "SOUTH-EAST";
            };
            context.drawTextWithShadow(client.textRenderer, Text.literal(direction),
                    HudLayout.getX(getId()), HudLayout.getY(getId()), OverdriveClient.getAccentColor());
        });
    }
}
