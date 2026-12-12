package com.overdrive.client.gui;

import com.overdrive.client.account.OverdriveIdentity;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class OverdriveAccountScreen extends Screen {
    private final Screen parent;
    private EditBox serviceUrl;
    private EditBox username;
    private EditBox password;
    private String message = "Sign in with your OverDrive account. Minecraft accounts are separate.";
    private boolean busy;

    public OverdriveAccountScreen(Screen parent) {
        super(Component.literal("OverDrive Account"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int y = height / 2 - 72;
        serviceUrl = new EditBox(font, center - 145, y, 290, 20, Component.literal("Service URL"));
        serviceUrl.setMaxLength(200);
        serviceUrl.setValue(OverdriveIdentity.baseUrl());
        username = new EditBox(font, center - 145, y + 29, 290, 20, Component.literal("Username"));
        username.setMaxLength(16);
        password = new EditBox(font, center - 145, y + 58, 290, 20, Component.literal("Password"));
        password.setMaxLength(128);
        password.setPasswordMode(true);
        addRenderableWidget(serviceUrl);
        addRenderableWidget(username);
        addRenderableWidget(password);
        addRenderableWidget(Button.builder(Component.literal("Sign in"), button -> signIn())
                .bounds(center - 145, y + 91, 140, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Sign out"), button -> {
            OverdriveIdentity.signOut();
            message = "Signed out.";
        }).bounds(center + 5, y + 91, 140, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Back"), button -> minecraft.setScreen(parent))
                .bounds(center - 70, y + 122, 140, 20).build());
        setInitialFocus(username);
    }

    private void signIn() {
        if (busy) return;
        if (username.getValue().isBlank() || password.getValue().isBlank()) {
            message = "Enter your OverDrive username and password.";
            return;
        }
        busy = true;
        message = "Signing in…";
        OverdriveIdentity.signIn(serviceUrl.getValue(), username.getValue(), password.getValue())
                .whenComplete((result, error) -> minecraft.execute(() -> {
                    busy = false;
                    message = error == null ? result : "Sign-in failed: " + rootMessage(error);
                    password.setValue("");
                }));
    }

    private String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? "Unknown error." : cause.getMessage();
    }

    @Override
    public void render(GuiGraphics graphics, int mouseX, int mouseY, float delta) {
        renderBackground(graphics, mouseX, mouseY, delta);
        int center = width / 2;
        int top = height / 2 - 116;
        graphics.fill(center - 170, top, center + 170, top + 268, 0xE811161E);
        graphics.fill(center - 170, top, center + 170, top + 2, 0xFF30BE73);
        graphics.drawCenteredString(font, title, center, top + 14, 0xFFF1F4F8);
        graphics.drawCenteredString(font, Component.literal("OverDrive account"), center, top + 34, 0xFF9AA6B5);
        graphics.drawString(font, "Service URL", center - 145, top + 53, 0xFF9AA6B5);
        graphics.drawString(font, "Username", center - 145, top + 82, 0xFF9AA6B5);
        graphics.drawString(font, "Password", center - 145, top + 111, 0xFF9AA6B5);
        super.render(graphics, mouseX, mouseY, delta);
        graphics.drawCenteredString(font, message, center, top + 232, 0xFFB9C6C0);
    }

    @Override
    public boolean isPauseScreen() { return false; }
}
