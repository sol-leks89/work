import java.io.BufferedOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.net.DatagramPacket;
import java.net.DatagramSocket;
import java.net.InetAddress;
import java.net.SocketTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/**
 * Assetto Corsa remote telemetry recorder (file format v2).
 *
 * Performs the AC UDP handshake (default port 9996), subscribes to telemetry
 * updates (and optionally lap events), and records every packet received.
 *
 * Two files are written per session, sharing a base name
 * (timestamp_track_layout_car_driver):
 *
 *   base.actel   - the DETERMINISTIC content: handshake + raw packets.
 *                  Replaying it with ACReplayServer and re-recording gives a
 *                  byte-for-byte identical copy.
 *       header : "ACTL" | int version=2 | int handshakeLen | handshake bytes
 *       records: int length | raw UDP payload
 *
 *   base.timing  - the NON-deterministic part: when each packet arrived.
 *       header : "ACTT" | int version=1
 *       records: long microsSinceFirstPacket   (one per packet, same order)
 *
 * Header/record fields are big-endian (Java DataOutputStream); the raw AC
 * payloads are little-endian, exactly as AC sent them.
 * Payload size 328 = RTCarInfo (car telemetry), 212 = RTLap (lap completed).
 *
 * If AC stops sending (session ended / game closed) the files are closed and
 * the program waits for the next session, starting NEW files.
 *
 * Usage: java ACTelemetryRecorder [host[:port]] [outputDir] [--no-laps]
 *   host      default 127.0.0.1 (the PC running AC), port default 9996
 *   outputDir default ./ac-telemetry
 */
public class ACTelemetryRecorder {

    static final int AC_PORT = 9996;
    static final int OP_HANDSHAKE = 0;
    static final int OP_SUBSCRIBE_UPDATE = 1;
    static final int OP_SUBSCRIBE_SPOT = 2;
    static final int OP_DISMISS = 3;

    static final int FILE_VERSION = 2;
    static final int HANDSHAKE_RESPONSE_SIZE = 408; // 4 x char[50] (UTF-16) + 2 ints
    static final int IDLE_TIMEOUT_MS = 10_000;      // no packets for this long = session over
    static final int RETRY_DELAY_MS = 3_000;

    static volatile boolean running = true;

    public static void main(String[] args) throws Exception {
        String host = "127.0.0.1";
        int port = AC_PORT;
        Path outDir = Paths.get("ac-telemetry");
        boolean laps = true;

        int positional = 0;
        for (String a : args) {
            if (a.equals("--no-laps")) {
                laps = false;
            } else if (positional == 0) {
                int c = a.lastIndexOf(':');
                if (c > 0) {
                    host = a.substring(0, c);
                    port = Integer.parseInt(a.substring(c + 1));
                } else {
                    host = a;
                }
                positional++;
            } else if (positional == 1) {
                outDir = Paths.get(a);
                positional++;
            }
        }
        Files.createDirectories(outDir);

        final Thread mainThread = Thread.currentThread();
        Runtime.getRuntime().addShutdownHook(new Thread(() -> {
            running = false;
            try { mainThread.join(5000); } catch (InterruptedException ignored) { }
        }));

        InetAddress addr = InetAddress.getByName(host);
        System.out.println("Waiting for Assetto Corsa at " + host + ":" + port
                + " (start a session and get on track). Ctrl+C to quit.");

        while (running) {
            try (DatagramSocket socket = new DatagramSocket()) {
                socket.connect(addr, port);
                socket.setSoTimeout(1000);
                recordSession(socket, outDir, laps);
            } catch (SocketTimeoutException e) {
                // no handshake reply yet; AC probably not in a session
            } catch (IOException e) {
                System.err.println("I/O error: " + e.getMessage());
            }
            if (running) sleep(RETRY_DELAY_MS);
        }
        System.out.println("Stopped.");
    }

    static void recordSession(DatagramSocket socket, Path outDir, boolean laps) throws IOException {
        // 1. Handshake
        send(socket, OP_HANDSHAKE);
        byte[] buf = new byte[2048];
        DatagramPacket pkt = new DatagramPacket(buf, buf.length);
        socket.receive(pkt); // throws SocketTimeoutException if AC isn't answering
        if (pkt.getLength() < HANDSHAKE_RESPONSE_SIZE) {
            throw new IOException("Unexpected handshake response size: " + pkt.getLength());
        }
        byte[] handshake = new byte[pkt.getLength()];
        System.arraycopy(buf, 0, handshake, 0, handshake.length);

        ByteBuffer bb = ByteBuffer.wrap(handshake).order(ByteOrder.LITTLE_ENDIAN);
        String car = readWide(bb, 100);
        String driver = readWide(bb, 100);
        bb.getInt(); // identifier
        bb.getInt(); // version
        String track = readWide(bb, 100);
        String layout = readWide(bb, 100);

        System.out.printf("Session found: car=%s driver=%s track=%s layout=%s%n",
                car, driver, track, layout);

        // 2. Subscribe
        send(socket, OP_SUBSCRIBE_UPDATE);
        if (laps) send(socket, OP_SUBSCRIBE_SPOT);

        // 3. Record
        Path file = uniqueFile(outDir, track, layout, car, driver);
        Path timingFile = timingPathFor(file);
        long count = 0;
        try (DataOutputStream out = new DataOutputStream(
                     new BufferedOutputStream(Files.newOutputStream(file), 1 << 16));
             DataOutputStream timing = new DataOutputStream(
                     new BufferedOutputStream(Files.newOutputStream(timingFile), 1 << 16))) {

            out.write(new byte[] {'A', 'C', 'T', 'L'});
            out.writeInt(FILE_VERSION);
            out.writeInt(handshake.length);
            out.write(handshake);

            timing.write(new byte[] {'A', 'C', 'T', 'T'});
            timing.writeInt(1);

            System.out.println("Recording to " + file.toAbsolutePath());
            long lastPacketMs = System.currentTimeMillis();
            long lastFlushMs = lastPacketMs;
            long firstNano = -1;

            while (running) {
                pkt.setLength(buf.length);
                try {
                    socket.receive(pkt);
                } catch (SocketTimeoutException e) {
                    if (System.currentTimeMillis() - lastPacketMs > IDLE_TIMEOUT_MS) {
                        System.out.println("No data for " + (IDLE_TIMEOUT_MS / 1000)
                                + "s - session ended.");
                        break;
                    }
                    continue;
                }
                long nano = System.nanoTime();
                long nowMs = System.currentTimeMillis();
                lastPacketMs = nowMs;
                if (firstNano < 0) firstNano = nano;

                out.writeInt(pkt.getLength());
                out.write(buf, 0, pkt.getLength());
                timing.writeLong((nano - firstNano) / 1000L);
                count++;

                if (nowMs - lastFlushMs >= 1000) {
                    out.flush();
                    timing.flush();
                    lastFlushMs = nowMs;
                }
                if (count % 1000 == 0) System.out.println(count + " packets recorded...");
            }
            out.flush();
            timing.flush();
        } finally {
            try { send(socket, OP_DISMISS); } catch (IOException ignored) { }
            System.out.println("Closed " + file.getFileName() + " (" + count + " packets)");
        }
    }

    /** Handshaker struct: int identifier, int version, int operationId (little-endian). */
    static void send(DatagramSocket socket, int operation) throws IOException {
        ByteBuffer b = ByteBuffer.allocate(12).order(ByteOrder.LITTLE_ENDIAN);
        b.putInt(1);          // identifier (device type)
        b.putInt(1);          // version
        b.putInt(operation);
        byte[] data = b.array();
        socket.send(new DatagramPacket(data, data.length));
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

    static Path timingPathFor(Path actelFile) {
        String n = actelFile.getFileName().toString();
        return actelFile.resolveSibling(n.substring(0, n.length() - ".actel".length()) + ".timing");
    }

    static Path uniqueFile(Path dir, String track, String layout, String car, String driver) {
        String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss"));
        String base = stamp + "_" + clean(track) + "_" + clean(layout)
                + "_" + clean(car) + "_" + clean(driver);
        Path p = dir.resolve(base + ".actel");
        int n = 2;
        while (Files.exists(p) || Files.exists(timingPathFor(p))) {
            p = dir.resolve(base + "_" + n++ + ".actel");
        }
        return p;
    }

    static String clean(String s) {
        String c = s.replaceAll("[^A-Za-z0-9._-]+", "_").replaceAll("^_+|_+$", "");
        if (c.isEmpty()) c = "unknown";
        return c.length() > 40 ? c.substring(0, 40) : c;
    }

    static void sleep(long ms) {
        try { Thread.sleep(ms); } catch (InterruptedException e) { running = false; }
    }
}