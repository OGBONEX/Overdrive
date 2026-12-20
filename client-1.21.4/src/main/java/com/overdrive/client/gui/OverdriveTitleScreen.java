package com.overdrive.client.gui;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.screen.multiplayer.MultiplayerScreen;
import net.minecraft.client.gui.screen.option.OptionsScreen;
import net.minecraft.client.gui.screen.world.SelectWorldScreen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.text.Text;

public final class OverdriveTitleScreen extends Screen {
    private static final int BACKDROP = 0xC9080C12;
    private static final int PANEL = 0xE811161E;
    private static final int PANEL_BORDER = 0xFF303B49;
    private static final int ACCENT = 0xFF6C9EFF;
    private static final int PRIMARY = 0xFFF1F4F8;
    private static final int MUTED = 0xFF9AA6B5;

    public OverdriveTitleScreen() {
        super(Text.literal("OverDrive"));
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(260, Math.max(190, width / 4));
        int buttonHeight = 24;
        int centerX = width / 2;
        int startY = height / 2 - 12;

        addDrawableChild(ButtonWidget.builder(Text.literal("Singleplayer"),
                button -> client.setScreen(new SelectWorldScreen(this)))
                .dimensions(centerX - buttonWidth / 2, startY, buttonWidth, buttonHeight).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Multiplayer"),
                button -> client.setScreen(new MultiplayerScreen(this)))
                .dimensions(centerX - buttonWidth / 2, startY + 31, buttonWidth, buttonHeight).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Options"),
                button -> client.setScreen(new OptionsScreen(this, client.options)))
                .dimensions(centerX - buttonWidth / 2, startY + 62, buttonWidth, buttonHeight).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("Quit Game"),
                button -> client.scheduleStop())
                .dimensions(centerX - buttonWidth / 2, startY + 93, buttonWidth, buttonHeight).build());

        addDrawableChild(ButtonWidget.builder(Text.literal("OverDrive Account"),
                button -> client.setScreen(new com.overdrive.client.gui.OverdriveAccountScreen(this)))
                .dimensions(centerX - buttonWidth / 2, startY + 124, buttonWidth, buttonHeight).build());
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        context.fill(0, 0, width, height, BACKDROP);

        int panelWidth = Math.min(560, width - 32);
        int panelHeight = Math.min(390, height - 32);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        context.fill(left, top, left + panelWidth, top + panelHeight, PANEL);
        context.fill(left, top, left + panelWidth, top + 1, PANEL_BORDER);
        context.fill(left, top, left + 3, top + panelHeight, ACCENT);
        context.fill(left + 28, top + 30, left + 31, top + 82, ACCENT);

        context.drawTextWithShadow(textRenderer, Text.literal("OVERDRIVE"),
                left + 45, top + 38, PRIMARY);
        context.drawText(textRenderer, Text.literal("MINECRAFT CLIENT"),
                left + 45, top + 57, MUTED, false);
        context.drawText(textRenderer, Text.literal("A cleaner way to play."),
                left + 45, top + 91, PRIMARY, false);

        super.render(context, mouseX, mouseY, delta);

        String version = "Minecraft " + MinecraftClient.getInstance().getGameVersion();
        context.drawText(textRenderer, Text.literal(version),
                left + 22, top + panelHeight - 22, MUTED, false);
        context.drawText(textRenderer, Text.literal("OverDrive  /  CLIENT"),
                left + panelWidth - textRenderer.getWidth("OVERDRIVE  /  CLIENT") - 22,
                top + panelHeight - 22, MUTED, false);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
