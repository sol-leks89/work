package net.brakingpoint.AC;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/**
 * Assetto Corsa shared-memory 'graphics' block (the C# Graphics struct), 288 bytes.
 *
 * Layout: little-endian, 4-byte packing, strings are fixed-size UTF-16LE arrays
 * terminated by '\0'. One 2-byte alignment gap (after tyreCompound) is skipped.
 * Enum fields are read from AC's raw ints; flag fields that were ints in the C#
 * struct are exposed as booleans. Fields whose C# name started with 'i' (iCurrentTime
 * and so on) are named ...Ms here.
 *
 * Parse with: GraphicsInfo.fromBytes(mapping.read(GraphicsInfo.SIZE))
 */
public class GraphicsInfo {

    /** Size of the block in bytes. */
    public static final int SIZE = 288;

    /** Update counter; changes whenever AC refreshes this block. */
    private int packetId;
    /** Game status (off, replay, live, pause). */
    private AcStatus status;
    /** Session type. */
    private AcSessionType session;
    /** Current lap time as formatted text. */
    private String currentTime;
    /** Last lap time as formatted text. */
    private String lastTime;
    /** Best lap time as formatted text. */
    private String bestTime;
    /** Last split time as formatted text. */
    private String split;
    /** Laps completed. */
    private int completedLaps;
    /** Race position of the player's car. */
    private int position;
    /** Current lap time in ms (C# iCurrentTime). */
    private int currentTimeMs;
    /** Last lap time in ms (C# iLastTime). */
    private int lastTimeMs;
    /** Best lap time in ms (C# iBestTime). */
    private int bestTimeMs;
    /** Session time left, as reported by AC. */
    private float sessionTimeLeft;
    /** Distance travelled, as reported by AC. */
    private float distanceTraveled;
    /** Car is in the pit (C# IsInPit). */
    private boolean inPit;
    /** Index of the current sector. */
    private int currentSectorIndex;
    /** Last sector time, as reported by AC. */
    private int lastSectorTime;
    /** Number of laps in the session. */
    private int numberOfLaps;
    /** Tyre compound name. */
    private String tyreCompound;
    /** Replay speed multiplier. */
    private float replayTimeMultiplier;
    /** Position around the lap, 0..1. */
    private float normalizedCarPosition;
    /** World coordinates of the car (x, y, z). */
    private float[] carCoordinates;
    /** Penalty time, as reported by AC. */
    private float penaltyTime;
    /** Flag currently shown to the player. */
    private AcFlagType flag;
    /** Ideal-line aid is on. */
    private boolean idealLineOn;
    /** Car is in the pit lane (since AC 1.5; C# IsInPitLane). */
    private boolean inPitLane;
    /** Surface grip (since AC 1.5). */
    private float surfaceGrip;
    /** Mandatory pit stop completed (since AC 1.13). */
    private boolean mandatoryPitDone;

    public GraphicsInfo() { }

    public static GraphicsInfo fromBytes(byte[] data) {
        return fromBytes(data, 0, data.length);
    }

    public static GraphicsInfo fromBytes(byte[] data, int offset, int length) {
        if (length < SIZE) {
            throw new IllegalArgumentException("Need " + SIZE + " bytes, got " + length);
        }
        ByteBuffer b = ByteBuffer.wrap(data, offset, length).order(ByteOrder.LITTLE_ENDIAN);
        GraphicsInfo r = new GraphicsInfo();
        r.packetId = b.getInt();
        r.status = AcStatus.fromValue(b.getInt());
        r.session = AcSessionType.fromValue(b.getInt());
        r.currentTime = readWideZ(b, 30);
        r.lastTime = readWideZ(b, 30);
        r.bestTime = readWideZ(b, 30);
        r.split = readWideZ(b, 30);
        r.completedLaps = b.getInt();
        r.position = b.getInt();
        r.currentTimeMs = b.getInt();
        r.lastTimeMs = b.getInt();
        r.bestTimeMs = b.getInt();
        r.sessionTimeLeft = b.getFloat();
        r.distanceTraveled = b.getFloat();
        r.inPit = b.getInt() != 0;
        r.currentSectorIndex = b.getInt();
        r.lastSectorTime = b.getInt();
        r.numberOfLaps = b.getInt();
        r.tyreCompound = readWideZ(b, 66);
        skip(b, 2); // alignment padding
        r.replayTimeMultiplier = b.getFloat();
        r.normalizedCarPosition = b.getFloat();
        r.carCoordinates = readFloats(b, 3);
        r.penaltyTime = b.getFloat();
        r.flag = AcFlagType.fromValue(b.getInt());
        r.idealLineOn = b.getInt() != 0;
        r.inPitLane = b.getInt() != 0;
        r.surfaceGrip = b.getFloat();
        r.mandatoryPitDone = b.getInt() != 0;
        return r;
    }

    private static float[] readFloats(ByteBuffer b, int n) {
        float[] a = new float[n];
        for (int i = 0; i < n; i++) a[i] = b.getFloat();
        return a;
    }

    private static void skip(ByteBuffer b, int n) {
        b.position(b.position() + n);
    }

    /** Reads a fixed-size UTF-16LE string, cut at the first '\0'. */
    private static String readWideZ(ByteBuffer b, int bytes) {
        byte[] tmp = new byte[bytes];
        b.get(tmp);
        String s = new String(tmp, StandardCharsets.UTF_16LE);
        int end = s.indexOf('\0');
        return (end >= 0 ? s.substring(0, end) : s).trim();
    }

    public int getPacketId() { return packetId; }
    public void setPacketId(int packetId) { this.packetId = packetId; }
    public AcStatus getStatus() { return status; }
    public void setStatus(AcStatus status) { this.status = status; }
    public AcSessionType getSession() { return session; }
    public void setSession(AcSessionType session) { this.session = session; }
    public String getCurrentTime() { return currentTime; }
    public void setCurrentTime(String currentTime) { this.currentTime = currentTime; }
    public String getLastTime() { return lastTime; }
    public void setLastTime(String lastTime) { this.lastTime = lastTime; }
    public String getBestTime() { return bestTime; }
    public void setBestTime(String bestTime) { this.bestTime = bestTime; }
    public String getSplit() { return split; }
    public void setSplit(String split) { this.split = split; }
    public int getCompletedLaps() { return completedLaps; }
    public void setCompletedLaps(int completedLaps) { this.completedLaps = completedLaps; }
    public int getPosition() { return position; }
    public void setPosition(int position) { this.position = position; }
    public int getCurrentTimeMs() { return currentTimeMs; }
    public void setCurrentTimeMs(int currentTimeMs) { this.currentTimeMs = currentTimeMs; }
    public int getLastTimeMs() { return lastTimeMs; }
    public void setLastTimeMs(int lastTimeMs) { this.lastTimeMs = lastTimeMs; }
    public int getBestTimeMs() { return bestTimeMs; }
    public void setBestTimeMs(int bestTimeMs) { this.bestTimeMs = bestTimeMs; }
    public float getSessionTimeLeft() { return sessionTimeLeft; }
    public void setSessionTimeLeft(float sessionTimeLeft) { this.sessionTimeLeft = sessionTimeLeft; }
    public float getDistanceTraveled() { return distanceTraveled; }
    public void setDistanceTraveled(float distanceTraveled) { this.distanceTraveled = distanceTraveled; }
    public boolean isInPit() { return inPit; }
    public void setInPit(boolean inPit) { this.inPit = inPit; }
    public int getCurrentSectorIndex() { return currentSectorIndex; }
    public void setCurrentSectorIndex(int currentSectorIndex) { this.currentSectorIndex = currentSectorIndex; }
    public int getLastSectorTime() { return lastSectorTime; }
    public void setLastSectorTime(int lastSectorTime) { this.lastSectorTime = lastSectorTime; }
    public int getNumberOfLaps() { return numberOfLaps; }
    public void setNumberOfLaps(int numberOfLaps) { this.numberOfLaps = numberOfLaps; }
    public String getTyreCompound() { return tyreCompound; }
    public void setTyreCompound(String tyreCompound) { this.tyreCompound = tyreCompound; }
    public float getReplayTimeMultiplier() { return replayTimeMultiplier; }
    public void setReplayTimeMultiplier(float replayTimeMultiplier) { this.replayTimeMultiplier = replayTimeMultiplier; }
    public float getNormalizedCarPosition() { return normalizedCarPosition; }
    public void setNormalizedCarPosition(float normalizedCarPosition) { this.normalizedCarPosition = normalizedCarPosition; }
    public float[] getCarCoordinates() { return carCoordinates; }
    public void setCarCoordinates(float[] carCoordinates) { this.carCoordinates = carCoordinates; }
    public float getPenaltyTime() { return penaltyTime; }
    public void setPenaltyTime(float penaltyTime) { this.penaltyTime = penaltyTime; }
    public AcFlagType getFlag() { return flag; }
    public void setFlag(AcFlagType flag) { this.flag = flag; }
    public boolean isIdealLineOn() { return idealLineOn; }
    public void setIdealLineOn(boolean idealLineOn) { this.idealLineOn = idealLineOn; }
    public boolean isInPitLane() { return inPitLane; }
    public void setInPitLane(boolean inPitLane) { this.inPitLane = inPitLane; }
    public float getSurfaceGrip() { return surfaceGrip; }
    public void setSurfaceGrip(float surfaceGrip) { this.surfaceGrip = surfaceGrip; }
    public boolean isMandatoryPitDone() { return mandatoryPitDone; }
    public void setMandatoryPitDone(boolean mandatoryPitDone) { this.mandatoryPitDone = mandatoryPitDone; }

    @Override
    public String toString() {
        return "GraphicsInfo{status=" + status + ", session=" + session
                + ", lap=" + completedLaps + ", position=" + position
                + ", time=" + currentTime + ", flag=" + flag + "}";
    }
}
