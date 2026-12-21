package com.overdrive.neoforge;

import com.overdrive.neoforge.client.NeoForgeNameplateHandler;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.common.Mod;
import net.neoforged.fml.ModContainer;
import net.neoforged.neoforge.common.NeoForge;

@Mod("overdrive")
public final class OverdriveNeoForge {
    public OverdriveNeoForge(IEventBus modEventBus, ModContainer modContainer) {
        NeoForge.EVENT_BUS.register(NeoForgeNameplateHandler.class);
    }
}
