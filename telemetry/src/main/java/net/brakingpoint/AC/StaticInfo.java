package net.brakingpoint.AC;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;

/**
 * Assetto Corsa shared-memory 'static' block (the C# StaticInfo struct), 648 bytes.
 *
 * Layout: little-endian, 4-byte packing, strings are fixed-size UTF-16LE arrays
 * terminated by '\0'. Three 2-byte alignment gaps are skipped when parsing (after
 * playerNick, trackConfiguration and carSkin, as the following 4-byte field needs
 * alignment); sectorCount, ersMaxJ and reversedGridPositions follow them.
 *
 * Fields that were ints used as flags in the C# struct are exposed as booleans.
 * Parse with: StaticInfo.fromBytes(mapping.read(StaticInfo.SIZE))
 */
public class StaticInfo {

    /** Size of the block in bytes. */
    public static final int SIZE = 648;

    /** Shared-memory layout version string. */
    private String smVersion;
    /** Assetto Corsa version string. */
    private String acVersion;
    /** Number of sessions in the event. */
    private int numberOfSessions;
    /** Number of cars in the session. */
    private int numCars;
    /** Car model name. */
    private String carModel;
    /** Track name. */
    private String track;
    /** Player first name. */
    private String playerName;
    /** Player surname. */
    private String playerSurname;
    /** Player nickname. */
    private String playerNick;
    /** Number of sectors on the track. */
    private int sectorCount;
    /** Maximum torque, as reported by AC. */
    private float maxTorque;
    /** Maximum power, as reported by AC. */
    private float maxPower;
    /** Maximum engine RPM. */
    private int maxRpm;
    /** Fuel tank capacity. */
    private float maxFuel;
    /** Maximum suspension travel per tyre (FL, FR, RL, RR). */
    private float[] suspensionMaxTravel;
    /** Tyre radius per tyre (FL, FR, RL, RR). */
    private float[] tyreRadius;
    /** Maximum turbo boost (since AC 1.5). */
    private float maxTurboBoost;
    /** Deprecated: air temperature moved to the physics block in AC 1.6. */
    private float deprecated1;
    /** Deprecated: road temperature moved to the physics block in AC 1.6. */
    private float deprecated2;
    /** Penalties are enabled. */
    private boolean penaltiesEnabled;
    /** Fuel consumption rate setting. */
    private float aidFuelRate;
    /** Tyre wear rate setting. */
    private float aidTireRate;
    /** Mechanical damage setting. */
    private float aidMechanicalDamage;
    /** Tyre blankets are allowed. */
    private boolean aidAllowTyreBlankets;
    /** Stability control setting. */
    private float aidStability;
    /** Auto clutch is on. */
    private boolean aidAutoClutch;
    /** Auto blip is on. */
    private boolean aidAutoBlip;
    /** Car has DRS (since AC 1.7.1). */
    private boolean hasDRS;
    /** Car has ERS. */
    private boolean hasERS;
    /** Car has KERS. */
    private boolean hasKERS;
    /** KERS capacity in joules. */
    private float kersMaxJoules;
    /** Number of engine-brake settings. */
    private int engineBrakeSettingsCount;
    /** Number of ERS power-controller settings. */
    private int ersPowerControllerCount;
    /** Length of the track's spline (since AC 1.7.2). */
    private float trackSPlineLength;
    /** Track layout/configuration name. */
    private String trackConfiguration;
    /** ERS capacity in joules (since AC 1.10.2). */
    private float ersMaxJ;
    /** Race is timed rather than lap-limited (since AC 1.13). */
    private boolean isTimedRace;
    /** Timed race has an extra lap. */
    private boolean hasExtraLap;
    /** Car skin name. */
    private String carSkin;
    /** Number of reversed grid positions. */
    private int reversedGridPositions;
    /** Pit window start, as reported by AC. */
    private int pitWindowStart;
    /** Pit window end, as reported by AC. */
    private int pitWindowEnd;

    public StaticInfo() { }

    public static StaticInfo fromBytes(byte[] data) {
        return fromBytes(data, 0, data.length);
    }

    public static StaticInfo fromBytes(byte[] data, int offset, int length) {
        if (length < SIZE) {
            throw new IllegalArgumentException("Need " + SIZE + " bytes, got " + length);
        }
        ByteBuffer b = ByteBuffer.wrap(data, offset, length).order(ByteOrder.LITTLE_ENDIAN);
        StaticInfo r = new StaticInfo();
        r.smVersion = readWideZ(b, 30);
        r.acVersion = readWideZ(b, 30);
        r.numberOfSessions = b.getInt();
        r.numCars = b.getInt();
        r.carModel = readWideZ(b, 66);
        r.track = readWideZ(b, 66);
        r.playerName = readWideZ(b, 66);
        r.playerSurname = readWideZ(b, 66);
        r.playerNick = readWideZ(b, 66);
        skip(b, 2); // alignment padding
        r.sectorCount = b.getInt();
        r.maxTorque = b.getFloat();
        r.maxPower = b.getFloat();
        r.maxRpm = b.getInt();
        r.maxFuel = b.getFloat();
        r.suspensionMaxTravel = readFloats(b, 4);
        r.tyreRadius = readFloats(b, 4);
        r.maxTurboBoost = b.getFloat();
        r.deprecated1 = b.getFloat();
        r.deprecated2 = b.getFloat();
        r.penaltiesEnabled = b.getInt() != 0;
        r.aidFuelRate = b.getFloat();
        r.aidTireRate = b.getFloat();
        r.aidMechanicalDamage = b.getFloat();
        r.aidAllowTyreBlankets = b.getInt() != 0;
        r.aidStability = b.getFloat();
        r.aidAutoClutch = b.getInt() != 0;
        r.aidAutoBlip = b.getInt() != 0;
        r.hasDRS = b.getInt() != 0;
        r.hasERS = b.getInt() != 0;
        r.hasKERS = b.getInt() != 0;
        r.kersMaxJoules = b.getFloat();
        r.engineBrakeSettingsCount = b.getInt();
        r.ersPowerControllerCount = b.getInt();
        r.trackSPlineLength = b.getFloat();
        r.trackConfiguration = readWideZ(b, 30);
        skip(b, 2); // alignment padding
        r.ersMaxJ = b.getFloat();
        r.isTimedRace = b.getInt() != 0;
        r.hasExtraLap = b.getInt() != 0;
        r.carSkin = readWideZ(b, 66);
        skip(b, 2); // alignment padding
        r.reversedGridPositions = b.getInt();
        r.pitWindowStart = b.getInt();
        r.pitWindowEnd = b.getInt();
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

    public String getSmVersion() { return smVersion; }
    public void setSmVersion(String smVersion) { this.smVersion = smVersion; }
    public String getAcVersion() { return acVersion; }
    public void setAcVersion(String acVersion) { this.acVersion = acVersion; }
    public int getNumberOfSessions() { return numberOfSessions; }
    public void setNumberOfSessions(int numberOfSessions) { this.numberOfSessions = numberOfSessions; }
    public int getNumCars() { return numCars; }
    public void setNumCars(int numCars) { this.numCars = numCars; }
    public String getCarModel() { return carModel; }
    public void setCarModel(String carModel) { this.carModel = carModel; }
    public String getTrack() { return track; }
    public void setTrack(String track) { this.track = track; }
    public String getPlayerName() { return playerName; }
    public void setPlayerName(String playerName) { this.playerName = playerName; }
    public String getPlayerSurname() { return playerSurname; }
    public void setPlayerSurname(String playerSurname) { this.playerSurname = playerSurname; }
    public String getPlayerNick() { return playerNick; }
    public void setPlayerNick(String playerNick) { this.playerNick = playerNick; }
    public int getSectorCount() { return sectorCount; }
    public void setSectorCount(int sectorCount) { this.sectorCount = sectorCount; }
    public float getMaxTorque() { return maxTorque; }
    public void setMaxTorque(float maxTorque) { this.maxTorque = maxTorque; }
    public float getMaxPower() { return maxPower; }
    public void setMaxPower(float maxPower) { this.maxPower = maxPower; }
    public int getMaxRpm() { return maxRpm; }
    public void setMaxRpm(int maxRpm) { this.maxRpm = maxRpm; }
    public float getMaxFuel() { return maxFuel; }
    public void setMaxFuel(float maxFuel) { this.maxFuel = maxFuel; }
    public float[] getSuspensionMaxTravel() { return suspensionMaxTravel; }
    public void setSuspensionMaxTravel(float[] suspensionMaxTravel) { this.suspensionMaxTravel = suspensionMaxTravel; }
    public float[] getTyreRadius() { return tyreRadius; }
    public void setTyreRadius(float[] tyreRadius) { this.tyreRadius = tyreRadius; }
    public float getMaxTurboBoost() { return maxTurboBoost; }
    public void setMaxTurboBoost(float maxTurboBoost) { this.maxTurboBoost = maxTurboBoost; }
    public float getDeprecated1() { return deprecated1; }
    public void setDeprecated1(float deprecated1) { this.deprecated1 = deprecated1; }
    public float getDeprecated2() { return deprecated2; }
    public void setDeprecated2(float deprecated2) { this.deprecated2 = deprecated2; }
    public boolean isPenaltiesEnabled() { return penaltiesEnabled; }
    public void setPenaltiesEnabled(boolean penaltiesEnabled) { this.penaltiesEnabled = penaltiesEnabled; }
    public float getAidFuelRate() { return aidFuelRate; }
    public void setAidFuelRate(float aidFuelRate) { this.aidFuelRate = aidFuelRate; }
    public float getAidTireRate() { return aidTireRate; }
    public void setAidTireRate(float aidTireRate) { this.aidTireRate = aidTireRate; }
    public float getAidMechanicalDamage() { return aidMechanicalDamage; }
    public void setAidMechanicalDamage(float aidMechanicalDamage) { this.aidMechanicalDamage = aidMechanicalDamage; }
    public boolean isAidAllowTyreBlankets() { return aidAllowTyreBlankets; }
    public void setAidAllowTyreBlankets(boolean aidAllowTyreBlankets) { this.aidAllowTyreBlankets = aidAllowTyreBlankets; }
    public float getAidStability() { return aidStability; }
    public void setAidStability(float aidStability) { this.aidStability = aidStability; }
    public boolean isAidAutoClutch() { return aidAutoClutch; }
    public void setAidAutoClutch(boolean aidAutoClutch) { this.aidAutoClutch = aidAutoClutch; }
    public boolean isAidAutoBlip() { return aidAutoBlip; }
    public void setAidAutoBlip(boolean aidAutoBlip) { this.aidAutoBlip = aidAutoBlip; }
    public boolean isHasDRS() { return hasDRS; }
    public void setHasDRS(boolean hasDRS) { this.hasDRS = hasDRS; }
    public boolean isHasERS() { return hasERS; }
    public void setHasERS(boolean hasERS) { this.hasERS = hasERS; }
    public boolean isHasKERS() { return hasKERS; }
    public void setHasKERS(boolean hasKERS) { this.hasKERS = hasKERS; }
    public float getKersMaxJoules() { return kersMaxJoules; }
    public void setKersMaxJoules(float kersMaxJoules) { this.kersMaxJoules = kersMaxJoules; }
    public int getEngineBrakeSettingsCount() { return engineBrakeSettingsCount; }
    public void setEngineBrakeSettingsCount(int engineBrakeSettingsCount) { this.engineBrakeSettingsCount = engineBrakeSettingsCount; }
    public int getErsPowerControllerCount() { return ersPowerControllerCount; }
    public void setErsPowerControllerCount(int ersPowerControllerCount) { this.ersPowerControllerCount = ersPowerControllerCount; }
    public float getTrackSPlineLength() { return trackSPlineLength; }
    public void setTrackSPlineLength(float trackSPlineLength) { this.trackSPlineLength = trackSPlineLength; }
    public String getTrackConfiguration() { return trackConfiguration; }
    public void setTrackConfiguration(String trackConfiguration) { this.trackConfiguration = trackConfiguration; }
    public float getErsMaxJ() { return ersMaxJ; }
    public void setErsMaxJ(float ersMaxJ) { this.ersMaxJ = ersMaxJ; }
    public boolean isIsTimedRace() { return isTimedRace; }
    public void setIsTimedRace(boolean isTimedRace) { this.isTimedRace = isTimedRace; }
    public boolean isHasExtraLap() { return hasExtraLap; }
    public void setHasExtraLap(boolean hasExtraLap) { this.hasExtraLap = hasExtraLap; }
    public String getCarSkin() { return carSkin; }
    public void setCarSkin(String carSkin) { this.carSkin = carSkin; }
    public int getReversedGridPositions() { return reversedGridPositions; }
    public void setReversedGridPositions(int reversedGridPositions) { this.reversedGridPositions = reversedGridPositions; }
    public int getPitWindowStart() { return pitWindowStart; }
    public void setPitWindowStart(int pitWindowStart) { this.pitWindowStart = pitWindowStart; }
    public int getPitWindowEnd() { return pitWindowEnd; }
    public void setPitWindowEnd(int pitWindowEnd) { this.pitWindowEnd = pitWindowEnd; }

    @Override
    public String toString() {
        return "StaticInfo{car=" + carModel + ", skin=" + carSkin + ", track=" + track
                + "/" + trackConfiguration + ", player=" + playerName + " " + playerSurname
                + ", cars=" + numCars + ", sectors=" + sectorCount + "}";
    }
}
