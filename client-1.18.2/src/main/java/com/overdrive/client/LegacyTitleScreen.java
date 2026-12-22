package com.overdrive.client;

import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.text.LiteralText;

/** Minecraft 1.18.2 uses MatrixStack and the legacy button constructor. */
public final class LegacyTitleScreen extends Screen {
    public LegacyTitleScreen() {
        super(new LiteralText("OverDrive"));
    }

    @Override
    protected void init() {
        int w = Math.min(220, Math.max(120, width - 32));
        int x = (width - w) / 2;
        int y = height / 2 - 42;
        addDrawableChild(new ButtonWidget(x, y, w, 20, new LiteralText("Singleplayer"),
                b -> client.setScreen(new SelectWorldScreen(this))));
        addDrawableChild(new ButtonWidget(x, y + 24, w, 20, new LiteralText("Multiplayer"),
                b -> client.setScreen(new MultiplayerScreen(this))));
        addDrawableChild(new ButtonWidget(x, y + 48, w, 20, new LiteralText("Options"),
                b -> client.setScreen(new OptionsScreen(this, client.options))));
        addDrawableChild(new ButtonWidget(x, y + 72, w, 20, new LiteralText("Quit Game"),
                b -> client.scheduleStop()));
    }

    @Override
    public void render(MatrixStack matrices, int mouseX, int mouseY, float delta) {
        renderBackground(matrices);
        fill(matrices, 0, 0, width, height, 0xC9080C12);
        int left = Math.max(0, width / 2 - 130);
        int right = Math.min(width, width / 2 + 130);
        int top = Math.max(0, height / 2 - 100);
        int bottom = Math.min(height, height / 2 + 85);
        fill(matrices, left, top, right, bottom, 0xE811161E);
        fill(matrices, left, top, left + 3, bottom, 0xFF6C9EFF);
        drawCenteredText(matrices, textRenderer, new LiteralText("OVERDRIVE"), width / 2, top + 14, 0xFFF1F4F8);
        drawCenteredText(matrices, textRenderer, new LiteralText("Minecraft 1.18.2"), width / 2, top + 28, 0xFF9AA6B5);
        super.render(matrices, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
