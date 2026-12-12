package com.overdrive.paper;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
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
import java.util.UUID;

public final class OverdrivePaperPlugin extends JavaPlugin implements PluginMessageListener {
    private static final String CHANNEL = "overdrive:identity";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(8)).build();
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
        getServer().getMessenger().registerIncomingPluginChannel(this, CHANNEL, this);
        getServer().getMessenger().registerOutgoingPluginChannel(this, CHANNEL);
        getLogger().info("OverDrive identity bridge enabled. Backend: " + backendUrl);
    }

    @Override
    public void onDisable() {
        getServer().getMessenger().unregisterIncomingPluginChannel(this);
        getServer().getMessenger().unregisterOutgoingPluginChannel(this);
    }

    @Override
    public void onPluginMessageReceived(String channel, Player sender, byte[] message) {
        if (!CHANNEL.equals(channel) || message.length > 2048) return;
        String type;
        String ticket;
        try (DataInputStream in = new DataInputStream(new ByteArrayInputStream(message))) {
            type = in.readUTF();
            if (!"auth".equals(type)) return;
            ticket = in.readUTF();
            if (in.available() != 0 || ticket.length() < 40 || ticket.length() > 200) return;
        } catch (Exception ex) {
            return;
        }
        final String receivedTicket = ticket;
        final UUID minecraftId = sender.getUniqueId();
        final String accountName = sender.getName();
        java.util.concurrent.CompletableFuture.runAsync(() -> validateTicket(receivedTicket))
                .thenAccept(identity -> {
                    if (identity == null) return;
                    Bukkit.getScheduler().runTask(this, () -> {
                        Player current = Bukkit.getPlayer(minecraftId);
                        if (current == null || !current.isOnline()) return;
                        byte[] payload = encodeIdentity(minecraftId, identity.id, identity.username);
                        for (Player viewer : Bukkit.getOnlinePlayers()) viewer.sendPluginMessage(this, CHANNEL, payload);
                        getLogger().fine("Verified OverDrive account " + identity.username + " for " + accountName);
                    });
                });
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
                out.writeUTF("identity");
                out.writeUTF(minecraftId.toString());
                out.writeUTF(overdriveId.toString());
                out.writeUTF(username);
            }
            return bytes.toByteArray();
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }

    private record Identity(UUID id, String username) { }
}
