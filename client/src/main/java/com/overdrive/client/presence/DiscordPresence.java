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
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.lang.reflect.Modifier;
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

/**
 * Optional Discord Rich Presence. Server information is shared only when enabled
 * in the local configuration. No world name, chat, coordinates, or account data is sent.
 */
public final class DiscordPresence implements ClientModInitializer {
    private static final String DEFAULT_APPLICATION_ID = "1577832070099509268";
    private static final AtomicReference<PresenceSnapshot> SNAPSHOT =
            new AtomicReference<>(new PresenceSnapshot("OVERDRIVE", "In menus", "overdrive_logo", "OVERDRIVE"));
    private static final String APPLICATION_ID = configuredApplicationId();
    private static final PresenceConfig CONFIG = loadConfig();

    @Override
    public void onInitializeClient() {
        if (!CONFIG.enabled || APPLICATION_ID == null) {
            if (APPLICATION_ID == null) {
                System.err.println("[OverDrive] Discord RPC is disabled: invalid Application ID.");
            }
            return;
        }

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            Object server = invokeNoArgs(client, "getCurrentServerEntry");
            if (server == null) server = invokeNoArgs(client, "getCurrentServer");

            if (server != null) {
                String name = firstText(server, "name", "getName", "serverName");
                String address = firstText(server, "address", "ip", "getAddress", "getIp");
                if (name == null || name.isBlank()) name = address == null ? "Multiplayer" : address;
                String version = minecraftVersion();
                String state = CONFIG.shareServerAddress && address != null
                        ? "Minecraft " + version + " • " + address
                        : "Minecraft " + version;
                SNAPSHOT.set(new PresenceSnapshot(
                        limited("Playing " + name, 128),
                        limited(state, 128),
                        CONFIG.serverIconAsset,
                        limited(name, 128)));
            } else if (isSingleplayer(client)) {
                SNAPSHOT.set(new PresenceSnapshot(
                        "Playing Singleplayer",
                        "Minecraft " + minecraftVersion(),
                        CONFIG.singleplayerIconAsset,
                        "Singleplayer"));
            } else {
                SNAPSHOT.set(new PresenceSnapshot(
                        CONFIG.menuState,
                        "Minecraft " + minecraftVersion(),
                        CONFIG.menuIconAsset,
                        "OVERDRIVE"));
            }
        });

        Thread worker = new Thread(this::runIpcLoop, "OverDrive-Discord-RPC");
        worker.setDaemon(true);
        worker.start();
    }

    private static String configuredApplicationId() {
        String id = System.getProperty("overdrive.discord.appId");
        if (id == null || id.isBlank()) id = System.getenv("OVERDRIVE_DISCORD_APP_ID");
        if (id == null || id.isBlank()) id = DEFAULT_APPLICATION_ID;
        return id.matches("[0-9]{17,20}") ? id : null;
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
                properties.setProperty("shareServerAddress", "true");
                properties.setProperty("menuState", "In menus");
                properties.setProperty("serverIconAsset", "server_icon");
                properties.setProperty("singleplayerIconAsset", "singleplayer");
                properties.setProperty("menuIconAsset", "overdrive_logo");
                try (OutputStream output = Files.newOutputStream(file)) {
                    properties.store(output, "OVERDRIVE Discord Rich Presence settings");
                }
            }
        } catch (IOException ex) {
            System.err.println("[OverDrive] Could not load Discord RPC settings: " + ex.getMessage());
        }

        return new PresenceConfig(
                Boolean.parseBoolean(properties.getProperty("enabled", "true")),
                Boolean.parseBoolean(properties.getProperty("shareServerAddress", "true")),
                safeText(properties.getProperty("menuState", "In menus"), "In menus"),
                safeAsset(properties.getProperty("serverIconAsset", "server_icon"), "server_icon"),
                safeAsset(properties.getProperty("singleplayerIconAsset", "singleplayer"), "singleplayer"),
                safeAsset(properties.getProperty("menuIconAsset", "overdrive_logo"), "overdrive_logo"));
    }

    private static String safeText(String value, String fallback) {
        if (value == null || value.isBlank()) return fallback;
        String cleaned = value.replace("\\", " ").replace("\"", "'")
                .replace("\r", " ").replace("\n", " ").trim();
        return limited(cleaned, 120);
    }

    private static String safeAsset(String value, String fallback) {
        if (value == null || !value.matches("[a-zA-Z0-9_-]{1,64}")) return fallback;
        return value;
    }

    private static String limited(String value, int max) {
        if (value == null) return "";
        return value.length() <= max ? value : value.substring(0, max);
    }

    private static boolean isSingleplayer(Object client) {
        Object result = invokeNoArgs(client, "isInSingleplayer");
        return Boolean.TRUE.equals(result);
    }

    private static String minecraftVersion() {
        try {
            Class<?> shared = Class.forName("net.minecraft.SharedConstants");
            Object gameVersion = shared.getMethod("getGameVersion").invoke(null);
            Object name = invokeNoArgs(gameVersion, "getName");
            if (name != null) return name.toString();
        } catch (ReflectiveOperationException ignored) { }
        String version = System.getProperty("minecraft.version");
        return version == null || version.isBlank() ? "Java Edition" : version;
    }

    private static Object invokeNoArgs(Object target, String methodName) {
        if (target == null) return null;
        try {
            Method method = target.getClass().getMethod(methodName);
            return method.invoke(target);
        } catch (ReflectiveOperationException ignored) {
            return null;
        }
    }

    private static String firstText(Object target, String... candidates) {
        if (target == null) return null;
        for (String candidate : candidates) {
            Object value = invokeNoArgs(target, candidate);
            if (value instanceof CharSequence text && !text.toString().isBlank()) return text.toString();
            value = readField(target, candidate);
            if (value instanceof CharSequence text && !text.toString().isBlank()) return text.toString();
        }
        return null;
    }

    private static Object readField(Object target, String name) {
        if (target == null) return null;
        Class<?> type = target.getClass();
        while (type != null) {
            try {
                Field field = type.getDeclaredField(name);
                if (Modifier.isStatic(field.getModifiers())) return null;
                if (!field.trySetAccessible()) return null;
                return field.get(target);
            } catch (ReflectiveOperationException | RuntimeException ignored) {
                type = type.getSuperclass();
            }
        }
        return null;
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
                    PresenceSnapshot snapshot = SNAPSHOT.get();
                    String activity = "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":"
                            + ProcessHandle.current().pid()
                            + ",\"activity\":{\"details\":\"" + jsonEscape(snapshot.details)
                            + "\",\"state\":\"" + jsonEscape(snapshot.state)
                            + "\",\"assets\":{\"large_image\":\"" + jsonEscape(snapshot.largeImage)
                            + "\",\"large_text\":\"" + jsonEscape(snapshot.largeText)
                            + "\"},\"type\":0}},\"nonce\":\"" + UUID.randomUUID() + "\"}";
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

    private record PresenceConfig(boolean enabled, boolean shareServerAddress, String menuState,
                                  String serverIconAsset, String singleplayerIconAsset, String menuIconAsset) { }
    private record PresenceSnapshot(String details, String state, String largeImage, String largeText) { }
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
