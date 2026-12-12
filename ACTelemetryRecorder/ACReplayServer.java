import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.EOFException;
import java.io.IOException;
import java.net.BindException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetSocketAddress;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.locks.LockSupport;

/**
 * Pretends to be Assetto Corsa's remote-telemetry UDP endpoint and plays back
 * a file written by ACTelemetryRecorder.
 *
 * Behaves like AC:
 *   - listens on UDP 9996 (or --port)
 *   - answers a HANDSHAKE with the recorded handshake bytes (car, driver, track...)
 *   - after SUBSCRIBE_UPDATE it streams the recorded 328-byte car packets
 *   - after SUBSCRIBE_SPOT it streams the recorded 212-byte lap packets
 *   - DISMISS stops sending to that client
 *   - packets go out from the same port the client talked to, with the
 *     original spacing between packets (from the .timing file)
 *
 * Re-recording the replay with ACTelemetryRecorder produces a byte-for-byte
 * identical .actel file (the .timing file will differ slightly, it holds real
 * arrival times).
 *
 * Usage: java ACReplayServer file.actel [--port N] [--speed X] [--loop] [--grace MS]
 *   --port N    UDP port to listen on (default 9996; close AC first, or use another port)
 *   --speed X   1.0 = real time (default), 2.0 = double speed, 0 = no pacing (can drop packets!)
 *   --loop      after playback finishes, serve the session again for the next subscriber
 *   --grace MS  wait this long after the first subscribe before sending (default 250),
 *               so a client's second subscription arrives before data flows
 *
 * By default, once playback finishes the server goes quiet (like AC with no
 * session running) so the recorder does not create extra files.
 *
 * Reads both file versions: v2 (.actel + .timing) and the older v1 (timestamps inline).
 */
public class ACReplayServer {

    static final int OP_HANDSHAKE = 0;
    static final int OP_SUBSCRIBE_UPDATE = 1;
    static final int OP_SUBSCRIBE_SPOT = 2;
    static final int OP_DISMISS = 3;
    static final int RTLAP_SIZE = 212;

    static class Recording {
        byte[] handshake;
        List<byte[]> packets = new ArrayList<>();
        long[] offsetsMicros;
    }

    static class Client {
        volatile boolean update;
        volatile boolean spot;
    }

    static volatile boolean running = true;
    static volatile boolean finished = false;
    static final AtomicBoolean playing = new AtomicBoolean(false);
    static final Map<InetSocketAddress, Client> clients = new ConcurrentHashMap<>();

    static DatagramSocket socket;
    static Recording rec;
    static double speed = 1.0;
    static long graceMs = 250;
    static boolean loop = false;

    public static void main(String[] args) throws Exception {
        if (args.length < 1) {
            System.err.println("Usage: java ACReplayServer file.actel [--port N] [--speed X] [--loop] [--grace MS]");
            return;
        }
        Path file = Paths.get(args[0]);
        int port = 9996;
        for (int i = 1; i < args.length; i++) {
            switch (args[i]) {
                case "--port":  port = Integer.parseInt(args[++i]); break;
                case "--speed": speed = Double.parseDouble(args[++i]); break;
                case "--grace": graceMs = Long.parseLong(args[++i]); break;
                case "--loop":  loop = true; break;
                default:
                    System.err.println("Unknown option: " + args[i]);
                    return;
            }
        }

        rec = load(file);
        if (rec.packets.isEmpty()) {
            System.err.println("File contains no packets.");
            return;
        }

        ByteBuffer hb = ByteBuffer.wrap(rec.handshake).order(ByteOrder.LITTLE_ENDIAN);
        String car = readWide(hb, 100);
        String driver = readWide(hb, 100);
        hb.getInt();
        hb.getInt();
        String track = readWide(hb, 100);
        String layout = readWide(hb, 100);
        double seconds = rec.offsetsMicros[rec.offsetsMicros.length - 1] / 1_000_000.0;
        System.out.printf("Loaded %d packets (%.1f s): car=%s driver=%s track=%s layout=%s%n",
                rec.packets.size(), seconds, car, driver, track, layout);

        try {
            socket = new DatagramSocket(port);
        } catch (BindException e) {
            System.err.println("Cannot bind UDP port " + port + " - is Assetto Corsa (or another "
                    + "copy of this program) using it? Close it or use --port.");
            return;
        }
        socket.setSoTimeout(500);

        final Thread mainThread = Thread.currentThread();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running = false;
            try { mainThread.join(5000); } catch (InterruptedException ignored) { }
        }));

        System.out.println("Listening on UDP " + port + ". Point the recorder at this machine"
                + (port == 9996 ? "." : " (host:" + port + ")."));

        byte[] inBuf = new byte[256];
        DatagramPacket in = new DatagramPacket(inBuf, inBuf.length);
        while (running) {
            in.setLength(inBuf.length);
            try {
                socket.receive(in);
            } catch (SocketTimeoutException e) {
                continue;
            }
            if (in.getLength() < 12) continue;

            ByteBuffer b = ByteBuffer.wrap(inBuf, 0, in.getLength()).order(ByteOrder.LITTLE_ENDIAN);
            b.getInt(); // identifier
            b.getInt(); // version
            int op = b.getInt();
            InetSocketAddress from = new InetSocketAddress(in.getAddress(), in.getPort());

            switch (op) {
                case OP_HANDSHAKE:
                    if (finished) break; // session over: stay silent, like AC with no session
                    DatagramPacket reply = new DatagramPacket(rec.handshake, rec.handshake.length, from);
                    socket.send(reply);
                    System.out.println("Handshake from " + from);
                    break;
                case OP_SUBSCRIBE_UPDATE:
                    if (finished) break;
                    clients.computeIfAbsent(from, k -> new Client()).update = true;
                    System.out.println(from + " subscribed to car updates");
                    maybeStart();
                    break;
                case OP_SUBSCRIBE_SPOT:
                    if (finished) break;
                    clients.computeIfAbsent(from, k -> new Client()).spot = true;
                    System.out.println(from + " subscribed to lap events");
                    maybeStart();
                    break;
                case OP_DISMISS:
                    if (clients.remove(from) != null) System.out.println(from + " dismissed");
                    break;
                default:
                    break;
            }
        }
        socket.close();
        System.out.println("Stopped.");
    }

    static void maybeStart() {
        if (!finished && playing.compareAndSet(false, true)) {
            Thread t = new Thread(ACReplayServer::play, "playback");
            t.setDaemon(true);
            t.start();
        }
    }

    static void play() {
        int n = rec.packets.size();
        try {
            sleep(graceMs);
            System.out.println("Playback started (" + n + " packets).");
            long start = System.nanoTime();
            for (int i = 0; i < n && running; i++) {
                if (speed > 0) {
                    waitUntil(start + (long) (rec.offsetsMicros[i] * 1000.0 / speed));
                }
                byte[] p = rec.packets.get(i);
                boolean isLap = p.length == RTLAP_SIZE;
                DatagramPacket dp = new DatagramPacket(p, p.length);
                for (Map.Entry<InetSocketAddress, Client> e : clients.entrySet()) {
                    Client c = e.getValue();
                    if (isLap ? c.spot : c.update) {
                        dp.setSocketAddress(e.getKey());
                        socket.send(dp);
                    }
                }
                if ((i + 1) % 1000 == 0) System.out.println((i + 1) + " packets sent...");
            }
        } catch (IOException e) {
            System.err.println("Send error: " + e.getMessage());
        } finally {
            clients.clear();
            if (loop) {
                finished = false;
                System.out.println("Playback finished - waiting for the next subscriber (--loop).");
            } else {
                finished = true;
                System.out.println("Playback finished. Going quiet (like AC with no session). "
                        + "Press Ctrl+C when the recorder has closed its file.");
            }
            playing.set(false);
        }
    }

    static void waitUntil(long targetNanos) {
        long rem;
        while (running && (rem = targetNanos - System.nanoTime()) > 0) {
            if (rem > 2_000_000L) LockSupport.parkNanos(rem - 1_000_000L);
            else Thread.yield();
        }
    }

    // ---------------------------------------------------------------- loading

    static Recording load(Path file) throws IOException {
        Recording r = new Recording();
        List<Long> v1Stamps = new ArrayList<>();
        int version;

        try (DataInputStream in = new DataInputStream(
                new BufferedInputStream(Files.newInputStream(file), 1 << 16))) {
            byte[] magic = new byte[4];
            in.readFully(magic);
            if (!"ACTL".equals(new String(magic, StandardCharsets.US_ASCII))) {
                throw new IOException("Not an .actel file: " + file);
            }
            version = in.readInt();
            if (version != 1 && version != 2) {
                throw new IOException("Unsupported file version " + version);
            }
            int hsLen = in.readInt();
            if (hsLen < 0 || hsLen > 4096) throw new IOException("Corrupt header");
            r.handshake = new byte[hsLen];
            in.readFully(r.handshake);

            while (true) {
                try {
                    long ts = (version == 1) ? in.readLong() : 0L;
                    int len = in.readInt();
                    if (len < 0 || len > 65535) {
                        System.err.println("Corrupt record length; stopping at packet " + r.packets.size());
                        break;
                    }
                    byte[] p = new byte[len];
                    in.readFully(p);
                    r.packets.add(p);
                    if (version == 1) v1Stamps.add(ts);
                } catch (EOFException e) {
                    break; // end of file (or a truncated last record, which is dropped)
                }
            }
        }

        int n = r.packets.size();
        if (version == 1) {
            r.offsetsMicros = new long[n];
            for (int i = 0; i < n; i++) {
                r.offsetsMicros[i] = (v1Stamps.get(i) - v1Stamps.get(0)) * 1000L;
            }
            return r;
        }

        Path timing = timingPathFor(file);
        if (Files.exists(timing)) {
            List<Long> offs = new ArrayList<>();
            try (DataInputStream tin = new DataInputStream(
                    new BufferedInputStream(Files.newInputStream(timing), 1 << 16))) {
                byte[] magic = new byte[4];
                tin.readFully(magic);
                if (!"ACTT".equals(new String(magic, StandardCharsets.US_ASCII))) {
                    throw new IOException("Not a .timing file: " + timing);
                }
                tin.readInt(); // version
                while (true) {
                    try {
                        offs.add(tin.readLong());
                    } catch (EOFException e) {
                        break;
                    }
                }
            }
            if (offs.size() < n) {
                System.err.println("Timing file has fewer entries (" + offs.size() + ") than packets ("
                        + n + "); truncating playback.");
                n = offs.size();
                r.packets = new ArrayList<>(r.packets.subList(0, n));
            }
            r.offsetsMicros = new long[n];
            for (int i = 0; i < n; i++) r.offsetsMicros[i] = offs.get(i);
        } else {
            System.err.println("No .timing file found next to " + file.getFileName()
                    + " - assuming a steady 60 packets/second.");
            r.offsetsMicros = new long[n];
            for (int i = 0; i < n; i++) r.offsetsMicros[i] = i * 16_667L;
        }
        return r;
    }

    static Path timingPathFor(Path actelFile) {
        String n = actelFile.getFileName().toString();
        if (n.endsWith(".actel")) n = n.substring(0, n.length() - ".actel".length());
        return actelFile.resolveSibling(n + ".timing");
    }

    /** AC strings are UTF-16LE char[50], terminated by '\0' or '%'. */
    static String readWide(ByteBuffer bb, int bytes) {
        byte[] tmp = new byte[bytes];
        bb.get(tmp);
        String s = new String(tmp, StandardCharsets.UTF_16LE);
        int end = s.length();
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            if (c == '\0' || c == '%') { end = i; break; }
        }
        return s.substring(0, end).trim();
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { running = false; }
    }
}