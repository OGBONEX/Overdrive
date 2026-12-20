package com.overdrive.client.gui;

import com.overdrive.client.account.OverdriveIdentity;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.ButtonWidget;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.OrderedText;
import net.minecraft.text.Style;
import net.minecraft.text.Text;

public final class OverdriveAccountScreen extends Screen {
    private final Screen parent;
    private TextFieldWidget serviceUrl;
    private TextFieldWidget username;
    private TextFieldWidget password;
    private String message = "Sign in with your OverDrive account. Minecraft accounts are separate.";
    private boolean busy;

    public OverdriveAccountScreen(Screen parent) {
        super(Text.literal("OverDrive Account"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        int center = width / 2;
        int y = height / 2 - 72;
        serviceUrl = new TextFieldWidget(textRenderer, center - 145, y, 290, 20, Text.literal("Service URL"));
        serviceUrl.setMaxLength(200);
        serviceUrl.setText(OverdriveIdentity.baseUrl());
        username = new TextFieldWidget(textRenderer, center - 145, y + 29, 290, 20, Text.literal("Username"));
        username.setMaxLength(16);
        password = new TextFieldWidget(textRenderer, center - 145, y + 58, 290, 20, Text.literal("Password"));
        password.setMaxLength(128);
        password.setRenderTextProvider((value, firstCharacterIndex) ->
                OrderedText.styledForwardsVisitedString("•".repeat(value.length()), Style.EMPTY));
        addDrawableChild(serviceUrl);
        addDrawableChild(username);
        addDrawableChild(password);
        addDrawableChild(ButtonWidget.builder(Text.literal("Sign in"), button -> signIn())
                .dimensions(center - 145, y + 91, 140, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Sign out"), button -> {
            OverdriveIdentity.signOut();
            message = "Signed out.";
        }).dimensions(center + 5, y + 91, 140, 20).build());
        addDrawableChild(ButtonWidget.builder(Text.literal("Back"), button -> client.setScreen(parent))
                .dimensions(center - 70, y + 122, 140, 20).build());
        setInitialFocus(username);
    }

    private void signIn() {
        if (busy) return;
        if (username.getText().isBlank() || password.getText().isBlank()) {
            message = "Enter your OverDrive username and password.";
            return;
        }
        busy = true;
        message = "Signing in…";
        OverdriveIdentity.signIn(serviceUrl.getText(), username.getText(), password.getText())
                .whenComplete((result, error) -> client.execute(() -> {
                    busy = false;
                    message = error == null ? result : "Sign-in failed: " + rootMessage(error);
                    password.setText("");
                }));
    }

    private String rootMessage(Throwable error) {
        Throwable cause = error;
        while (cause.getCause() != null) cause = cause.getCause();
        return cause.getMessage() == null ? "Unknown error." : cause.getMessage();
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        renderBackground(context, mouseX, mouseY, delta);
        int center = width / 2;
        int top = height / 2 - 116;
        context.fill(center - 170, top, center + 170, top + 268, 0xE811161E);
        context.fill(center - 170, top, center + 170, top + 2, 0xFF30BE73);
        context.drawCenteredTextWithShadow(textRenderer, title, center, top + 14, 0xFFF1F4F8);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal("OverDrive account"), center, top + 34, 0xFF9AA6B5);
        context.drawTextWithShadow(textRenderer, Text.literal("Service URL"), center - 145, top + 53, 0xFF9AA6B5);
        context.drawTextWithShadow(textRenderer, Text.literal("Username"), center - 145, top + 82, 0xFF9AA6B5);
        context.drawTextWithShadow(textRenderer, Text.literal("Password"), center - 145, top + 111, 0xFF9AA6B5);
        super.render(context, mouseX, mouseY, delta);
        context.drawCenteredTextWithShadow(textRenderer, Text.literal(message), center, top + 232, 0xFFB9C6C0);
    }

    @Override
    public boolean shouldPause() { return false; }
}
