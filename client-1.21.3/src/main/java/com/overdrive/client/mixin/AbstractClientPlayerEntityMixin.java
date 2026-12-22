package com.overdrive.client.mixin;

import com.overdrive.client.account.OverdriveTextures;
import com.overdrive.client.account.SharedCosmetics;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.client.util.SkinTextures;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkinTextures", at = @At("RETURN"), cancellable = true)
    private void overdrive$skinTextures(CallbackInfoReturnable<SkinTextures> cir) {
        SkinTextures original = cir.getReturnValue();
        if (original == null) return;

        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        Identifier customSkin = OverdriveTextures.skin(player.getUuid());
        if (customSkin == null) customSkin = SharedCosmetics.skin(player.getGameProfile().getName());
        Identifier customCape = OverdriveTextures.cape(player.getUuid());
        if (customCape == null) customCape = SharedCosmetics.cape(player.getGameProfile().getName());
        if (customSkin == null && customCape == null) return;

        cir.setReturnValue(new SkinTextures(
                customSkin == null ? original.texture() : customSkin,
                customSkin == null ? original.textureUrl() : null,
                customCape == null ? original.capeTexture() : customCape,
                original.elytraTexture(),
                original.model(),
                original.secure()
        ));
    }
}
