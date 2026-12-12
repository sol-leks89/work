package net.brakingpoint.AC;

import com.sun.jna.Native;
import com.sun.jna.Pointer;
import com.sun.jna.WString;
import com.sun.jna.win32.StdCallLibrary;

/**
 * Minimal JNA binding for the kernel32 functions used to read AC's shared memory.
 * Requires JNA 5.x (Native.load) on the classpath.
 *
 * The interface must be public: JNA builds its implementation at runtime and a
 * package-private interface can fail with an access error.
 */
public interface Kernel32 extends StdCallLibrary {

    Kernel32 INSTANCE = Native.load("kernel32", Kernel32.class);

    /** Wide-character function, so the name must be a WString (not a String). */
    Pointer OpenFileMappingW(int access, boolean inherit, WString name);

    Pointer MapViewOfFile(Pointer handle, int access, int offsetHigh, int offsetLow, long bytes);

    boolean UnmapViewOfFile(Pointer address);

    boolean CloseHandle(Pointer handle);
}
