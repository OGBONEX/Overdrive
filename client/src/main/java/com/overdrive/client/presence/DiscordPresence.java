package com.overdrive.client.presence;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;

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
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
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
                connection.send(0, "{\\"v\\":1,\\"client_id\\":\\"" + APPLICATION_ID + "\\"}");
                connection.awaitReady();
                IpcConnection active = connection;
                Thread reader = new Thread(active::readLoop, "OverDrive-Discord-RPC-Reader");
                reader.setDaemon(true);
                reader.start();

                while (!Thread.currentThread().isInterrupted() && active.isAlive()) {
                    String activity = "{\\"cmd\\":\\"SET_ACTIVITY\\",\\"args\\":{\\"pid\\":"
                            + ProcessHandle.current().pid()
                            + ",\\"activity\\":{\\"details\\":\\"Playing OVERDRIVE\\",\\"state\\":\\""
                            + escape(STATE.get()) + "\\",\\"type\\":0}},\\"nonce\\":\\""
                            + UUID.randomUUID() + "\\"}";
                    active.send(1, activity);
                    Thread.sleep(15_000L);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
            } catch (Exception ex) {
                // Discord may not be running; retry quietly without affecting Minecraft.
            } finally {
                if (connection != null) try { connection.close(); } catch (IOException ignored) { }
            }
            if (!Thread.currentThread().isInterrupted()) {
                try { Thread.sleep(10_000L); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); }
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
                RandomAccessFile pipe = null;
                try {
                    pipe = new RandomAccessFile("\\\\?\\\\pipe\\\\discord-ipc-" + i, "rw");
                    RandomAccessFile connectedPipe = pipe;
                    InputStream input = new InputStream() {
                        @Override public int read() throws IOException { return connectedPipe.read(); }
                        @Override public int read(byte[] data, int offset, int length) throws IOException {
                            return connectedPipe.read(data, offset, length);
                        }
                    };
                    OutputStream output = new OutputStream() {
                        @Override public void write(int value) throws IOException { connectedPipe.write(value); }
                        @Override public void write(byte[] data, int offset, int length) throws IOException {
                            connectedPipe.write(data, offset, length);
                        }
                    };
                    return new IpcConnection(input, output, connectedPipe);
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
                Path path = Path.of(directory, "discord-ipc-" + i);
                SocketChannel channel = null;
                try {
                    channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                    channel.connect(UnixDomainSocketAddress.of(path));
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
                    if (frame.payload.contains("\\"evt\\":\\"READY\\"")) return;
                    if (frame.payload.contains("\\"evt\\":\\"ERROR\\""))
                        throw new IOException("Discord rejected the RPC handshake.");
                } else if (frame.opcode == 2) {
                    throw new IOException("Discord closed the RPC connection.");
                }
            }
            throw new IOException("Discord IPC connection closed before READY.");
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
                    else if (frame.opcode == 2 || frame.payload.contains("\\"evt\\":\\"ERROR\\"")) break;
                }
            } catch (IOException ignored) {
                // A closed Discord client is handled by the reconnect loop.
            } finally {
                try { close(); } catch (IOException ignored) { }
            }
        }

        @Override public void close() throws IOException {
            if (alive.getAndSet(false)) owner.close();
        }
    }

    private record Frame(int opcode, String payload) { }

