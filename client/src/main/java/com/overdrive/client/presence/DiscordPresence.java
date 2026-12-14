package com.overdrive.client.presence;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

import java.io.Closeable;
import java.io.IOException;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicReference;

/** Optional Discord Rich Presence using Discord's local IPC protocol. */
public final class DiscordPresence implements ClientModInitializer {
    private static final AtomicReference<String> STATE = new AtomicReference<>("In menus");
    private static final String APPLICATION_ID = configuredApplicationId();
    private static volatile boolean warnedMissingId;

    @Override
    public void onInitializeClient() {
        if (APPLICATION_ID == null) {
            if (!warnedMissingId) {
                System.err.println("[OverDrive] Discord RPC is disabled. Set OVERDRIVE_DISCORD_APP_ID to your Discord Application ID.");
                warnedMissingId = true;
            }
            return;
        }
        ClientTickEvents.END_CLIENT_TICK.register(client ->
                STATE.set(client.player == null ? "In menus" : "In game"));
        Thread worker = new Thread(this::runIpcLoop, "OverDrive-Discord-RPC");
        worker.setDaemon(true);
        worker.start();
    }

    private static String configuredApplicationId() {
        String id = System.getProperty("overdrive.discord.appId");
        if (id == null || id.isBlank()) id = System.getenv("OVERDRIVE_DISCORD_APP_ID");
        return id != null && id.matches("[0-9]{17,20}") ? id : null;
    }

    private void runIpcLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            IpcConnection connection = null;
            try {
                connection = connect();
                String handshake = "{\"v\":1,\"client_id\":\"" + APPLICATION_ID + "\"}";
                connection.send(0, handshake);
                while (!Thread.currentThread().isInterrupted()) {
                    String activity = "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":"
                            + ProcessHandle.current().pid()
                            + ",\"activity\":{\"details\":\"Playing OVERDRIVE\",\"state\":\""
                            + escape(STATE.get()) + "\",\"type\":0}},\"nonce\":\""
                            + UUID.randomUUID() + "\"}";
                    connection.send(1, activity);
                    Thread.sleep(15_000L);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                // Discord may not be running; retry quietly without affecting Minecraft.
                try { Thread.sleep(10_000L); }
                catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); }
            } finally {
                if (connection != null) try { connection.close(); } catch (IOException ignored) { }
            }
        }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\n", " ").replace("\r", " ");
    }

    private static IpcConnection connect() throws IOException {
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            IOException last = null;
            for (int i = 0; i < 10; i++) {
                try {
                    RandomAccessFile pipe = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
                    return new IpcConnection(new OutputStream() {
                        @Override public void write(int value) throws IOException { pipe.write(value); }
                        @Override public void write(byte[] data, int offset, int length) throws IOException { pipe.write(data, offset, length); }
                        @Override public void close() throws IOException { pipe.close(); }
                    }, pipe);
                } catch (IOException ex) { last = ex; }
            }
            throw last == null ? new IOException("Discord IPC pipe unavailable") : last;
        }

        String runtime = System.getenv("XDG_RUNTIME_DIR");
        Path[] candidates = runtime == null || runtime.isBlank()
                ? new Path[]{Path.of("/tmp/discord-ipc-0"), Path.of("/tmp/discord-ipc-1")}
                : new Path[]{Path.of(runtime, "discord-ipc-0"), Path.of(runtime, "discord-ipc-1"),
                    Path.of("/tmp/discord-ipc-0"), Path.of("/tmp/discord-ipc-1")};
        IOException last = null;
        for (Path path : candidates) {
            SocketChannel channel = null;
            try {
                channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                channel.connect(UnixDomainSocketAddress.of(path));
                return new IpcConnection(Channels.newOutputStream(channel), channel);
            } catch (IOException ex) {
                last = ex;
                if (channel != null) try { channel.close(); } catch (IOException ignored) { }
            }
        }
        throw last == null ? new IOException("Discord IPC socket unavailable") : last;
    }

    private static final class IpcConnection implements Closeable {
        private final OutputStream output;
        private final Closeable owner;
        private IpcConnection(OutputStream output, Closeable owner) {
            this.output = output;
            this.owner = owner;
        }
        private synchronized void send(int opcode, String payload) throws IOException {
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            ByteBuffer header = ByteBuffer.allocate(8).order(ByteOrder.LITTLE_ENDIAN);
            header.putInt(opcode).putInt(bytes.length);
            output.write(header.array());
            output.write(bytes);
            output.flush();
        }
        @Override public void close() throws IOException { owner.close(); }
    }
}
