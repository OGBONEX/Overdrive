package com.overdrive.launcher;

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
import java.util.UUID;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;

/** Lightweight Discord IPC client for launcher navigation Rich Presence. */
final class LauncherDiscordPresence implements AutoCloseable {
    private static final String APP_ID = "1577832070099509268";
    private final AtomicReference<Activity> activity =
            new AtomicReference<>(new Activity("Browsing Discover", "OVERDRIVE", "overdrive_logo"));
    private final AtomicBoolean running = new AtomicBoolean();

    void start() {
        if (running.compareAndSet(false, true)) {
            Thread worker = new Thread(this::loop, "OverDrive-Launcher-Discord-RPC");
            worker.setDaemon(true);
            worker.start();
        }
    }

    void setPage(String page) {
        String details = switch (page) {
            case "Discover" -> "Browsing Discover";
            case "Mods" -> "Browsing Mods";
            case "Modpacks" -> "Browsing Modpacks";
            case "Resource Packs" -> "Browsing Resource Packs";
            case "Shaders" -> "Browsing Shaders";
            case "My Library" -> "Viewing My Library";
            case "Instances" -> "Managing Instances";
            case "Accounts" -> "Managing Accounts";
            case "Player" -> "Viewing Player Profile";
            case "Settings" -> "Configuring Launcher";
            default -> "Using OverDrive Launcher";
        };
        activity.set(new Activity(details, "OverDrive Launcher", "overdrive_logo"));
    }

    void setSearching(String section, String query) {
        if (query == null || query.isBlank()) {
            setPage(section);
            return;
        }
        String safe = query.replaceAll("[\\r\\n\\t]", " ").trim();
        if (safe.length() > 70) safe = safe.substring(0, 70);
        activity.set(new Activity("Searching " + section, safe, "overdrive_logo"));
    }

    private void loop() {
        while (running.get()) {
            Ipc ipc = null;
            try {
                ipc = connect();
                ipc.send(0, "{\"v\":1,\"client_id\":\"" + APP_ID + "\"}");
                ipc.awaitReady();
                Ipc active = ipc;
                Thread reader = new Thread(active::readLoop, "OverDrive-Launcher-Discord-Reader");
                reader.setDaemon(true);
                reader.start();
                while (running.get() && active.alive()) {
                    Activity current = activity.get();
                    String payload = "{\"cmd\":\"SET_ACTIVITY\",\"args\":{\"pid\":"
                            + ProcessHandle.current().pid()
                            + ",\"activity\":{\"details\":\"" + escape(current.details)
                            + "\",\"state\":\"" + escape(current.state)
                            + "\",\"assets\":{\"large_image\":\"" + current.asset
                            + "\",\"large_text\":\"OVERDRIVE\"},\"type\":0}},\"nonce\":\""
                            + UUID.randomUUID() + "\"}";
                    active.send(1, payload);
                    Thread.sleep(15_000);
                }
            } catch (InterruptedException ex) {
                Thread.currentThread().interrupt();
                running.set(false);
            } catch (Exception ignored) {
                // Discord is optional; retry without affecting launcher operation.
            } finally {
                if (ipc != null) try { ipc.close(); } catch (IOException ignored) { }
            }
            if (running.get()) {
                try { Thread.sleep(10_000); }
                catch (InterruptedException ex) { Thread.currentThread().interrupt(); running.set(false); }
            }
        }
    }

    private static String escape(String value) {
        return value.replace("\\", "\\\\").replace("\"", "\\\"")
                .replace("\r", " ").replace("\n", " ").replace("\t", " ");
    }

    private static Ipc connect() throws IOException {
        if (System.getProperty("os.name", "").toLowerCase().contains("win")) {
            IOException last = null;
            for (int i = 0; i < 10; i++) {
                RandomAccessFile pipe = null;
                try {
                    pipe = new RandomAccessFile("\\\\.\\pipe\\discord-ipc-" + i, "rw");
                    RandomAccessFile handle = pipe;
                    InputStream in = new InputStream() {
                        @Override public int read() throws IOException { return handle.read(); }
                        @Override public int read(byte[] b, int o, int l) throws IOException { return handle.read(b, o, l); }
                    };
                    OutputStream out = new OutputStream() {
                        @Override public void write(int b) throws IOException { handle.write(b); }
                        @Override public void write(byte[] b, int o, int l) throws IOException { handle.write(b, o, l); }
                    };
                    return new Ipc(in, out, handle);
                } catch (IOException ex) {
                    last = ex;
                    if (pipe != null) try { pipe.close(); } catch (IOException ignored) { }
                }
            }
            throw last == null ? new IOException("Discord IPC unavailable") : last;
        }
        String[] dirs = {System.getenv("XDG_RUNTIME_DIR"), System.getenv("TMPDIR"),
                System.getenv("TMP"), System.getenv("TEMP"), "/tmp"};
        IOException last = null;
        for (String dir : dirs) {
            if (dir == null || dir.isBlank()) continue;
            for (int i = 0; i < 10; i++) {
                SocketChannel channel = null;
                try {
                    channel = SocketChannel.open(StandardProtocolFamily.UNIX);
                    channel.connect(UnixDomainSocketAddress.of(java.nio.file.Path.of(dir, "discord-ipc-" + i)));
                    return new Ipc(Channels.newInputStream(channel), Channels.newOutputStream(channel), channel);
                } catch (IOException ex) {
                    last = ex;
                    if (channel != null) try { channel.close(); } catch (IOException ignored) { }
                }
            }
        }
        throw last == null ? new IOException("Discord IPC unavailable") : last;
    }

    @Override public void close() { running.set(false); }

    private record Activity(String details, String state, String asset) { }
    private record Frame(int opcode, String payload) { }

    private static final class Ipc implements Closeable {
        private final DataInputStream in;
        private final OutputStream out;
        private final Closeable owner;
        private final AtomicBoolean open = new AtomicBoolean(true);

        Ipc(InputStream in, OutputStream out, Closeable owner) {
            this.in = new DataInputStream(in);
            this.out = out;
            this.owner = owner;
        }

        boolean alive() { return open.get(); }

        synchronized void send(int opcode, String payload) throws IOException {
            byte[] bytes = payload.getBytes(StandardCharsets.UTF_8);
            ByteBuffer frame = ByteBuffer.allocate(bytes.length + 8).order(ByteOrder.LITTLE_ENDIAN);
            frame.putInt(opcode).putInt(bytes.length).put(bytes);
            out.write(frame.array());
            out.flush();
        }

        void awaitReady() throws IOException {
            while (open.get()) {
                Frame frame = read();
                if (frame.opcode == 3) send(4, frame.payload);
                else if (frame.opcode == 1 && frame.payload.contains("\"evt\":\"READY\"")) return;
                else if (frame.opcode == 2 || frame.payload.contains("\"evt\":\"ERROR\""))
                    throw new IOException("Discord RPC handshake failed");
            }
            throw new IOException("Discord IPC closed");
        }

        Frame read() throws IOException {
            byte[] header = new byte[8];
            in.readFully(header);
            ByteBuffer data = ByteBuffer.wrap(header).order(ByteOrder.LITTLE_ENDIAN);
            int opcode = data.getInt(), length = data.getInt();
            if (length < 0 || length > 1_048_576) throw new IOException("Invalid Discord IPC frame");
            byte[] payload = new byte[length];
            in.readFully(payload);
            return new Frame(opcode, new String(payload, StandardCharsets.UTF_8));
        }

        void readLoop() {
            try {
                while (open.get()) {
                    Frame frame = read();
                    if (frame.opcode == 3) send(4, frame.payload);
                    else if (frame.opcode == 2 || frame.payload.contains("\"evt\":\"ERROR\"")) break;
                }
            } catch (IOException ignored) {
            } finally {
                try { close(); } catch (IOException ignored) { }
            }
        }

        @Override public void close() throws IOException {
            if (open.getAndSet(false)) owner.close();
        }
    }
}
