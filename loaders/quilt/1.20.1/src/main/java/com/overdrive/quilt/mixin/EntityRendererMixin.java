package com.overdrive.quilt.mixin;

import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Formatting;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Quilt nameplate integration. Verified OverDrive identity filtering is still pending. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    @ModifyVariable(method = "renderLabelIfPresent", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Text overdrive$brandPlayerLabel(Text original, Entity entity) {
        if (!(entity instanceof PlayerEntity)) return original;
        return Text.literal("OD").setStyle(Style.EMPTY.withColor(Formatting.RED))
                .append(Text.literal(" | ").setStyle(Style.EMPTY.withColor(Formatting.DARK_RED)))
                .append(original.copy());
    }
}
