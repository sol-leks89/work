package net.brakingpoint.ACC;
public class ACCStatic {
    public int packetId;           // 0
    public String smVersion;       // 4  (30 chars / 60 bytes)
    public String acVersion;       // 64 (30 chars / 60 bytes)
    public int numberOfSessions;   // 124
    public int numCars;            // 128
    public String carModel;        // 132 (33 chars / 66 bytes)
    public String track;           // 198 (33 chars / 66 bytes)
    public String playerName;      // 264 (33 chars / 66 bytes)
    public String playerSurname;   // 330 (33 chars / 66 bytes)
    public String playerNick;      // 396 (33 chars / 66 bytes)
    public int sectorCount;        // 462
    public float maxFuel;          // 466
    public float[] tyreRadius = new float[4]; // 470
    public float maxRpm;           // 486
    public float maxTurboBoost;    // 490
    public int hasDRS;             // 494
    public int hasERS;             // 498
    public int hasKERS;            // 502
    public float ersMaxJ;          // 506
    public int engineBrakeSettings;// 510
    public int ersDriveSettings;   // 514
    public float aidSteer;         // 518
    public float aidBrake;         // 522
    public int aidStability;       // 526
    public int aidAutoClutch;      // 530
    public int aidAutoBlip;        // 534
}
