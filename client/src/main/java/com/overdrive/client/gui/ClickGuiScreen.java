package com.overdrive.client.gui;

import com.overdrive.client.OverdriveClient;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

public final class ClickGuiScreen extends Screen {
    private static final int PANEL = 0xF014171D;
    private static final int PANEL_RAISED = 0xFF1B2028;
    private static final int BORDER = 0xFF303844;
    private static final int TEXT_PRIMARY = 0xFFF0F2F5;
    private static final int TEXT_MUTED = 0xFF9AA4B2;
    private static final int ACCENT = 0xFF5B9DFF;

    public ClickGuiScreen() {
        super(Text.literal("OVERDRIVE"));
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0xB9080A0E);

        int panelWidth = Math.min(720, Math.max(280, width - 32));
        int panelHeight = Math.min(440, Math.max(240, height - 32));
        int left = (width - panelWidth) / 2;
        int top = (height - panelHeight) / 2;
        int sidebarWidth = Math.min(172, panelWidth / 3);

        context.fill(left, top, left + panelWidth, top + panelHeight, PANEL);
        context.fill(left, top, left + panelWidth, top + 1, BORDER);
        context.fill(left, top + 1, left + sidebarWidth, top + panelHeight, 0xFF11151B);
        context.fill(left + sidebarWidth, top + 1, left + sidebarWidth + 1, top + panelHeight, BORDER);

        context.fill(left + 24, top + 24, left + 27, top + 47, ACCENT);
        context.drawTextWithShadow(textRenderer, Text.literal("OVERDRIVE"), left + 38, top + 25, TEXT_PRIMARY);
        context.drawText(textRenderer, Text.literal("CLIENT"), left + 38, top + 39, TEXT_MUTED, false);

        context.drawText(textRenderer, Text.literal("WORKSPACE"), left + 20, top + 82, TEXT_MUTED, false);
        context.fill(left + 16, top + 100, left + sidebarWidth - 16, top + 124, PANEL_RAISED);
        context.fill(left + 16, top + 100, left + 18, top + 124, ACCENT);
        context.drawTextWithShadow(textRenderer, Text.literal("Overview"), left + 28, top + 108, TEXT_PRIMARY);

        context.drawText(textRenderer, Text.literal("MODULE CATEGORIES"), left + 20, top + 146, TEXT_MUTED, false);
        String[] categories = {"HUD", "Visual", "Utility", "Performance", "Interface"};
        int categoryY = top + 166;
        for (String category : categories) {
            context.drawText(textRenderer, Text.literal(category), left + 28, categoryY, TEXT_MUTED, false);
            categoryY += 22;
        }

        int contentLeft = left + sidebarWidth + 28;
        int contentRight = left + panelWidth - 28;
        context.drawTextWithShadow(textRenderer, Text.literal("Client overview"), contentLeft, top + 30, TEXT_PRIMARY);
        context.drawText(textRenderer, Text.literal("A focused workspace for your client modules."),
                contentLeft, top + 48, TEXT_MUTED, false);

        int cardTop = top + 82;
        context.fill(contentLeft, cardTop, contentRight, cardTop + 82, PANEL_RAISED);
        context.fill(contentLeft, cardTop, contentRight, cardTop + 1, BORDER);
        context.drawTextWithShadow(textRenderer, Text.literal("MODULES"), contentLeft + 16, cardTop + 14, TEXT_MUTED);
        context.drawTextWithShadow(textRenderer, Text.literal(Integer.toString(OverdriveClient.getModules().getAll().size())),
                contentLeft + 16, cardTop + 34, TEXT_PRIMARY);
        context.drawText(textRenderer, Text.literal("registered"), contentLeft + 34, cardTop + 36, TEXT_MUTED, false);

        int emptyTop = cardTop + 98;
        context.drawTextWithShadow(textRenderer, Text.literal("No modules registered yet"), contentLeft, emptyTop, TEXT_PRIMARY);
        context.drawText(textRenderer, Text.literal("The module framework is ready. Features will appear here as they are implemented."),
                contentLeft, emptyTop + 18, TEXT_MUTED, false);

        context.drawText(textRenderer, Text.literal("BUILD 0.1.0-ALPHA  •  RIGHT SHIFT TO OPEN"),
                contentLeft, top + panelHeight - 28, TEXT_MUTED, false);

        super.render(context, mouseX, mouseY, delta);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
