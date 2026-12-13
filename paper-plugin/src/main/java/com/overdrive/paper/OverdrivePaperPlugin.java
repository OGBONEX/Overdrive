package com.overdrive.paper;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.plugin.IllegalPluginAccessException;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.plugin.messaging.PluginMessageListener;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

public final class OverdrivePaperPlugin extends JavaPlugin implements PluginMessageListener, Listener {
    private static final String CHANNEL = "overdrive:identity";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
    private final Map<UUID, Identity> verifiedIdentities = new ConcurrentHashMap<>();
    private String backendUrl;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        backendUrl = getConfig().getString("backend-url", "http://127.0.0.1:8080").replaceAll("/+$", "");
        if (!backendUrl.startsWith("https://") && !backendUrl.equals("http://127.0.0.1:8080") && !backendUrl.equals("http://localhost:8080")) {
            getLogger().severe("The backend URL must use HTTPS (localhost is allowed for development). Disabling bridge.");
            getServer().getPluginManager().disablePlugin(this);
            return;
        }
        getServer().getPluginManager().registerEvents(this, this);
        getServer().getMessenger().registerIncomingPluginChannel(this, CHANNEL, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
        getLogger().info("OverDrive identity bridge enabled. Backend: " + backendUrl);
    }

    @Override
    public void onDisable() {
        verifiedIdentities.clear();
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player sender, byte[] message) {
        if (!CHANNEL.equals(channel) || sender == null || message.length > 2048) return;
        String type;
        String ticket;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
            type = readString(in);
            if (!"auth".equals(type)) return;
            ticket = readString(in);
            if (in.available() != 0 || ticket.length() < 40 || ticket.length() > 200) return;
        } catch (Exception ex) {
            return;
        }
        final String receivedTicket = ticket;
        final UUID minecraftId = sender.getUniqueId();
        final String accountName = sender.getName();
        java.util.concurrent.CompletableFuture.supplyAsync(() -> validateTicket(receivedTicket))
                .thenAccept(identity -> {
                    if (identity == null || !isEnabled()) return;
                    try {
                        Bukkit.getScheduler().runTask(this, () -> {
                            if (!isEnabled()) return;
                            Player current = Bukkit.getPlayer(minecraftId);
                            if (current == null || !current.isOnline()) return;

                            verifiedIdentities.put(minecraftId, identity);
                            byte[] newIdentity = encodeIdentity(minecraftId, identity.id, identity.username);
                            for (Player viewer : Bukkit.getOnlinePlayers()) {
                                viewer.sendPluginMessage(this, CHANNEL, newIdentity);
                            }

                            // A player joining later also needs the identities of players already online.
                            for (Map.Entry<UUID, Identity> entry : verifiedIdentities.entrySet()) {
                                if (entry.getKey().equals(minecraftId)) continue;
                                current.sendPluginMessage(this, CHANNEL,
                                        encodeIdentity(entry.getKey(), entry.getValue().id, entry.getValue().username));
                            }
                            getLogger().fine("Verified OverDrive account " + identity.username + " for " + accountName);
                        });
                    } catch (IllegalPluginAccessException ignored) {
                        // The plugin was disabled while the backend request was in flight.
                    }
                });
    }

    @EventHandler
    public void onPlayerQuit(PlayerQuitEvent event) {
        UUID minecraftId = event.getPlayer().getUniqueId();
        if (verifiedIdentities.remove(minecraftId) == null) return;
        byte[] removal = encodeRemoval(minecraftId);
        for (Player viewer : Bukkit.getOnlinePlayers()) {
            if (!viewer.getUniqueId().equals(minecraftId)) {
                viewer.sendPluginMessage(this, CHANNEL, removal);
            }
        }
    }

    private Identity validateTicket(String ticket) {
        try {
            JsonObject body = new JsonObject();
            body.addProperty("ticket", ticket);
            HttpRequest request = HttpRequest.newBuilder(URI.create(backendUrl + "/v1/server-tickets/consume"))
                    .timeout(Duration.ofSeconds(12)).header("Content-Type", "application/json")
                    .POST(HttpRequest.BodyPublishers.ofString(body.toString())).build();
            HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) return null;
            JsonObject player = JsonParser.parseString(response.body()).getAsJsonObject().getAsJsonObject("player");
            return new Identity(UUID.fromString(player.get("id").getAsString()),
                    player.get("username").getAsString());
        } catch (Exception ex) {
            getLogger().warning("Could not validate an OverDrive identity ticket: " + ex.getMessage());
            return null;
        }
    }

    private byte[] encodeIdentity(UUID minecraftId, UUID overdriveId, String username) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                writeString(out, "identity");
                writeString(out, minecraftId.toString());
                writeString(out, overdriveId.toString());
                writeString(out, username);
            }
            return bytes.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private byte[] encodeRemoval(UUID minecraftId) {
        try {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (DataOutputStream out = new DataOutputStream(bytes)) {
                writeString(out, "remove");
                writeString(out, minecraftId.toString());
            }
            return bytes.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static String readString(DataInputStream in) throws java.io.IOException {
        int length = 0;
        int shift = 0;
        byte current;
        do {
            current = in.readByte();
            length |= (current & 0x7F) << shift;
            shift += 7;
            if (shift > 35) throw new java.io.IOException("Invalid string length.");
        } while ((current & 0x80) != 0);
        if (length < 0 || length > 2048) throw new java.io.IOException("String too long.");
        byte[] raw = new byte[length];
        in.readFully(raw);
        return new String(raw, StandardCharsets.UTF_8);
    }

    private static void writeString(DataOutputStream out, String value) throws java.io.IOException {
        byte[] raw = value.getBytes(StandardCharsets.UTF_8);
        int length = raw.length;
        while ((length & 0xFFFFFF80) != 0) {
            out.writeByte((length & 0x7F) | 0x80);
            length >>>= 7;
        }
        out.writeByte(length);
        out.write(raw);
    }

    private record Identity(UUID id, String username) { }
}
