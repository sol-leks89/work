package net.brakingpoint.AC;

import java.nio.ByteBuffer;
import java.nio.ByteOrder;

/**
 * Assetto Corsa shared-memory 'physics' block (the C# Physics struct), 580 bytes.
 *
 * Layout: little-endian, every field 4-byte aligned, so no padding is needed.
 * Flag fields that were ints in the C# struct are exposed as booleans.
 * Per-tyre arrays are ordered front-left, front-right, rear-left, rear-right.
 *
 * Parse with: PhysicsInfo.fromBytes(mapping.read(PhysicsInfo.SIZE))
 */
public class PhysicsInfo {

    /** Size of the block in bytes. */
    public static final int SIZE = 580;

    /** Update counter; changes whenever AC refreshes this block. */
    private int packetId;
    /** Throttle input, 0..1. */
    private float gas;
    /** Brake input, 0..1. */
    private float brake;
    /** Fuel in the tank. */
    private float fuel;
    /** Gear (normally 0 = reverse, 1 = neutral, 2 = first). */
    private int gear;
    /** Engine RPM. */
    private int rpms;
    /** Steering angle, as reported by AC. */
    private float steerAngle;
    /** Speed in km/h. */
    private float speedKmh;
    /** World-space velocity vector (x, y, z). */
    private float[] velocity;
    /** Acceleration in G (x, y, z). */
    private float[] accG;
    /** Wheel slip per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] wheelSlip;
    /** Load per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] wheelLoad;
    /** Tyre pressure per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] wheelsPressure;
    /** Wheel angular speed per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] wheelAngularSpeed;
    /** Tyre wear per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] tyreWear;
    /** Tyre dirt level per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] tyreDirtyLevel;
    /** Tyre core temperature per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] tyreCoreTemperature;
    /** Camber per tyre in radians. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] camberRad;
    /** Suspension travel per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] suspensionTravel;
    /** DRS state, as reported by AC. */
    private float drs;
    /** Traction control state, as reported by AC. */
    private float tc;
    /** Car heading (yaw angle), in radians. */
    private float heading;
    /** Car pitch, in radians. */
    private float pitch;
    /** Car roll, in radians. */
    private float roll;
    /** Centre-of-gravity height. */
    private float cgHeight;
    /** Damage values for 5 car zones. */
    private float[] carDamage;
    /** Number of tyres outside the track limits. */
    private int numberOfTyresOut;
    /** Pit limiter is on. */
    private boolean pitLimiterOn;
    /** ABS state, as reported by AC. */
    private float abs;
    /** KERS charge. */
    private float kersCharge;
    /** KERS input. */
    private float kersInput;
    /** Auto shifter is on. */
    private boolean autoShifterOn;
    /** Ride height (front, rear). */
    private float[] rideHeight;
    /** Turbo boost (since AC 1.5). */
    private float turboBoost;
    /** Ballast. */
    private float ballast;
    /** Air density. */
    private float airDensity;
    /** Air temperature (since AC 1.6). */
    private float airTemp;
    /** Road temperature. */
    private float roadTemp;
    /** Angular velocity of the car in its local frame (x, y, z). Which component is yaw should be confirmed against a recording. */
    private float[] localAngularVelocity;
    /** Final force-feedback value. */
    private float finalFF;
    /** Performance meter (since AC 1.7). */
    private float performanceMeter;
    /** Engine-brake setting. */
    private int engineBrake;
    /** ERS recovery level. */
    private int ersRecoveryLevel;
    /** ERS power level. */
    private int ersPowerLevel;
    /** ERS heat-charging setting. */
    private int ersHeatCharging;
    /** ERS is charging (C# ErsisCharging). */
    private boolean ersIsCharging;
    /** Current KERS energy in kJ. */
    private float kersCurrentKJ;
    /** DRS is available. */
    private boolean drsAvailable;
    /** DRS is enabled. */
    private boolean drsEnabled;
    /** Brake temperature per wheel. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] brakeTemp;
    /** Clutch input (since AC 1.10). */
    private float clutch;
    /** Tyre inner temperature per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] tyreTempI;
    /** Tyre middle temperature per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] tyreTempM;
    /** Tyre outer temperature per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private float[] tyreTempO;
    /** Car is AI-controlled (since AC 1.10.2). */
    private boolean isAIControlled;
    /** Tyre contact point per tyre (since AC 1.11). Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private Coordinates[] tyreContactPoint;
    /** Tyre contact normal per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private Coordinates[] tyreContactNormal;
    /** Tyre contact heading per tyre. Index 0-3 = front-left, front-right, rear-left, rear-right. */
    private Coordinates[] tyreContactHeading;
    /** Brake bias. */
    private float brakeBias;
    /** Velocity of the car in its local frame (x, y, z). */
    private float[] localVelocity;

    public PhysicsInfo() { }

    public static PhysicsInfo fromBytes(byte[] data) {
        return fromBytes(data, 0, data.length);
    }

    public static PhysicsInfo fromBytes(byte[] data, int offset, int length) {
        if (length < SIZE) {
            throw new IllegalArgumentException("Need " + SIZE + " bytes, got " + length);
        }
        ByteBuffer b = ByteBuffer.wrap(data, offset, length).order(ByteOrder.LITTLE_ENDIAN);
        PhysicsInfo r = new PhysicsInfo();
        r.packetId = b.getInt();
        r.gas = b.getFloat();
        r.brake = b.getFloat();
        r.fuel = b.getFloat();
        r.gear = b.getInt();
        r.rpms = b.getInt();
        r.steerAngle = b.getFloat();
        r.speedKmh = b.getFloat();
        r.velocity = readFloats(b, 3);
        r.accG = readFloats(b, 3);
        r.wheelSlip = readFloats(b, 4);
        r.wheelLoad = readFloats(b, 4);
        r.wheelsPressure = readFloats(b, 4);
        r.wheelAngularSpeed = readFloats(b, 4);
        r.tyreWear = readFloats(b, 4);
        r.tyreDirtyLevel = readFloats(b, 4);
        r.tyreCoreTemperature = readFloats(b, 4);
        r.camberRad = readFloats(b, 4);
        r.suspensionTravel = readFloats(b, 4);
        r.drs = b.getFloat();
        r.tc = b.getFloat();
        r.heading = b.getFloat();
        r.pitch = b.getFloat();
        r.roll = b.getFloat();
        r.cgHeight = b.getFloat();
        r.carDamage = readFloats(b, 5);
        r.numberOfTyresOut = b.getInt();
        r.pitLimiterOn = b.getInt() != 0;
        r.abs = b.getFloat();
        r.kersCharge = b.getFloat();
        r.kersInput = b.getFloat();
        r.autoShifterOn = b.getInt() != 0;
        r.rideHeight = readFloats(b, 2);
        r.turboBoost = b.getFloat();
        r.ballast = b.getFloat();
        r.airDensity = b.getFloat();
        r.airTemp = b.getFloat();
        r.roadTemp = b.getFloat();
        r.localAngularVelocity = readFloats(b, 3);
        r.finalFF = b.getFloat();
        r.performanceMeter = b.getFloat();
        r.engineBrake = b.getInt();
        r.ersRecoveryLevel = b.getInt();
        r.ersPowerLevel = b.getInt();
        r.ersHeatCharging = b.getInt();
        r.ersIsCharging = b.getInt() != 0;
        r.kersCurrentKJ = b.getFloat();
        r.drsAvailable = b.getInt() != 0;
        r.drsEnabled = b.getInt() != 0;
        r.brakeTemp = readFloats(b, 4);
        r.clutch = b.getFloat();
        r.tyreTempI = readFloats(b, 4);
        r.tyreTempM = readFloats(b, 4);
        r.tyreTempO = readFloats(b, 4);
        r.isAIControlled = b.getInt() != 0;
        r.tyreContactPoint = readCoordinates(b, 4);
        r.tyreContactNormal = readCoordinates(b, 4);
        r.tyreContactHeading = readCoordinates(b, 4);
        r.brakeBias = b.getFloat();
        r.localVelocity = readFloats(b, 3);
        return r;
    }

    private static float[] readFloats(ByteBuffer b, int n) {
        float[] a = new float[n];
        for (int i = 0; i < n; i++) a[i] = b.getFloat();
        return a;
    }

    private static Coordinates[] readCoordinates(ByteBuffer b, int n) {
        Coordinates[] a = new Coordinates[n];
        for (int i = 0; i < n; i++) a[i] = new Coordinates(b.getFloat(), b.getFloat(), b.getFloat());
        return a;
    }

    public int getPacketId() { return packetId; }
    public void setPacketId(int packetId) { this.packetId = packetId; }
    public float getGas() { return gas; }
    public void setGas(float gas) { this.gas = gas; }
    public float getBrake() { return brake; }
    public void setBrake(float brake) { this.brake = brake; }
    public float getFuel() { return fuel; }
    public void setFuel(float fuel) { this.fuel = fuel; }
    public int getGear() { return gear; }
    public void setGear(int gear) { this.gear = gear; }
    public int getRpms() { return rpms; }
    public void setRpms(int rpms) { this.rpms = rpms; }
    public float getSteerAngle() { return steerAngle; }
    public void setSteerAngle(float steerAngle) { this.steerAngle = steerAngle; }
    public float getSpeedKmh() { return speedKmh; }
    public void setSpeedKmh(float speedKmh) { this.speedKmh = speedKmh; }
    public float[] getVelocity() { return velocity; }
    public void setVelocity(float[] velocity) { this.velocity = velocity; }
    public float[] getAccG() { return accG; }
    public void setAccG(float[] accG) { this.accG = accG; }
    public float[] getWheelSlip() { return wheelSlip; }
    public void setWheelSlip(float[] wheelSlip) { this.wheelSlip = wheelSlip; }
    public float[] getWheelLoad() { return wheelLoad; }
    public void setWheelLoad(float[] wheelLoad) { this.wheelLoad = wheelLoad; }
    public float[] getWheelsPressure() { return wheelsPressure; }
    public void setWheelsPressure(float[] wheelsPressure) { this.wheelsPressure = wheelsPressure; }
    public float[] getWheelAngularSpeed() { return wheelAngularSpeed; }
    public void setWheelAngularSpeed(float[] wheelAngularSpeed) { this.wheelAngularSpeed = wheelAngularSpeed; }
    public float[] getTyreWear() { return tyreWear; }
    public void setTyreWear(float[] tyreWear) { this.tyreWear = tyreWear; }
    public float[] getTyreDirtyLevel() { return tyreDirtyLevel; }
    public void setTyreDirtyLevel(float[] tyreDirtyLevel) { this.tyreDirtyLevel = tyreDirtyLevel; }
    public float[] getTyreCoreTemperature() { return tyreCoreTemperature; }
    public void setTyreCoreTemperature(float[] tyreCoreTemperature) { this.tyreCoreTemperature = tyreCoreTemperature; }
    public float[] getCamberRad() { return camberRad; }
    public void setCamberRad(float[] camberRad) { this.camberRad = camberRad; }
    public float[] getSuspensionTravel() { return suspensionTravel; }
    public void setSuspensionTravel(float[] suspensionTravel) { this.suspensionTravel = suspensionTravel; }
    public float getDrs() { return drs; }
    public void setDrs(float drs) { this.drs = drs; }
    public float getTc() { return tc; }
    public void setTc(float tc) { this.tc = tc; }
    public float getHeading() { return heading; }
    public void setHeading(float heading) { this.heading = heading; }
    public float getPitch() { return pitch; }
    public void setPitch(float pitch) { this.pitch = pitch; }
    public float getRoll() { return roll; }
    public void setRoll(float roll) { this.roll = roll; }
    public float getCgHeight() { return cgHeight; }
    public void setCgHeight(float cgHeight) { this.cgHeight = cgHeight; }
    public float[] getCarDamage() { return carDamage; }
    public void setCarDamage(float[] carDamage) { this.carDamage = carDamage; }
    public int getNumberOfTyresOut() { return numberOfTyresOut; }
    public void setNumberOfTyresOut(int numberOfTyresOut) { this.numberOfTyresOut = numberOfTyresOut; }
    public boolean isPitLimiterOn() { return pitLimiterOn; }
    public void setPitLimiterOn(boolean pitLimiterOn) { this.pitLimiterOn = pitLimiterOn; }
    public float getAbs() { return abs; }
    public void setAbs(float abs) { this.abs = abs; }
    public float getKersCharge() { return kersCharge; }
    public void setKersCharge(float kersCharge) { this.kersCharge = kersCharge; }
    public float getKersInput() { return kersInput; }
    public void setKersInput(float kersInput) { this.kersInput = kersInput; }
    public boolean isAutoShifterOn() { return autoShifterOn; }
    public void setAutoShifterOn(boolean autoShifterOn) { this.autoShifterOn = autoShifterOn; }
    public float[] getRideHeight() { return rideHeight; }
    public void setRideHeight(float[] rideHeight) { this.rideHeight = rideHeight; }
    public float getTurboBoost() { return turboBoost; }
    public void setTurboBoost(float turboBoost) { this.turboBoost = turboBoost; }
    public float getBallast() { return ballast; }
    public void setBallast(float ballast) { this.ballast = ballast; }
    public float getAirDensity() { return airDensity; }
    public void setAirDensity(float airDensity) { this.airDensity = airDensity; }
    public float getAirTemp() { return airTemp; }
    public void setAirTemp(float airTemp) { this.airTemp = airTemp; }
    public float getRoadTemp() { return roadTemp; }
    public void setRoadTemp(float roadTemp) { this.roadTemp = roadTemp; }
    public float[] getLocalAngularVelocity() { return localAngularVelocity; }
    public void setLocalAngularVelocity(float[] localAngularVelocity) { this.localAngularVelocity = localAngularVelocity; }
    public float getFinalFF() { return finalFF; }
    public void setFinalFF(float finalFF) { this.finalFF = finalFF; }
    public float getPerformanceMeter() { return performanceMeter; }
    public void setPerformanceMeter(float performanceMeter) { this.performanceMeter = performanceMeter; }
    public int getEngineBrake() { return engineBrake; }
    public void setEngineBrake(int engineBrake) { this.engineBrake = engineBrake; }
    public int getErsRecoveryLevel() { return ersRecoveryLevel; }
    public void setErsRecoveryLevel(int ersRecoveryLevel) { this.ersRecoveryLevel = ersRecoveryLevel; }
    public int getErsPowerLevel() { return ersPowerLevel; }
    public void setErsPowerLevel(int ersPowerLevel) { this.ersPowerLevel = ersPowerLevel; }
    public int getErsHeatCharging() { return ersHeatCharging; }
    public void setErsHeatCharging(int ersHeatCharging) { this.ersHeatCharging = ersHeatCharging; }
    public boolean isErsIsCharging() { return ersIsCharging; }
    public void setErsIsCharging(boolean ersIsCharging) { this.ersIsCharging = ersIsCharging; }
    public float getKersCurrentKJ() { return kersCurrentKJ; }
    public void setKersCurrentKJ(float kersCurrentKJ) { this.kersCurrentKJ = kersCurrentKJ; }
    public boolean isDrsAvailable() { return drsAvailable; }
    public void setDrsAvailable(boolean drsAvailable) { this.drsAvailable = drsAvailable; }
    public boolean isDrsEnabled() { return drsEnabled; }
    public void setDrsEnabled(boolean drsEnabled) { this.drsEnabled = drsEnabled; }
    public float[] getBrakeTemp() { return brakeTemp; }
    public void setBrakeTemp(float[] brakeTemp) { this.brakeTemp = brakeTemp; }
    public float getClutch() { return clutch; }
    public void setClutch(float clutch) { this.clutch = clutch; }
    public float[] getTyreTempI() { return tyreTempI; }
    public void setTyreTempI(float[] tyreTempI) { this.tyreTempI = tyreTempI; }
    public float[] getTyreTempM() { return tyreTempM; }
    public void setTyreTempM(float[] tyreTempM) { this.tyreTempM = tyreTempM; }
    public float[] getTyreTempO() { return tyreTempO; }
    public void setTyreTempO(float[] tyreTempO) { this.tyreTempO = tyreTempO; }
    public boolean isIsAIControlled() { return isAIControlled; }
    public void setIsAIControlled(boolean isAIControlled) { this.isAIControlled = isAIControlled; }
    public Coordinates[] getTyreContactPoint() { return tyreContactPoint; }
    public void setTyreContactPoint(Coordinates[] tyreContactPoint) { this.tyreContactPoint = tyreContactPoint; }
    public Coordinates[] getTyreContactNormal() { return tyreContactNormal; }
    public void setTyreContactNormal(Coordinates[] tyreContactNormal) { this.tyreContactNormal = tyreContactNormal; }
    public Coordinates[] getTyreContactHeading() { return tyreContactHeading; }
    public void setTyreContactHeading(Coordinates[] tyreContactHeading) { this.tyreContactHeading = tyreContactHeading; }
    public float getBrakeBias() { return brakeBias; }
    public void setBrakeBias(float brakeBias) { this.brakeBias = brakeBias; }
    public float[] getLocalVelocity() { return localVelocity; }
    public void setLocalVelocity(float[] localVelocity) { this.localVelocity = localVelocity; }

    @Override
    public String toString() {
        return "PhysicsInfo{speedKmh=" + speedKmh + ", rpms=" + rpms + ", gear=" + gear
                + ", heading=" + heading + ", pitch=" + pitch + ", roll=" + roll + "}";
    }
}
