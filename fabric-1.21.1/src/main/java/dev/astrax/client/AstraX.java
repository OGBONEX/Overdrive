package dev.astrax.client;

import dev.astrax.core.*;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.HudRenderCallback;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.option.KeyBinding;
import net.minecraft.client.util.InputUtil;
import net.minecraft.client.gui.DrawContext;
import org.lwjgl.glfw.GLFW;
import java.nio.file.Path;
import java.io.IOException;

public class AstraX implements ClientModInitializer {
    public static final ModuleRegistry MODULES = ModuleRegistry.defaults();
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("astrax.properties");
    public static void save() {
        try { Config.save(CONFIG, MODULES); }
        catch (IOException e) { System.err.println("AstraX config save: " + e); }
    }
    @Override public void onInitializeClient() {
        try { Config.load(CONFIG, MODULES); }
        catch (IOException e) { System.err.println("AstraX config load: " + e); }
        net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
            if (!MODULES.all().stream().anyMatch(m -> m.id.equals("shulker") && m.enabled())) return;
            if (!(stack.getItem() instanceof net.minecraft.block.BlockItem block) ||
                !(block.getBlock() instanceof net.minecraft.block.ShulkerBoxBlock)) return;
            var contents = stack.get(net.minecraft.component.DataComponentTypes.CONTAINER);
            if (contents == null) return;
            contents.stream().filter(item -> !item.isEmpty()).limit(9).forEach(item ->
                lines.add(net.minecraft.text.Text.literal(item.getCount() + " x ").append(item.getName())));
        });
        KeyBinding menu = KeyBindingHelper.registerKeyBinding(new KeyBinding(
            "key.astrax.menu", InputUtil.Type.KEYSYM, GLFW.GLFW_KEY_RIGHT_SHIFT, "category.astrax"));
        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            InputHud.tick(client);
            while (menu.wasPressed()) if (client.currentScreen == null) client.setScreen(new AstraScreen(0));
        });
        HudRenderCallback.EVENT.register((context, tick) -> {
            var client = net.minecraft.client.MinecraftClient.getInstance();
            if (client.player == null || client.options.hudHidden || client.currentScreen instanceof AstraScreen) return;
            for (var m : MODULES.all()) if (m.hud && m.enabled()) {
                String label = label(m);
                if (label != null) drawHud(context, m, label, false);
            }
        });
    }
    public static String label(dev.astrax.core.Module m) {
        var c = net.minecraft.client.MinecraftClient.getInstance();
        if (c.player == null) return null;
        return switch (m.id) {
            case "cps" -> InputHud.cps();
            case "keystrokes" -> InputHud.keys(c);
            case "fps" -> c.getCurrentFps() + " FPS";
            case "coordinates" -> String.format(java.util.Locale.ROOT, "XYZ %.0f %.0f %.0f", c.player.getX(), c.player.getY(), c.player.getZ());
            default -> null;
        };
    }
    public static int hudWidth(String label) {
        return net.minecraft.client.MinecraftClient.getInstance().textRenderer.getWidth(label) + 12;
    }
    public static void drawHud(DrawContext ctx, dev.astrax.core.Module m, String label, boolean editing) {
        var c = net.minecraft.client.MinecraftClient.getInstance();
        int w = c.getWindow().getScaledWidth(), h = c.getWindow().getScaledHeight();
        var l = m.layout();
        float x = l.x() * w, y = l.y() * h, s = l.scale();
        var matrices = ctx.getMatrices();
        matrices.push(); matrices.translate(x, y, 0); matrices.scale(s, s, 1);
        ctx.fill(0, 0, hudWidth(label), 19, 0xD9161C29);
        ctx.fill(0, 0, 2, 19, 0xFF000000 | MODULES.accent());
        ctx.drawTextWithShadow(c.textRenderer, label, 6, 5, 0xFFFFFFFF);
        matrices.pop();
    }
}
