package com.overdrive.client.mixin;

import com.overdrive.client.account.OverdriveTextures;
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
        Identifier skin = OverdriveTextures.skin(((AbstractClientPlayerEntity) (Object) this).getUuid());
        if (skin != null) cir.setReturnValue(skin);
    }

    @Inject(method = "hasSkinTexture", at = @At("HEAD"), cancellable = true)
    private void overdrive$hasSkin(CallbackInfoReturnable<Boolean> cir) {
        if (OverdriveTextures.skin(((AbstractClientPlayerEntity) (Object) this).getUuid()) != null) {
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "getCapeTexture", at = @At("HEAD"), cancellable = true)
    private void overdrive$cape(CallbackInfoReturnable<Identifier> cir) {
        Identifier cape = OverdriveTextures.cape(((AbstractClientPlayerEntity) (Object) this).getUuid());
        if (cape != null) cir.setReturnValue(cape);
    }

    @Inject(method = "canRenderCapeTexture", at = @At("HEAD"), cancellable = true)
    private void overdrive$canRenderCape(CallbackInfoReturnable<Boolean> cir) {
        if (OverdriveTextures.cape(((AbstractClientPlayerEntity) (Object) this).getUuid()) != null) {
            cir.setReturnValue(true);
        }
    }
}
