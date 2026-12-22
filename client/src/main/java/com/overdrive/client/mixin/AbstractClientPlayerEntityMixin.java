package com.overdrive.client.mixin;

import com.overdrive.client.account.OverdriveTextures;
import com.overdrive.client.account.SharedCosmetics;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkinTexture", at = @At("HEAD"), cancellable = true)
    private void overdrive$skin(CallbackInfoReturnable<Identifier> cir) {
        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        Identifier skin = OverdriveTextures.skin(player.getUuid());
        if (skin == null) skin = SharedCosmetics.skin(player.getGameProfile().getName());
        if (skin != null) cir.setReturnValue(skin);
    }

    @Inject(method = "hasSkinTexture", at = @At("HEAD"), cancellable = true)
    private void overdrive$hasSkin(CallbackInfoReturnable<Boolean> cir) {
        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        if (OverdriveTextures.skin(player.getUuid()) != null || SharedCosmetics.skin(player.getGameProfile().getName()) != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getCapeTexture", at = @At("HEAD"), cancellable = true)
    private void overdrive$cape(CallbackInfoReturnable<Identifier> cir) {
        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        Identifier cape = OverdriveTextures.cape(player.getUuid());
        if (cape == null) cape = SharedCosmetics.cape(player.getGameProfile().getName());
        if (cape != null) cir.setReturnValue(cape);
    }

    @Inject(method = "canRenderCapeTexture", at = @At("HEAD"), cancellable = true)
    private void overdrive$canRenderCape(CallbackInfoReturnable<Boolean> cir) {
        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        if (OverdriveTextures.cape(player.getUuid()) != null || SharedCosmetics.cape(player.getGameProfile().getName()) != null) {
            cir.setReturnValue(true);
        }
    }
}
