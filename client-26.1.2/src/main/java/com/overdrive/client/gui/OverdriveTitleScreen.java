package com.overdrive.client.gui;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.gui.components.Button;
import net.minecraft.network.chat.Component;

public final class OverdriveTitleScreen extends Screen {
    private static final int BACKDROP = 0xC9080C12;
    private static final int PANEL = 0xE811161E;
    private static final int PANEL_BORDER = 0xFF303B49;
    private static final int ACCENT = 0xFF6C9EFF;
    private static final int PRIMARY = 0xFFF1F4F8;
    private static final int MUTED = 0xFF9AA6B5;

    public OverdriveTitleScreen() {
        super(Component.literal("OverDrive"));
    }

    @Override
    protected void init() {
        int buttonWidth = Math.min(260, Math.max(190, width / 4));
        int buttonHeight = 24;
        int centerX = width / 2;
        int startY = height / 2 - 12;

        addRenderableWidget(Button.builder(Component.literal("Singleplayer"),
                button -> minecraft.setScreen(new SelectWorldScreen(this)))
                .bounds(centerX - buttonWidth / 2, startY, buttonWidth, buttonHeight).build());

        addRenderableWidget(Button.builder(Component.literal("Multiplayer"),
                button -> minecraft.setScreen(new JoinMultiplayerScreen(this)))
                .bounds(centerX - buttonWidth / 2, startY + 31, buttonWidth, buttonHeight).build());

        addRenderableWidget(Button.builder(Component.literal("Options"),
                button -> minecraft.setScreen(new OptionsScreen(this, minecraft.options)))
                .bounds(centerX - buttonWidth / 2, startY + 62, buttonWidth, buttonHeight).build());

        addRenderableWidget(Button.builder(Component.literal("Quit Game"),
                button -> minecraft.stop())
                .bounds(centerX - buttonWidth / 2, startY + 93, buttonWidth, buttonHeight).build());

        addRenderableWidget(Button.builder(Component.literal("OverDrive Account"),
                button -> minecraft.setScreen(new OverdriveAccountScreen(this)))
                .bounds(centerX - buttonWidth / 2, startY + 124, buttonWidth, buttonHeight).build());
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics, mouseX, mouseY, delta);
        graphics.fill(0, 0, width, height, BACKDROP);

        int panelWidth = Math.min(560, width - 32);
        int panelHeight = Math.min(390, height - 32);
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;

        graphics.fill(left, top, left + panelWidth, top + panelHeight, PANEL);
        graphics.fill(left, top, left + panelWidth, top + 1, PANEL_BORDER);
        graphics.fill(left, top, left + 3, top + panelHeight, ACCENT);
        graphics.fill(left + 28, top + 30, left + 31, top + 82, ACCENT);

        graphics.drawString(font, Component.literal("OVERDRIVE"), left + 45, top + 38, PRIMARY, true);
        graphics.drawString(font, Component.literal("MINECRAFT CLIENT"), left + 45, top + 57, MUTED, false);
        graphics.drawString(font, Component.literal("A cleaner way to play."), left + 45, top + 91, PRIMARY, false);

        super.render(graphics, mouseX, mouseY, delta);

        String version = "Minecraft " + Minecraft.getInstance().getLaunchedVersion();
        graphics.drawString(font, version, left + 22, top + panelHeight - 22, MUTED, false);
        String footer = "OVERDRIVE  /  CLIENT";
        graphics.drawString(font, footer, left + panelWidth - font.width(footer) - 22,
                top + panelHeight - 22, MUTED, false);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
