package io.github.denfry.pangea.conformance;

import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.net.InetSocketAddress;
import java.net.Socket;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;

/**
 * A headless vanilla client for Minecraft 26.3 (protocol 777) in offline mode. It does what a real
 * client must do to stay connected (keep-alives, teleport confirmations, chunk batch acks) and
 * reports chat, teleports, dimension changes and command suggestions as {@link Event}s.
 *
 * <p>Packet ids come from the vanilla server's generated {@code packets.json} report; the field
 * layouts were checked against the 26.3 server classes.
 */
final class Bot implements AutoCloseable {

    static final int PROTOCOL = 777;
    private static final int MAX_PACKET = 8 * 1024 * 1024;
    private static final Duration COMMAND_GAP = Duration.ofMillis(200);

    sealed interface Event permits Chat, Moved, Joined, Respawned, Suggestions, Disconnected {
    }

    record Chat(String text) implements Event {
    }

    record Moved(double x, double y, double z) implements Event {
    }

    /** A game server accepted the player; behind a proxy, also after every server switch. */
    record Joined(String dimension) implements Event {
    }

    record Respawned(String dimension) implements Event {
    }

    record Suggestions(int id, List<String> texts) implements Event {
    }

    record Disconnected(String reason) implements Event {
    }

    private enum Phase { LOGIN, CONFIGURATION, PLAY }

    private final String name;
    private final Socket socket;
    private final DataInputStream in;
    private final OutputStream out;
    private final BlockingQueue<Event> events = new LinkedBlockingQueue<>();
    /** Received but not yet consumed; only touched by the thread running the checks. */
    private final List<Event> seen = new ArrayList<>();
    private final CountDownLatch spawned = new CountDownLatch(1);
    private final AtomicInteger suggestionIds = new AtomicInteger();
    private final Thread reader;

    private volatile Phase phase = Phase.LOGIN;
    private volatile int compressionThreshold = -1;
    private volatile double x;
    private volatile double y;
    private volatile double z;
    private volatile float yaw;
    private volatile float pitch;
    private volatile String dimension = "";
    private volatile String disconnectReason;
    private long lastCommandNanos = System.nanoTime() - COMMAND_GAP.toNanos();

    private Bot(String name, Socket socket) throws IOException {
        this.name = name;
        this.socket = socket;
        this.in = new DataInputStream(new BufferedInputStream(socket.getInputStream()));
        this.out = new BufferedOutputStream(socket.getOutputStream());
        this.reader = Thread.ofPlatform().daemon().name("bot-" + name).unstarted(this::readLoop);
    }

    /** Connects, logs in and returns once the server has placed the player in the world. */
    static Bot join(String host, int port, String name, Duration timeout) throws IOException, InterruptedException {
        Socket socket = new Socket();
        socket.connect(new InetSocketAddress(host, port), (int) timeout.toMillis());
        Bot bot = new Bot(name, socket);
        bot.send(0x00, new Wire.Out().varInt(PROTOCOL).string(host).u16(port).varInt(2));
        bot.send(0x00, new Wire.Out().string(name).uuid(offlineUuid(name)));
        bot.reader.start();
        if (!bot.spawned.await(timeout.toMillis(), TimeUnit.MILLISECONDS)) {
            String reason = bot.disconnectReason;
            bot.close();
            throw new IOException(reason != null ? "disconnected: " + reason : "no spawn within " + timeout);
        }
        return bot;
    }

    static UUID offlineUuid(String name) {
        return UUID.nameUUIDFromBytes(("OfflinePlayer:" + name).getBytes(StandardCharsets.UTF_8));
    }

    String name() {
        return name;
    }

    double x() {
        return x;
    }

    double y() {
        return y;
    }

    double z() {
        return z;
    }

    String dimension() {
        return dimension;
    }

    /**
     * Sends a command as typed in chat, without the leading slash. Commands are at least
     * {@link #COMMAND_GAP} apart, as a person types them: Velocity forwards commands that arrive
     * faster than its rate limit (50 ms by default) to the backend instead of running them.
     */
    void command(String command) throws IOException, InterruptedException {
        long wait = lastCommandNanos + COMMAND_GAP.toNanos() - System.nanoTime();
        if (wait > 0) {
            Thread.sleep(Duration.ofNanos(wait));
        }
        send(0x07, new Wire.Out().string(command));
        lastCommandNanos = System.nanoTime();
    }

    /** Asks for tab completions of {@code text} (with the leading slash); returns the request id. */
    int suggest(String text) throws IOException {
        int id = suggestionIds.incrementAndGet();
        send(0x0F, new Wire.Out().varInt(id).string(text));
        return id;
    }

    /**
     * Waits for an event matching {@code wanted} and consumes it. Events that do not match stay
     * available to later waits, so the order in which the server sends a teleport and a chat
     * message does not matter. Fails fast when the server disconnects the bot.
     */
    <E extends Event> E await(Class<E> type, Predicate<E> wanted, Duration timeout, String what)
            throws InterruptedException, CheckFailed {
        long deadline = System.nanoTime() + timeout.toNanos();
        int scanned = 0;
        while (true) {
            for (; scanned < seen.size(); scanned++) {
                Event event = seen.get(scanned);
                if (type.isInstance(event) && wanted.test(type.cast(event))) {
                    seen.remove(scanned);
                    return type.cast(event);
                }
                if (event instanceof Disconnected(String reason)) {
                    throw new CheckFailed("disconnected while waiting for " + what + ": " + reason);
                }
            }
            long left = deadline - System.nanoTime();
            Event event = left > 0 ? events.poll(left, TimeUnit.NANOSECONDS) : null;
            if (event == null) {
                throw new CheckFailed("no " + what + " within " + timeout.toSeconds() + "s; saw " + seen);
            }
            seen.add(event);
        }
    }

    Chat awaitChat(Predicate<String> wanted, Duration timeout, String what) throws InterruptedException, CheckFailed {
        return await(Chat.class, chat -> wanted.test(chat.text()), timeout, what);
    }

    /** Forgets events received so far, so the next wait only sees what follows. */
    void drain() {
        seen.clear();
        List<Event> rest = new ArrayList<>();
        events.drainTo(rest);
        rest.stream().filter(Disconnected.class::isInstance).forEach(seen::add);
    }

    @Override
    public void close() {
        try {
            socket.close();
        } catch (IOException ignored) {
            // Closing anyway.
        }
    }

    private void readLoop() {
        try {
            while (!socket.isClosed()) {
                Wire.In packet = new Wire.In(readFrame());
                handle(packet.readVarInt(), packet);
            }
        } catch (EOFException e) {
            disconnected(disconnectReason != null ? disconnectReason : "connection closed during " + phase);
        } catch (IOException | RuntimeException | DataFormatException e) {
            disconnected(disconnectReason != null ? disconnectReason : e + " during " + phase);
        }
    }

    private void disconnected(String reason) {
        disconnectReason = reason;
        events.add(new Disconnected(reason));
        close();
    }

    private void handle(int id, Wire.In p) throws IOException {
        switch (phase) {
            case LOGIN -> handleLogin(id, p);
            case CONFIGURATION -> handleConfiguration(id, p);
            case PLAY -> handlePlay(id, p);
        }
    }

    private void handleLogin(int id, Wire.In p) throws IOException {
        switch (id) {
            case 0x00 -> disconnectReason = "login refused: " + p.readString();
            case 0x01 -> throw new IOException("server is in online mode; the bot only supports offline mode");
            case 0x02 -> {
                send(0x03, new Wire.Out());
                phase = Phase.CONFIGURATION;
            }
            case 0x03 -> compressionThreshold = p.readVarInt();
            case 0x04 -> send(0x02, new Wire.Out().varInt(p.readVarInt()).bool(false));
            case 0x05 -> send(0x04, new Wire.Out().string(p.readString()).bool(false));
            default -> {
                // Nothing else is sent during login.
            }
        }
    }

    private void handleConfiguration(int id, Wire.In p) throws IOException {
        switch (id) {
            case 0x00 -> send(0x01, new Wire.Out().string(p.readString()).bool(false));
            case 0x02 -> disconnectReason = Nbt.plainText(Nbt.readAnyTag(p));
            case 0x03 -> {
                send(0x03, new Wire.Out());
                phase = Phase.PLAY;
            }
            case 0x04 -> send(0x04, new Wire.Out().i64(p.readLong()));
            case 0x05 -> send(0x05, new Wire.Out().i32(p.readInt()));
            case 0x0F -> {
                // Claim every pack the server offers, as a vanilla client of the same version does.
                int count = p.readVarInt();
                Wire.Out reply = new Wire.Out().varInt(count);
                for (int i = 0; i < count; i++) {
                    reply.string(p.readString()).string(p.readString()).string(p.readString());
                }
                send(0x07, reply);
            }
            case 0x14 -> send(0x09, new Wire.Out());
            default -> {
                // Registries, tags, features, brand: the bot does not need them.
            }
        }
    }

    private void handlePlay(int id, Wire.In p) throws IOException {
        switch (id) {
            case 0x20 -> disconnectReason = Nbt.plainText(Nbt.readAnyTag(p));
            case 0x2D -> send(0x1C, new Wire.Out().i64(p.readLong()));
            case 0x3E -> send(0x2D, new Wire.Out().i32(p.readInt()));
            case 0x0B -> send(0x0B, new Wire.Out().f32(25.0f));
            case 0x15 -> send(0x15, new Wire.Out().string(p.readString()).bool(false));
            case 0x78 -> {
                send(0x10, new Wire.Out());
                phase = Phase.CONFIGURATION;
            }
            case 0x32 -> {
                p.readInt();
                p.readBoolean();
                for (int i = p.readVarInt(); i > 0; i--) {
                    p.readString();
                }
                p.readVarInt();
                p.readVarInt();
                p.readVarInt();
                p.readBoolean();
                p.readBoolean();
                p.readBoolean();
                dimension = readSpawnDimension(p);
                events.add(new Joined(dimension));
            }
            case 0x54 -> {
                dimension = readSpawnDimension(p);
                events.add(new Respawned(dimension));
            }
            case 0x49 -> teleport(p);
            case 0x7C -> {
                String text = Nbt.plainText(Nbt.readAnyTag(p));
                if (!p.readBoolean()) {
                    events.add(new Chat(text));
                }
            }
            case 0x0F -> {
                int requestId = p.readVarInt();
                p.readVarInt();
                p.readVarInt();
                List<String> texts = new ArrayList<>();
                for (int i = p.readVarInt(); i > 0; i--) {
                    texts.add(p.readString());
                    if (p.readBoolean()) {
                        Nbt.readAnyTag(p);
                    }
                }
                events.add(new Suggestions(requestId, List.copyOf(texts)));
            }
            default -> {
                // World, entity and inventory updates are irrelevant to the checks.
            }
        }
    }

    /** {@code CommonPlayerSpawnInfo} starts with the dimension type id and the dimension key. */
    private static String readSpawnDimension(Wire.In p) {
        p.readVarInt();
        return p.readString();
    }

    private void teleport(Wire.In p) throws IOException {
        int teleportId = p.readVarInt();
        double px = p.readDouble();
        double py = p.readDouble();
        double pz = p.readDouble();
        p.readDouble();
        p.readDouble();
        p.readDouble();
        float pYaw = p.readFloat();
        float pPitch = p.readFloat();
        int relative = p.readInt();
        x = (relative & 0x01) != 0 ? x + px : px;
        y = (relative & 0x02) != 0 ? y + py : py;
        z = (relative & 0x04) != 0 ? z + pz : pz;
        yaw = (relative & 0x08) != 0 ? yaw + pYaw : pYaw;
        pitch = (relative & 0x10) != 0 ? pitch + pPitch : pPitch;
        send(0x00, new Wire.Out().varInt(teleportId).f64(x).f64(y).f64(z).f32(yaw).f32(pitch));
        // A vanilla client reports that the level is loaded after each placement.
        send(0x2C, new Wire.Out());
        events.add(new Moved(x, y, z));
        spawned.countDown();
    }

    private byte[] readFrame() throws IOException, DataFormatException {
        int length = readVarInt(in);
        if (length <= 0 || length > MAX_PACKET) {
            throw new IOException("bad frame length " + length);
        }
        byte[] frame = new byte[length];
        in.readFully(frame);
        if (compressionThreshold < 0) {
            return frame;
        }
        Wire.In body = new Wire.In(frame);
        int dataLength = body.readVarInt();
        byte[] rest = body.rest();
        if (dataLength == 0) {
            return rest;
        }
        if (dataLength > MAX_PACKET) {
            throw new IOException("bad uncompressed length " + dataLength);
        }
        Inflater inflater = new Inflater();
        try {
            inflater.setInput(rest);
            byte[] data = new byte[dataLength];
            int read = 0;
            while (read < dataLength && !inflater.finished()) {
                int n = inflater.inflate(data, read, dataLength - read);
                if (n == 0 && (inflater.needsInput() || inflater.needsDictionary())) {
                    break;
                }
                read += n;
            }
            if (read != dataLength) {
                throw new IOException("short compressed packet");
            }
            return data;
        } finally {
            inflater.end();
        }
    }

    private static int readVarInt(InputStream stream) throws IOException {
        int value = 0;
        for (int shift = 0; shift < 35; shift += 7) {
            int b = stream.read();
            if (b < 0) {
                throw new EOFException();
            }
            value |= (b & 0x7F) << shift;
            if ((b & 0x80) == 0) {
                return value;
            }
        }
        throw new IOException("VarInt too long");
    }

    private synchronized void send(int packetId, Wire.Out body) throws IOException {
        byte[] payload = new Wire.Out().varInt(packetId).raw(body.toByteArray()).toByteArray();
        byte[] frame;
        int threshold = compressionThreshold;
        if (threshold < 0) {
            frame = payload;
        } else if (payload.length < threshold) {
            frame = new Wire.Out().varInt(0).raw(payload).toByteArray();
        } else {
            frame = new Wire.Out().varInt(payload.length).raw(deflate(payload)).toByteArray();
        }
        out.write(new Wire.Out().varInt(frame.length).toByteArray());
        out.write(frame);
        out.flush();
    }

    private static byte[] deflate(byte[] data) {
        Deflater deflater = new Deflater();
        try {
            deflater.setInput(data);
            deflater.finish();
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            while (!deflater.finished()) {
                bytes.write(buffer, 0, deflater.deflate(buffer));
            }
            return bytes.toByteArray();
        } finally {
            deflater.end();
        }
    }
}
