package com.overdrive.forge;

import com.overdrive.forge.client.ForgeNameplateHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.Mod;

@Mod("overdrive")
public final class OverdriveForge {
    public OverdriveForge() {
        MinecraftForge.EVENT_BUS.register(ForgeNameplateHandler.class);
    }
}
