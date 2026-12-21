package com.overdrive.client.mixin;

import com.overdrive.client.account.OverdriveIdentity;
import net.minecraft.client.render.entity.EntityRenderer;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.text.Style;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;

/** Decorate only players whose OverDrive identity was confirmed by the server bridge. */
@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {
    private static final Identifier OVERDRIVE_BRAND_FONT = new Identifier("overdrive", "brand");

    @ModifyVariable(method = "renderLabelIfPresent", at = @At("HEAD"), argsOnly = true, ordinal = 0)
    private Text overdrive$playerLabel(Text original, Entity entity) {
        if (!(entity instanceof PlayerEntity) || OverdriveIdentity.identityFor(entity.getUuid()) == null) {
            return original;
        }
        return Text.literal("\uE000").setStyle(Style.EMPTY.withFont(OVERDRIVE_BRAND_FONT))
                .append(Text.literal(" | ").setStyle(Style.EMPTY.withColor(0xE12A3D)))
                .append(original.copy());
    }
}
