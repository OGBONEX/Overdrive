package com.overdrive.neoforge.client;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;

/** NeoForge nameplate integration. The verified-identity bridge gate is a follow-up port. */
public final class NeoForgeNameplateHandler {
    private NeoForgeNameplateHandler() {}

    @SubscribeEvent
    public static void onRenderNameTag(RenderNameTagEvent event) {
        // Do not brand unverified players. Native identity networking is not ported yet.
        if (event.getEntity() instanceof Player && isVerifiedOverdrivePlayer(event.getEntity().getUUID())) {
            event.setContent(Component.literal("OD").withStyle(ChatFormatting.RED)
                    .append(Component.literal(" | ").withStyle(ChatFormatting.DARK_RED))
                    .append(event.getContent()));
        }
    }
    private static boolean isVerifiedOverdrivePlayer(java.util.UUID playerId) {
        // Fail closed until the native loader identity channel is implemented.
        return false;
    }
}
