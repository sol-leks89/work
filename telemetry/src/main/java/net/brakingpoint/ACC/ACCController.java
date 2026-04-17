package net.brakingpoint.ACC;

import java.io.*;
import java.net.*;
import java.sql.Timestamp;
import java.security.*;
import java.time.zone.*;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;

import net.brakingpoint.telemetryInterfaces.*;




public class ACCController implements ICoachFrame {
	public static final int FL = 0;
	public static final int FR = 1;
	public static final int RL = 2;
	public static final int RR = 3;
	
	public static final int X = 0;
	public static final int Y = 1;
	public static final int Z = 2;
	
	public static final int INSIDE = 0;
	public static final int MIDDLE = 1;
	public static final int OUTSIDE = 2;
	
	private static ACCPhysics physics = null;
	private static ACCGraphics graphics =null;
	private static ACCStatic AStatic = null;
	private static int prevLap = 0;
	private static float startOfLap = 0;
	private static int carOrdinal = -1;
	private static int trackOrdinal = -1;
	

protected int bytearrayToInt(byte[] ba, int index) {
	int retVal = 0;
	int i;
	
	for (i=3; i >= 0;i--) {
		//System.out.println("i: " +i);
		retVal = (retVal << 8) + (ba[index + i] & 0xff);
	}
			//System.out.println(ba[index] + "\t" + ba[index+1] + "\t" + ba[index+2] + "\t" + ba[index + 3] );
	
	return retVal;
}
protected float bytearrayToFloat(byte[] ba, int index) {
	return (Float.intBitsToFloat(bytearrayToInt(ba, index)));
}
	
	
protected String bytearrayToString(ByteBuffer buffer, int offset, int byteLength) {
	byte[] stringBytes = new byte[byteLength];
	
	// 1. Position the buffer and read the specific segment
	buffer.position(offset);
	buffer.get(stringBytes);
	
	// 2. Decode using UTF-16LE
	String fullString = new String(stringBytes, StandardCharsets.UTF_16LE);
	
	// 3. Trim the null-terminator and any trailing whitespace
	// ACC strings are fixed-length, so "Monza" is actually "Monza\0\0\0..."
	int nullPos = fullString.indexOf('\0');
	if (nullPos != -1) {
		return fullString.substring(0, nullPos).trim();
	}
	
	return fullString.trim();
}
	
    public TelemetrySnapshot getTelemetrySnapshot() {
		TelemetrySnapshot retVal = null;
		
		if (graphics != null) {
			retVal = new TelemetrySnapshot(
				graphics.distanceTraversed - startOfLap,
				physics.speedKmh, // TODO: convert to meters to sec
				physics.velocity[0], 
				physics.velocity[2],
				physics.accG[0],
				physics.accG[2],
				0, //TODO: yawRate,
				physics.brake,
				physics.gas
			);
		
		}
		return (retVal);
	}
	public     boolean LogThisPacket() {
		boolean retCd = false;
		if (graphics != null) {
			retCd = (graphics.status == 2);
		}
		return retCd;
	}
	
	
	protected static int CreateHashFromString(String s) {
		if (s == null) return 0;
		
		// FNV-1a constants
		int offsetBasis = 0x811c9dc5;
		int prime = 0x01000193;
		
		int hash = offsetBasis;
		
		for (int i = 0; i < s.length(); i++) {
			// XOR the bottom 8 bits of the character
			hash ^= s.charAt(i);
			// Multiply by the FNV prime
			hash *= prime;
		}
		
		return hash;
	}
	
	
	public    int getCarOrdinal() {
	int retVal = -1;
		if (AStatic != null) {
			retVal = carOrdinal;
		}
		return retVal;
	}
    public int getTrackOrdinal() {
	int retVal = -1;
		if (AStatic != null) {
			retVal = trackOrdinal;
		}
	
		return retVal;
	}
	public ACCController(byte buf[]) {
		int packetType = bytearrayToInt(buf, 0);
		switch (packetType) {
		case 0:  // static
			AStatic = new ACCStatic();
			
			AStatic.packetId = packetType;        // Byte 0
			AStatic.numberOfSessions = bytearrayToInt(buf, 124);   // 124
			AStatic.numCars = bytearrayToInt(buf, 128);            // 128
			AStatic.carModel = bytearrayToString(ByteBuffer.wrap(buf), 132, 66);        // 132 (33 chars / 66 bytes)
			AStatic.track = bytearrayToString(ByteBuffer.wrap(buf), 198, 66);           // 198 (33 chars / 66 bytes)
			AStatic.playerName = bytearrayToString(ByteBuffer.wrap(buf), 264, 66);      // 264 (33 chars / 66 bytes)
			AStatic.playerSurname = bytearrayToString(ByteBuffer.wrap(buf), 330, 66);   // 330 (33 chars / 66 bytes)
			AStatic.playerNick = bytearrayToString(ByteBuffer.wrap(buf), 396, 66);      // 396 (33 chars / 66 bytes)
			AStatic.sectorCount = bytearrayToInt(buf, 462);        // 462
			AStatic.maxFuel = bytearrayToFloat(buf, 466);          // 466
			
			AStatic.tyreRadius[FL]  = bytearrayToFloat(buf, 470); // 470
			AStatic.tyreRadius[FR]  = bytearrayToFloat(buf, 474); // 470
			AStatic.tyreRadius[RL]  = bytearrayToFloat(buf, 478); // 470
			AStatic.tyreRadius[RR]  = bytearrayToFloat(buf, 482); // 470
			
			AStatic.maxRpm = bytearrayToFloat(buf, 486);           // 486
			AStatic.maxTurboBoost = bytearrayToFloat(buf, 490);    // 490
			AStatic.hasDRS = bytearrayToInt(buf, 494);             // 494
			AStatic.hasERS = bytearrayToInt(buf, 498);             // 498
			AStatic.hasKERS = bytearrayToInt(buf, 502);            // 502
			AStatic.ersMaxJ = bytearrayToInt(buf, 506);          // 506
			AStatic.engineBrakeSettings = bytearrayToInt(buf, 510);// 510
			AStatic.ersDriveSettings = bytearrayToInt(buf, 514);   // 514
			AStatic.aidSteer = bytearrayToFloat(buf, 518);         // 518
			AStatic.aidBrake = bytearrayToFloat(buf, 522);         // 522
			AStatic. aidStability = bytearrayToInt(buf, 526);       // 526
			AStatic.aidAutoClutch = bytearrayToInt(buf, 530);      // 530
			AStatic.aidAutoBlip = bytearrayToInt(buf, 534);        // 534
			
			carOrdinal = CreateHashFromString(AStatic.carModel);
			trackOrdinal = CreateHashFromString(AStatic.track);
			graphics = null;
			physics = null;
		
		break;
		/*case 1:
			graphics = new ACCGraphics(
				packetType,
				bytearrayToInt(buf, 4), // Int 4 (0=Off, 2=Live)
				bytearrayToInt(buf, 8), // Int 8 (0=Practice, 2=Race)
				bytearrayToInt(buf, 12), // Int 12
				bytearrayToInt(buf, 16), // Int 16
				bytearrayToInt(buf, 20), // Int 20 (ms)
				bytearrayToInt(buf, 24), // Int 24 (ms)
				bytearrayToInt(buf, 28), // Int 28 (ms)
				bytearrayToFloat(buf, 32), // Float 32
				bytearrayToFloat(buf, 36), // Float 36
				bytearrayToFloat(buf, 40), // Float 40 (0.0 to 1.0)
				bytearrayToInt(buf, 44), //public int flag;               // 44 (0:None, 1:Green, 2:Yellow, 3:Blue, 4:Red)
				bytearrayToInt(buf, 48), //public int iCurrentTyreSet;    // 48
				bytearrayToFloat(buf, 52) //public float fuelEstimatedLaps;// 52
				
				
			);
			physics = null;
			if (graphics.completedLaps > prevLap) {
			startOfLap = graphics.distanceTraversed;
			prevLap = graphics.completedLaps;
			}
		break; */
		/* case 2:
			float velocity[3];
			float accG[3];
			float wheelSlip[4];
			float wheelSpeeds[4];
			float tireTemp[4];
			
			    velocity,  // 32, 36, 40 (X, Y, Z)
accG[0] = byteArrayToFloat(buf, 44);
acc[1] = byteArrayToFloat(buf, 48);acc[2] = byteArrayToFloat(buf, 48);
acc[2] = byteArrayToFloat(buf, 52);] // 44, 48, 52 (Lat, Vert, Long)

wheelSlip[0] = byteArrayToFloat(buf, 56);
wheelSlip[1] = byteArrayToFloat(buf, 60);
wheelSlip[2] = byteArrayToFloat(buf, 64);
wheeelSlip[3] = byteArrayToFloat(buf, 68);  // 56, 60, 64, 68

wheelSpeeds[0] = byteArrayToFloat(buf, 88);
wheelSpeeds[1] = byteArrayToFloat(buf, 92);
wheelSpeeds[2] = byteArrayToFloat(buf, 96); 
wheelSpeeds[3] = byteArrayToFloat(buf,100);

			
tireTemp[0] = byteArrayToFloat(buf, 108);			
			
			physics = new AccPhysics(
			packetType,
			byteArrayToInt(buf, 4),))
			    byteArrayToFloat(buf, 8), // Float 4
byteArrayToFloat(buf, 12),// Float 12
byteArrayToFloat(buf, 16), Float 16
byteArrayToInt(buf, 20),// Int 16 (0=R, 1=N, 2=Gear1)
byteArrayToInt(buf, 24),// Int 20
    byteArrayToFloat(buf, 28),// Float 24
byteArrayToFloat(buf, 32),// Float 28
    velocity,  // 36, 36, 40 (X, Y, Z)
accG, // 44, 48, 52 (Lat, Vert, Long)
wheelSlip, // 56, 60, 64, 68
wheelSpeeds, // 88, 92, 96, 100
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
    

			);
			
		break; */
		}
	}
	public String getLapBoard() {
		return "";
	}
	
}