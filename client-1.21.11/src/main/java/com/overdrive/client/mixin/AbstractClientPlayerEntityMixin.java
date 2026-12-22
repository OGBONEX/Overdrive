package com.overdrive.client.mixin;

import com.overdrive.client.account.OverdriveTextures;
import com.overdrive.client.account.SharedCosmetics;
import net.minecraft.client.network.AbstractClientPlayerEntity;
import net.minecraft.entity.player.SkinTextures;
import net.minecraft.util.AssetInfo;
import net.minecraft.util.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractClientPlayerEntity.class)
public abstract class AbstractClientPlayerEntityMixin {
    @Inject(method = "getSkin", at = @At("RETURN"), cancellable = true)
    private void overdrive$skin(CallbackInfoReturnable<SkinTextures> cir) {
        SkinTextures original = cir.getReturnValue();
        if (original == null) return;

        AbstractClientPlayerEntity player = (AbstractClientPlayerEntity) (Object) this;
        Identifier customSkin = OverdriveTextures.skin(player.getUuid());
        if (customSkin == null) customSkin = SharedCosmetics.skin(player.getGameProfile().getName());
        Identifier customCape = OverdriveTextures.cape(player.getUuid());
        if (customCape == null) customCape = SharedCosmetics.cape(player.getGameProfile().getName());
        if (customSkin == null && customCape == null) return;

        AssetInfo.TextureAsset body = customSkin == null
                ? original.body()
                : new AssetInfo.TextureAssetInfo(customSkin, customSkin);
        AssetInfo.TextureAsset cape = customCape == null
                ? original.cape()
                : new AssetInfo.TextureAssetInfo(customCape, customCape);

        cir.setReturnValue(new SkinTextures(body, cape, original.elytra(),
                original.model(), original.secure()));
    }
}
