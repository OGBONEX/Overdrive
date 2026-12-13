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
    public static final Identifier IDENTITY_CHANNEL = Identifier.tryParse("overdrive:identity");
    private static boolean ticketRequested;
    private static int ticketRetryDelayTicks;
    private static long observedSessionRevision;

    @Override
    public void onInitializeClient() {
        observedSessionRevision = OverdriveIdentity.sessionRevision();
        ClientPlayNetworking.registerGlobalReceiver(IDENTITY_CHANNEL, (client, handler, buf, responseSender) -> {
            try {
                String kind = buf.readString(32);
                if ("identity".equals(kind)) {
                    String minecraftId = buf.readString(36);
                    String overdriveId = buf.readString(36);
                    String username = buf.readString(32);
                    client.execute(() -> OverdriveIdentity.recordServerIdentity(minecraftId, overdriveId, username));
                } else if ("remove".equals(kind)) {
                    String minecraftId = buf.readString(36);
                    client.execute(() -> OverdriveIdentity.removeServerIdentity(minecraftId));
                }
            } catch (RuntimeException ignored) {
                // Ignore malformed or oversized identity messages from a server.
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> {
            ticketRequested = false;
            ticketRetryDelayTicks = 0;
            OverdriveIdentity.clearServerIdentities();
        });

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            long currentSessionRevision = OverdriveIdentity.sessionRevision();
            if (currentSessionRevision != observedSessionRevision) {
                observedSessionRevision = currentSessionRevision;
                ticketRequested = false;
                ticketRetryDelayTicks = 0;
            }
            if (client.getNetworkHandler() == null) {
                ticketRequested = false;
                ticketRetryDelayTicks = 0;
            } else if (ticketRetryDelayTicks > 0) {
                ticketRetryDelayTicks--;
            } else if (!ticketRequested && OverdriveIdentity.isSignedIn()
                    && ClientPlayNetworking.canSend(IDENTITY_CHANNEL)) {
                // The server may announce its plugin channel after the JOIN event.
                // Retry on ticks so a late channel registration does not skip sign-in.
                ticketRequested = true;
                var connection = client.getNetworkHandler();
                OverdriveIdentity.requestTicket().thenAccept(ticket -> client.execute(() -> {
                    if (ticket == null) {
                        ticketRequested = false;
                        ticketRetryDelayTicks = 100;
                        return;
                    }
                    if (client.getNetworkHandler() == connection
                            && OverdriveIdentity.isSignedIn()
                            && ClientPlayNetworking.canSend(IDENTITY_CHANNEL)) {
                        var payload = PacketByteBufs.create();
                        payload.writeString("auth");
                        payload.writeString(ticket);
                        ClientPlayNetworking.send(IDENTITY_CHANNEL, payload);
                    } else {
                        ticketRequested = false;
                        ticketRetryDelayTicks = 100;
                    }
                }));
            }

            if (client.currentScreen instanceof TitleScreen
                    && !(client.currentScreen instanceof OverdriveTitleScreen)) {
                client.setScreen(new OverdriveTitleScreen());
            }
        });
    }
}
