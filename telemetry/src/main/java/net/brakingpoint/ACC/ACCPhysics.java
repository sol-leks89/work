package net.brakingpoint.ACC;

public class ACCPhysics {
    public int packetId;                // 0
    public int tickCount;               // 4
    public float gas;                   // 8
    public float brake;                 // 12
    public float fuel;                  // 16
    public int gear;                    // 20
    public int rpms;                    // 24
    public float steerAngle;            // 28
    public float speedKmh;              // 32
    public float[] velocity = new float[3];     // 36 (Local X, Y, Z)
    public float[] accG = new float[3];         // 48 (Lat, Vert, Long)
    public float[] wheelSlip = new float[4];    // 60 (FL, FR, RL, RR)
    public float[] wheelPres = new float[4];    // 76 (PSI)
    public float[] wheelSpeeds = new float[4];  // 92 (rad/s)
    public float[] tyreTemp = new float[4];     // 108 (Core Temp)
    public float[] brakeTemp = new float[4];    // 124 (Disc Temp)
    public float[] clutch = new float[4];       // 140
    public float[] tyreTempI = new float[4];    // 156 (Inner Surface)
    public float[] tyreTempM = new float[4];    // 172 (Middle Surface)
    public float[] tyreTempO = new float[4];    // 188 (Outer Surface)
    public float isAbsInAction;         // 204
    public float isTcInAction;          // 208
    public float isSstInAction;         // 212
    public float isEbdInAction;         // 216
    public float heading;               // 220
    public float pitch;                 // 224
    public float roll;                  // 228
    public float[] angularVelocity = new float[3]; // 232 (Pitch, Yaw, Roll)
    public float[] damage = new float[4];       // 244 (F, R, L, R)
    public int isEngineRunning;         // 260
    public float driveTrainSpeed;       // 264
    public float[] suspensionTravel = new float[4]; // 268 (Meters)
    public float[] wheelLoad = new float[4];    // 284 (Newtons)
    public float[] localAngularVel = new float[3]; // 300
}
