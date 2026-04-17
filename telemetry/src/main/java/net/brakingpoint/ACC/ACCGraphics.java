package net.brakingpoint.ACC;
public class ACCGraphics {
    public int packetId;           // 0
    public int status;             // 4 (0:Off, 1:Replay, 2:Live, 3:Pause)
    public int session;            // 8 (0:Prac, 1:Qual, 2:Race, 3:Hotlap)
    public int completedLaps;      // 12
    public int position;           // 16
    public int currentTime;        // 20 (ms)
    public int lastTime;           // 24 (ms)
    public int bestTime;           // 28 (ms)
    public float sessionTimeLeft;  // 32
    public float distanceTraversed;// 36 (meters)
    public float trackSpline;      // 40 (0.0 - 1.0)
    public int flag;               // 44 (0:None, 1:Green, 2:Yellow, 3:Blue, 4:Red)
    public int iCurrentTyreSet;    // 48
    public float fuelEstimatedLaps;// 52
    
    // Strings are 60 bytes each (30 UTF-16 characters)
    public String tyreCompound;      // 56
    public String lastTyreCompound;  // 116
    public String strategyTyreSet;   // 176
    
    public int penaltyTime;          // 236
    public int idealLineOn;          // 240
    public int isInPitLane;          // 244
    public float surfaceGrip;        // 248
    public int mandatoryPitDone;     // 252
    public float windSpeed;          // 256
    public float windDirection;      // 260
}
