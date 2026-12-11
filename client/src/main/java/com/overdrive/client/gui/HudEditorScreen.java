package com.overdrive.client.gui;

import com.overdrive.client.OverdriveClient;
import com.overdrive.client.hud.HudLayout;
import com.overdrive.client.module.ClientModule;
import com.overdrive.client.module.ModuleCategory;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public final class HudEditorScreen extends Screen {
    private static final int PANEL = 0xB8141921;
    private static final int BORDER = 0xFF354252;
    private static final int LABEL = 0xE51B2430;
    private static final int WHITE = 0xFFF1F4F8;
    private static final int MUTED = 0xFF9AA6B5;

    private String draggingId;
    private int dragOffsetX;
    private int dragOffsetY;

    public HudEditorScreen() {
        super(Text.literal("OVERDRIVE HUD Editor"));
    }

    private List<ClientModule> visibleModules() {
        List<ClientModule> result = new ArrayList<>();
        for (ClientModule module : OverdriveClient.getModules().getByCategory(ModuleCategory.HUD)) {
            if (module.isEnabled()) {
                result.add(module);
            }
        }
        return result;
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, 0x99060A10);
        context.fill(16, 16, 280, 70, PANEL);
        context.fill(16, 16, 280, 17, OverdriveClient.getAccentColor());
        context.drawTextWithShadow(textRenderer, Text.literal("HUD EDITOR"), 28, 28, WHITE);
        context.drawText(textRenderer, Text.literal("Drag active elements to reposition · ESC to close"),
                28, 46, MUTED, false);

        for (ClientModule module : visibleModules()) {
            int x = HudLayout.getX(module.getId());
            int y = HudLayout.getY(module.getId());
            String preview = previewText(module);
            int boxWidth = textRenderer.getWidth(preview) + 14;
            int boxHeight = 18;
            boolean hovered = mouseX >= x - 5 && mouseX <= x + boxWidth
                    && mouseY >= y - 4 && mouseY <= y + boxHeight;
            context.fill(x - 5, y - 4, x + boxWidth, y + boxHeight, hovered ? 0xE52A3543 : LABEL);
            context.fill(x - 5, y - 4, x - 3, y + boxHeight, OverdriveClient.getAccentColor());
            context.drawTextWithShadow(textRenderer, Text.literal(preview), x + 2, y + 2, WHITE);
        }

        super.render(context, mouseX, mouseY, delta);
    }

    private String previewText(ClientModule module) {
        return switch (module.getId()) {
            case "coordinates" -> "XYZ  120  64  -38";
            case "fps" -> "FPS  144";
            case "ping" -> "PING  32 ms";
            case "direction" -> "NORTH";
            default -> module.getName();
        };
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0) {
            return super.mouseClicked(mouseX, mouseY, button);
        }
        List<ClientModule> modules = visibleModules();
        for (int index = modules.size() - 1; index >= 0; index--) {
            ClientModule module = modules.get(index);
            int x = HudLayout.getX(module.getId());
            int y = HudLayout.getY(module.getId());
            int boxWidth = textRenderer.getWidth(previewText(module)) + 14;
            if (mouseX >= x - 5 && mouseX <= x + boxWidth && mouseY >= y - 4 && mouseY <= y + 18) {
                draggingId = module.getId();
                dragOffsetX = (int) mouseX - x;
                dragOffsetY = (int) mouseY - y;
                return true;
            }
        }
        return true;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (draggingId != null && button == 0) {
            int x = Math.max(0, Math.min(width - 40, (int) mouseX - dragOffsetX));
            int y = Math.max(0, Math.min(height - 20, (int) mouseY - dragOffsetY));
            HudLayout.movePosition(draggingId, x, y);
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (button == 0) {
            if (draggingId != null) HudLayout.savePosition(draggingId);
            draggingId = null;
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
