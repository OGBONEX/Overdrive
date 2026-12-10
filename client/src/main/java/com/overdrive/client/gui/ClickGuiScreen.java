package com.overdrive.client.gui;

import com.overdrive.client.OverdriveClient;
import com.overdrive.client.module.BooleanSetting;
import com.overdrive.client.module.ClientModule;
import com.overdrive.client.module.ModuleCategory;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.gui.screen.Screen;
import net.minecraft.client.gui.widget.TextFieldWidget;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class ClickGuiScreen extends Screen {
    private static final int BACKDROP = 0xB9080A0E;
    private static final int PANEL = 0xFF15191F;
    private static final int SIDEBAR = 0xFF11151A;
    private static final int SURFACE = 0xFF1D232B;
    private static final int SURFACE_HOVER = 0xFF252D37;
    private static final int BORDER = 0xFF303A46;
    private static final int TEXT_PRIMARY = 0xFFF0F2F5;
    private static final int TEXT_MUTED = 0xFF929EAD;
    private static final int GREEN = 0xFF75C69A;
    private static final int RED = 0xFFCF8585;
    private static final int[] ACCENTS = {0xFF6C9EFF, 0xFF9A83E8, 0xFF69B9AE, 0xFFE0A66B};

    private ModuleCategory selectedCategory = ModuleCategory.HUD;
    private ClientModule selectedModule;
    private TextFieldWidget searchField;
    private int panelX;
    private int panelY;
    private int panelWidth;
    private int panelHeight;
    private boolean dragging;
    private int dragOffsetX;
    private int dragOffsetY;

    public ClickGuiScreen() {
        super(Text.literal("OVERDRIVE"));
    }

    @Override
    protected void init() {
        panelWidth = Math.min(780, width - 32);
        panelHeight = Math.min(470, height - 32);
        panelX = OverdriveClient.getGuiX() >= 0 ? OverdriveClient.getGuiX() : (width - panelWidth) / 2;
        panelY = OverdriveClient.getGuiY() >= 0 ? OverdriveClient.getGuiY() : (height - panelHeight) / 2;
        clampPanel();

        int contentX = panelX + 190;
        searchField = new TextFieldWidget(textRenderer, contentX, panelY + 43, 238, 20, Text.literal("Search modules"));
        searchField.setPlaceholder(Text.literal("Search modules"));
        searchField.setMaxLength(48);
        addDrawableChild(searchField);
    }

    @Override
    public void render(DrawContext context, int mouseX, int mouseY, float delta) {
        context.fill(0, 0, width, height, BACKDROP);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + panelHeight, PANEL);
        context.fill(panelX, panelY, panelX + panelWidth, panelY + 1, BORDER);
        context.fill(panelX, panelY + 1, panelX + 174, panelY + panelHeight, SIDEBAR);
        context.fill(panelX + 174, panelY + 1, panelX + 175, panelY + panelHeight, BORDER);

        int accent = OverdriveClient.getAccentColor();
        context.fill(panelX + 22, panelY + 20, panelX + 25, panelY + 46, accent);
        context.drawTextWithShadow(textRenderer, Text.literal("OVERDRIVE"), panelX + 36, panelY + 22, TEXT_PRIMARY);
        context.drawText(textRenderer, Text.literal("CLIENT"), panelX + 36, panelY + 36, TEXT_MUTED, false);
        context.drawText(textRenderer, Text.literal("WORKSPACE"), panelX + 20, panelY + 78, TEXT_MUTED, false);

        int categoryY = panelY + 98;
        for (ModuleCategory category : ModuleCategory.values()) {
            boolean selected = category == selectedCategory;
            int rowTop = categoryY - 5;
            if (selected) {
                context.fill(panelX + 12, rowTop, panelX + 160, rowTop + 25, SURFACE);
                context.fill(panelX + 12, rowTop, panelX + 14, rowTop + 25, accent);
            }
            context.drawText(textRenderer, Text.literal(category.getDisplayName()),
                    panelX + 25, categoryY + 2, selected ? TEXT_PRIMARY : TEXT_MUTED, false);
            categoryY += 31;
        }

        context.drawText(textRenderer, Text.literal("BUILD 0.2.0"), panelX + 20,
                panelY + panelHeight - 25, TEXT_MUTED, false);

        int contentX = panelX + 198;
        int contentRight = panelX + panelWidth - 24;
        context.drawTextWithShadow(textRenderer, Text.literal(selectedCategory.getDisplayName()),
                contentX, panelY + 19, TEXT_PRIMARY);
        context.drawText(textRenderer, Text.literal("Client modules and their settings"),
                contentX, panelY + 30, TEXT_MUTED, false);

        int swatchX = contentRight - 18;
        context.fill(swatchX, panelY + 19, swatchX + 14, panelY + 33, accent);
        context.drawText(textRenderer, Text.literal("ACCENT"), swatchX - 48, panelY + 22, TEXT_MUTED, false);

        renderModuleList(context, mouseX, mouseY, contentX, panelY + 78, contentRight);
        renderSelectedModule(context, contentX + 300, panelY + 78, contentRight, mouseX, mouseY);

        super.render(context, mouseX, mouseY, delta);
    }

    private void renderModuleList(DrawContext context, int mouseX, int mouseY,
                                  int left, int top, int right) {
        List<ClientModule> modules = filteredModules();
        int rowY = top;
        int listRight = Math.min(left + 278, right - 270);

        if (listRight <= left + 80) {
            listRight = right;
        }

        for (ClientModule module : modules) {
            int rowBottom = rowY + 48;
            boolean hovered = mouseX >= left && mouseX <= listRight && mouseY >= rowY && mouseY <= rowBottom;
            context.fill(left, rowY, listRight, rowBottom - 1, hovered ? SURFACE_HOVER : SURFACE);
            context.fill(left, rowY, left + 2, rowBottom - 1,
                    module.isEnabled() ? OverdriveClient.getAccentColor() : BORDER);
            context.drawTextWithShadow(textRenderer, Text.literal(module.getName()),
                    left + 12, rowY + 9, TEXT_PRIMARY);
            context.drawText(textRenderer, Text.literal(module.getDescription()),
                    left + 12, rowY + 25, TEXT_MUTED, false);

            int toggleX = listRight - 43;
            int toggleColor = module.isEnabled() ? 0xFF294B40 : 0xFF343B45;
            context.fill(toggleX, rowY + 15, toggleX + 31, rowY + 30, toggleColor);
            int knobX = module.isEnabled() ? toggleX + 18 : toggleX + 3;
            context.fill(knobX, rowY + 18, knobX + 9, rowY + 27,
                    module.isEnabled() ? GREEN : TEXT_MUTED);
            rowY += 56;
        }

        if (modules.isEmpty()) {
            context.drawTextWithShadow(textRenderer, Text.literal("No matching modules"),
                    left + 4, top + 12, TEXT_PRIMARY);
            context.drawText(textRenderer, Text.literal("Try another search or category."),
                    left + 4, top + 30, TEXT_MUTED, false);
        }
    }

    private void renderSelectedModule(DrawContext context, int left, int top, int right,
                                      int mouseX, int mouseY) {
        int panelRight = right;
        context.fill(left, top, panelRight, panelY + panelHeight - 48, SIDEBAR);
        context.fill(left, top, left + 1, panelY + panelHeight - 48, BORDER);

        if (selectedModule == null || selectedModule.getCategory() != selectedCategory) {
            selectedModule = filteredModules().stream().findFirst().orElse(null);
        }
        if (selectedModule == null) {
            context.drawTextWithShadow(textRenderer, Text.literal("Module details"),
                    left + 16, top + 16, TEXT_PRIMARY);
            context.drawText(textRenderer, Text.literal("Select a module to inspect its options."),
                    left + 16, top + 35, TEXT_MUTED, false);
            return;
        }

        context.drawTextWithShadow(textRenderer, Text.literal(selectedModule.getName()),
                left + 16, top + 16, TEXT_PRIMARY);
        context.drawText(textRenderer, Text.literal(selectedModule.getDescription()),
                left + 16, top + 35, TEXT_MUTED, false);
        context.drawText(textRenderer, Text.literal(selectedModule.isEnabled() ? "ENABLED" : "DISABLED"),
                left + 16, top + 58, selectedModule.isEnabled() ? GREEN : TEXT_MUTED, false);
        context.drawText(textRenderer, Text.literal("SETTINGS"),
                left + 16, top + 91, TEXT_MUTED, false);

        int settingY = top + 112;
        for (BooleanSetting setting : selectedModule.getSettings()) {
            context.drawText(textRenderer, Text.literal(setting.getName()),
                    left + 16, settingY, TEXT_PRIMARY, false);
            context.drawText(textRenderer, Text.literal(setting.getDescription()),
                    left + 16, settingY + 14, TEXT_MUTED, false);
            int switchX = panelRight - 43;
            context.fill(switchX, settingY - 2, switchX + 27, settingY + 13,
                    setting.getValue() ? 0xFF294B40 : 0xFF343B45);
            context.fill(setting.getValue() ? switchX + 15 : switchX + 3,
                    settingY + 1, (setting.getValue() ? switchX + 15 : switchX + 3) + 9,
                    settingY + 10, setting.getValue() ? GREEN : TEXT_MUTED);
            settingY += 45;
        }

        if (selectedModule.getSettings().isEmpty()) {
            context.drawText(textRenderer, Text.literal("No configurable options."),
                    left + 16, settingY, TEXT_MUTED, false);
        }
    }

    private List<ClientModule> filteredModules() {
        String query = searchField == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        List<ClientModule> matches = new ArrayList<>();
        for (ClientModule module : OverdriveClient.getModules().getByCategory(selectedCategory)) {
            if (query.isEmpty()
                    || module.getName().toLowerCase(Locale.ROOT).contains(query)
                    || module.getDescription().toLowerCase(Locale.ROOT).contains(query)) {
                matches.add(module);
            }
        }
        return matches;
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (super.mouseClicked(mouseX, mouseY, button)) {
            return true;
        }
        if (button != 0) {
            return false;
        }

        if (mouseX >= panelX && mouseX <= panelX + panelWidth
                && mouseY >= panelY && mouseY <= panelY + 40) {
            dragging = true;
            dragOffsetX = (int) mouseX - panelX;
            dragOffsetY = (int) mouseY - panelY;
            return true;
        }

        int categoryY = panelY + 93;
        for (ModuleCategory category : ModuleCategory.values()) {
            if (mouseX >= panelX + 10 && mouseX <= panelX + 164
                    && mouseY >= categoryY && mouseY <= categoryY + 25) {
                selectedCategory = category;
                selectedModule = null;
                return true;
            }
            categoryY += 31;
        }

        int contentX = panelX + 198;
        int contentRight = panelX + panelWidth - 24;
        if (mouseX >= contentRight - 68 && mouseX <= contentRight
                && mouseY >= panelY + 16 && mouseY <= panelY + 38) {
            OverdriveClient.setAccentColor(nextAccent(OverdriveClient.getAccentColor()));
            return true;
        }

        int listRight = Math.min(contentX + 278, contentRight - 270);
        if (listRight <= contentX + 80) {
            listRight = contentRight;
        }
        int rowY = panelY + 78;
        for (ClientModule module : filteredModules()) {
            if (mouseX >= contentX && mouseX <= listRight
                    && mouseY >= rowY && mouseY <= rowY + 47) {
                if (mouseX >= listRight - 50) {
                    module.toggle();
                    OverdriveClient.saveModuleState(module);
                } else {
                    selectedModule = module;
                }
                return true;
            }
            rowY += 56;
        }

        if (selectedModule != null) {
            int detailsLeft = contentX + 300;
            int settingY = panelY + 78 + 112;
            for (BooleanSetting setting : selectedModule.getSettings()) {
                if (mouseX >= detailsLeft && mouseX <= contentRight
                        && mouseY >= settingY - 4 && mouseY <= settingY + 18) {
                    setting.toggle();
                    OverdriveClient.saveSetting(selectedModule, setting);
                    return true;
                }
                settingY += 45;
            }
            if (mouseX >= detailsLeft && mouseX <= contentRight
                    && mouseY >= panelY + 78 + 52 && mouseY <= panelY + 78 + 77) {
                selectedModule.toggle();
                OverdriveClient.saveModuleState(selectedModule);
                return true;
            }
        }
        return false;
    }

    @Override
    public boolean mouseDragged(double mouseX, double mouseY, int button, double deltaX, double deltaY) {
        if (dragging && button == 0) {
            panelX = (int) mouseX - dragOffsetX;
            panelY = (int) mouseY - dragOffsetY;
            clampPanel();
            return true;
        }
        return super.mouseDragged(mouseX, mouseY, button, deltaX, deltaY);
    }

    @Override
    public boolean mouseReleased(double mouseX, double mouseY, int button) {
        if (dragging && button == 0) {
            dragging = false;
            OverdriveClient.saveGuiPosition(panelX, panelY);
            return true;
        }
        return super.mouseReleased(mouseX, mouseY, button);
    }

    private int nextAccent(int current) {
        for (int index = 0; index < ACCENTS.length; index++) {
            if (ACCENTS[index] == current) {
                return ACCENTS[(index + 1) % ACCENTS.length];
            }
        }
        return ACCENTS[0];
    }

    private void clampPanel() {
        panelX = Math.max(8, Math.min(panelX, width - panelWidth - 8));
        panelY = Math.max(8, Math.min(panelY, height - panelHeight - 8));
    }

    @Override
    public boolean shouldPause() {
        return false;
    }
}
