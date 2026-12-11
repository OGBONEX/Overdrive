package com.overdrive.client.module.impl;

import com.overdrive.client.OverdriveClient;
import com.overdrive.client.hud.HudLayout;
import com.overdrive.client.module.BooleanSetting;
import com.overdrive.client.module.ClientModule;
import com.overdrive.client.module.ModuleCategory;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.minecraft.client.MinecraftClient;
import net.minecraft.text.Text;

public final class FpsModule extends ClientModule {
    private final BooleanSetting showLabel = addSetting(new BooleanSetting(
            "show_label", "Show label", "Include the FPS label before the number.", true
    ));

    public FpsModule() {
        super("fps", "FPS", "Displays the current frame rate on the HUD.", ModuleCategory.HUD);
        HudRenderCallback.EVENT.register((context, tickDelta) -> {
            if (!isEnabled()) return;
            MinecraftClient client = MinecraftClient.getInstance();
            String value = showLabel.getValue()
                    ? "FPS  " + client.getCurrentFps()
                    : Integer.toString(client.getCurrentFps());
            context.drawTextWithShadow(client.textRenderer, Text.literal(value),
                    HudLayout.getX(getId()), HudLayout.getY(getId()), OverdriveClient.getAccentColor());
        });
    }
}
