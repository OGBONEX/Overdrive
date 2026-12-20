package com.overdrive.client;

import com.overdrive.client.account.OverdriveIdentity;
import com.overdrive.client.gui.OverdriveTitleScreen;
import com.overdrive.client.network.OverdriveIdentityPayload;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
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
        PayloadTypeRegistry.playS2C().register(OverdriveIdentityPayload.ID, OverdriveIdentityPayload.CODEC);
        PayloadTypeRegistry.playC2S().register(OverdriveIdentityPayload.ID, OverdriveIdentityPayload.CODEC);
        ClientPlayNetworking.registerGlobalReceiver(OverdriveIdentityPayload.ID, (payload, context) -> {
            if ("identity".equals(payload.kind())) {
                context.client().execute(() -> OverdriveIdentity.recordServerIdentity(
                        payload.first(), payload.second(), payload.third()));
            } else if ("remove".equals(payload.kind())) {
                context.client().execute(() -> OverdriveIdentity.removeServerIdentity(payload.first()));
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
                        ClientPlayNetworking.send(new OverdriveIdentityPayload("auth", ticket, "", ""));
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
