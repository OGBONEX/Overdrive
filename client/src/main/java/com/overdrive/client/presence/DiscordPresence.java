package com.overdrive.client.presence;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.loader.api.FabricLoader;

import java.io.Closeable;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.RandomAccessFile;
import java.net.StandardProtocolFamily;
import java.net.UnixDomainSocketAddress;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.channels.Channels;
import java.nio.channels.SocketChannel;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** Optional Discord Rich Presence. Only a generic menu/game state is published. */
public final class DiscordPresence implements ClientModInitializer {
    private static final AtomicReference<String> STATE = new AtomicReference<>("In menus");
    private static final String APPLICATION_ID = configuredApplicationId();
    private static final PresenceConfig CONFIG = loadConfig();

    @Override
    public void onInitializeClient() {
        if (!CONFIG.enabled || APPLICATION_ID == null) {
            if (APPLICATION_ID == null) {
                System.err.println("[OverDrive] Discord RPC is disabled. Set OVERDRIVE_DISCORD_APP_ID.");
            }
            return;
        }

        ClientTickEvents.END_CLIENT_TICK.register(client ->
                STATE.set(client.player == null ? CONFIG.menuState : CONFIG.gameState));

        Thread worker = new Thread(this::runIpcLoop, "OverDrive-Discord-RPC");
        worker.setDaemon(true);
        worker.start();
    }

    private static String configuredApplicationId() {
        String id = System.getProperty("overdrive.discord.appId");
        if (id == null || id.isBlank()) id = System.getenv("OVERDRIVE_DISCORD_APP_ID");
        return id != null && id.matches("[0-9]{17,20}") ? id : null;
    }

    private static PresenceConfig loadConfig() {
        Path file = FabricLoader.getInstance().getConfigDir().resolve("overdrive-discord.properties");
        Properties properties = new Properties();
        try {
            if (Files.isRegularFile(file)) {
                try (InputStream input = Files.newInputStream(file)) {
                    properties.load(input);
                }
            } else {
                Files.createDirectories(file.getParent());
                properties.setProperty("enabled", "true");
                properties.setProperty("details", "Playing OVERDRIVE");
                properties.setProperty("menuState", "In menus");
                properties.setProperty("gameState", "In game");
                try (OutputStream output = Files.newOutputStream(file)) {
                    properties.store(output, "OVERDRIVE Discord Rich Presence settings");
                }
            }
        } catch (IOException ex) {
            System.err.println("[OverDrive] Could not load Discord RPC settings: " + ex.getMessage());
        }

        return new PresenceConfig(
                Boolean.parseBoolean(properties.getProperty("enabled", "true")),
                safeText(properties.getProperty("details", "Playing OVERDRIVE"), "Playing OVERDRIVE"),
                safeText(properties.getProperty("menuState", "In menus"), "In menus"),
                safeText(properties.getProperty("gameState", "In game"), "In game"));
    }

    private static String safeText(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String cleaned = value.replace("\\", " ").replace("\"", "'")
                .replace("\r", " ").replace("\n", " ").trim();
        return cleaned.length() > 120 ? cleaned.substring(0, 120) : cleaned;
    }

    private void runIpcLoop() {
        while (!Thread.currentThread().isInterrupted()) {
            IpcConnection connection = null;
            try {
                connection = connect();
                connection.send(0, "{\"v\":1,\"client_id\":\"" + APPLICATION_ID + "\"}");
                connection.awaitReady();

                IpcConnection active = connection;
                Thread reader = new Thread(active::readLoop, "OverDrive-Discord-RPC-Reader");
                reader.setDaemon(true);
                reader.start();

                while (!Thread.currentThread().isInterrupted() && active.isAlive()) {
                    String activity = "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":"
                            + ProcessHandle.current().pid()
                            + ",\"activity\":{\"details\":\"" + jsonEscape(CONFIG.details)
                            + "\",\"state\":\"" + jsonEscape(STATE.get())
                            + "\",\"type\":0}},\"nonce\":\"" + UUID.randomUUID() + "\"}";
                    active.send(1, activity);
                    Thread.sleep(15_000L);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                // Discord may be closed or unavailable. Retry without affecting Minecraft.
            } finally {
                if (connection != null) {
                    try { connection.close(); } catch (IOException ignored) { }
                }
            }

            if (!Thread.currentThread().isInterrupted()) {
                try { Thread.sleep(10_000L); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
            }
        }
    }

    private static String jsonEscape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\b", " ").replace("\f", " ")
                .replace("\n", " ").replace("\r", " ").replace("\t", " ");
    }

    private static IpcConnection connect() throws IOException {
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            IOException last = null;
            for (int i = 0; i < 10; i++) {
                RandomAccessFile pipe = null;
                try {
                    pipe = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
                    RandomAccessFile handle = pipe;
                    InputStream input = new InputStream() {
                        @Override public int read() throws IOException { return handle.read(); }
                        @Override public int read(byte[] bytes, int offset, int length) throws IOException {
                            return handle.read(bytes, offset, length);
                        }
                    };
                    OutputStream output = new OutputStream() {
                        @Override public void write(int value) throws IOException { handle.write(value); }
                        @Override public void write(byte[] bytes, int offset, int length) throws IOException {
                            handle.write(bytes, offset, length);
                        }
                    };
                    return new IpcConnection(input, output, handle);
                } catch (IOException ex) {
                    last = ex;
                    if (pipe != null) try { pipe.close(); } catch (IOException ignored) { }
                }
            }
            throw last == null ? new IOException("Discord IPC pipe unavailable") : last;
        }

        String[] directories = {
                System.getenv("XDG_RUNTIME_DIR"), System.getenv("TMPDIR"),
                System.getenv("TMP"), System.getenv("TEMP"), "/tmp"
        };
        IOException last = null;
        for (String directory : directories) {
            if (directory == null || directory.isBlank()) continue;
            for (int i = 0; i < 10; i++) {
                SocketChannel channel = null;
                try {
                    Path socket = Path.of(directory, "discord-ipc-" + i);
                    channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                    channel.connect(UnixDomainSocketAddress.of(socket));
                    return new IpcConnection(Channels.newInputStream(channel),
                            Channels.newOutputStream(channel), channel);
                } catch (IOException ex) {
                    last = ex;
                    if (channel != null) try { channel.close(); } catch (IOException ignored) { }
                }
            }
        }
        throw last == null ? new IOException("Discord IPC socket unavailable") : last;
    }

    private record PresenceConfig(boolean enabled, String details, String menuState, String gameState) { }
    private record Frame(int opcode, String payload) { }

    private static final class IpcConnection implements Closeable {
        private final DataInputStream input;
        private final OutputStream output;
        private final Closeable owner;
        private final AtomicBoolean alive = new AtomicBoolean(true);

        private IpcConnection(InputStream input, OutputStream output, Closeable owner) {
            this.input = new DataInputStream(input);
            this.output = output;
            this.owner = owner;
        }

        private boolean isAlive() { return alive.get(); }

        private synchronized void send(int opcode, String payload) throws IOException {
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            if (bytes.length > 1_048_576) throw new IOException("Discord IPC payload is too large.");
            ByteBuffer frame = ByteBuffer.allocate(8 + bytes.length).order(ByteOrder.LITTLE_ENDIAN);
            frame.putInt(opcode).putInt(bytes.length).put(bytes);
            output.write(frame.array());
            output.flush();
        }

        private void awaitReady() throws IOException {
            while (alive.get()) {
                Frame frame = readFrame();
                if (frame.opcode == 3) {
                    send(4, frame.payload);
                } else if (frame.opcode == 1) {
                    if (frame.payload.contains("\"evt\":\"READY\"")) return;
                    if (frame.payload.contains("\"evt\":\"ERROR\""))
                        throw new IOException("Discord rejected the RPC handshake.");
                } else if (frame.opcode == 2) {
                    throw new IOException("Discord closed the RPC connection.");
                }
            }
            throw new IOException("Discord IPC closed before READY.");
        }

        private Frame readFrame() throws IOException {
            byte[] header = new byte[8];
            input.readFully(header);
            ByteBuffer decoded = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            int opcode = decoded.getInt();
            int length = decoded.getInt();
            if (length < 0 || length > 1_048_576)
                throw new IOException("Discord IPC frame exceeded the size limit.");
            byte[] payload = new byte[length];
            input.readFully(payload);
            return new Frame(opcode, new String(payload, StandardCharsets.UTF_8));
        }

        private void readLoop() {
            try {
                while (alive.get()) {
                    Frame frame = readFrame();
                    if (frame.opcode == 3) send(4, frame.payload);
                    else if (frame.opcode == 2 || frame.payload.contains("\"evt\":\"ERROR\"")) break;
                }
            } catch (IOException ignored) {
                // The reconnect loop handles closed or restarted Discord clients.
            } finally {
                try { close(); } catch (IOException ignored) { }
            }
        }

        @Override public void close() throws IOException {
            if (alive.getAndSet(false)) owner.close();
        }
    }
}
