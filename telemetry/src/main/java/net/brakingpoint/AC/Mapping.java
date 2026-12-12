package net.brakingpoint.AC;

import com.sun.jna.Pointer;
import com.sun.jna.WString;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Read-only view of a named Windows shared-memory block, such as the ones
 * Assetto Corsa publishes while a session is running.
 *
 * Usage:
 * <pre>
 *   try (Mapping physics = new Mapping(Mapping.PHYSICS)) {
 *       ByteBuffer b = physics.readBuffer();   // little-endian copy of the block
 *       ...
 *   }
 * </pre>
 *
 * The block only exists while AC is running a session; the constructor throws
 * if it cannot be opened, so callers should retry until AC is ready.
 * Needs a 64-bit JVM and JNA 5.x.
 */
public class Mapping implements AutoCloseable {

    /** Block names as used by AC (check against AC's shared-memory documentation). */
    public static final String PHYSICS = "Local\\acpmf_physics";
    public static final String GRAPHICS = "Local\\acpmf_graphics";
    public static final String STATIC = "Local\\acpmf_static";

    static final int FILE_MAP_READ = 4;

    /** Default number of bytes copied by read(); AC's blocks are smaller than this. */
    public static final int BLOCK = 4096;

    private Pointer handle;
    private Pointer view;

    public Mapping(String name) {
        Kernel32 k = Kernel32.INSTANCE;
        handle = k.OpenFileMappingW(FILE_MAP_READ, false, new WString(name));
        if (handle == null) {
            throw new IllegalStateException("Cannot open shared memory: " + name
                    + " (is Assetto Corsa running a session?)");
        }
        view = k.MapViewOfFile(handle, FILE_MAP_READ, 0, 0, 0);
        if (view == null) {
            k.CloseHandle(handle);
            handle = null;
            throw new IllegalStateException("Cannot map shared memory: " + name);
        }
    }

    /** Copies the first BLOCK bytes of the mapping. */
    public byte[] read() {
        return read(BLOCK);
    }

    /** Copies the first {@code bytes} bytes of the mapping. */
    public byte[] read(int bytes) {
        if (view == null) throw new IllegalStateException("Mapping is closed");
        return view.getByteArray(0, bytes);
    }

    /** Copies the block and wraps it as a little-endian ByteBuffer, ready for parsing. */
    public ByteBuffer readBuffer() {
        return ByteBuffer.wrap(read()).order(ByteOrder.LITTLE_ENDIAN);
    }

    @Override
    public void close() {
        Kernel32 k = Kernel32.INSTANCE;
        if (view != null) {
            k.UnmapViewOfFile(view);
            view = null;
        }
        if (handle != null) {
            k.CloseHandle(handle);
            handle = null;
        }
    }
}
