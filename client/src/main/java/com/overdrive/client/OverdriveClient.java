package com.overdrive.client;

import com.overdrive.client.account.OverdriveIdentity;
import com.overdrive.client.gui.OverdriveTitleScreen;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PacketByteBufs;
import net.minecraft.client.gui.screen.TitleScreen;
import net.minecraft.util.Identifier;

public final class OverdriveClient implements ClientModInitializer {
    public static final Identifier IDENTITY_CHANNEL = new Identifier("overdrive", "identity");

    @Override
    public void onInitializeClient() {
        ClientPlayNetworking.registerGlobalReceiver(IDENTITY_CHANNEL, (client, handler, buf, responseSender) -> {
            String kind = buf.readString(32);
            if ("identity".equals(kind)) {
                String minecraftId = buf.readString(36);
                String overdriveId = buf.readString(36);
                String username = buf.readString(32);
                client.execute(() -> OverdriveIdentity.recordServerIdentity(minecraftId, overdriveId, username));
            }
        });

        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (!ClientPlayNetworking.canSend(IDENTITY_CHANNEL)) return;
            OverdriveIdentity.requestTicket().thenAccept(ticket -> client.execute(() -> {
                if (ticket != null && client.getNetworkHandler() == handler && ClientPlayNetworking.canSend(IDENTITY_CHANNEL)) {
                    var payload = PacketByteBufs.create();
                    payload.writeString("auth");
                    payload.writeString(ticket);
                    ClientPlayNetworking.send(IDENTITY_CHANNEL, payload);
                }
            }));
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> OverdriveIdentity.clearServerIdentities());

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            if (client.currentScreen instanceof TitleScreen
                    && !(client.currentScreen instanceof OverdriveTitleScreen)) {
                client.setScreen(new OverdriveTitleScreen());
            }
        });
    }
}
