package net.brakingpoint.AC;
import java.io.*;
import java.net.*;
import java.sql.Timestamp;
import java.security.*;
import java.time.zone.*;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;


import net.brakingpoint.telemetryInterfaces.*;

public  class AssettoCorsaSMTelemetry  implements iTelemetry, ICoachFrame {
    private static final Logger logger = LogManager.getLogger(AssettoCorsaSMTelemetry.class);
    
    
    private static StaticInfo staticInfo;
    private static GraphicsInfo graFx;
    private static PhysicsInfo physicsInfo;
    
    private static double lapDistance = 0;
    private static double startLapDistance = 0;
    private static int lastLap = -1;
    private static boolean isNewLap = false;
    private static long lastCarOrdinal = -1;
    private static long lastTrackOrdinal = -1;
    private static float lastPosition = 0;
    private static boolean isNewFileIndicated = true;
    private static int lastPacketId = 0;
    private static int lastFilePacketId = 0;
    private static int samePacketCount = 0;
    private static AcFlagType lastFlag; 
    private static int lastSector = 0;
    private static int [] bestSectors = {9999999, 9999999, 9999999, 9999999};
    
    private final double G_TO_MS2 = 9.80665;
    
    private static int carOrdinal;
    private static int trackOrdinal;
    private static String fileName = "";
    
    public AssettoCorsaSMTelemetry(byte[] physics, byte[] graphics, byte[] stat) {
        staticInfo = null;
        staticInfo =  StaticInfo.fromBytes(stat);
        
        
        graFx = null;
        graFx = GraphicsInfo.fromBytes(graphics);
        
        physicsInfo = null;
        physicsInfo = PhysicsInfo.fromBytes(physics);

        // if its not a logged paccket, it doesnt matter what race and lap it is
        if (this.LogThisPacket()) {
            
            // is this a new race aka File?
            if (lastLap > graFx.getCompletedLaps() ||
                lastFilePacketId > physicsInfo.getPacketId()) {
                    isNewFileIndicated = true;
                    logger.info(String.format("New file lastLap %d currentLap %d lastPacket %d currentPacket %d", lastLap, graFx.getCompletedLaps(), lastFilePacketId, physicsInfo.getPacketId()));
                    
                    lapDistance = 0;
                    startLapDistance = 0;
                    isNewLap = false;
                    lastCarOrdinal = -1;
                    lastTrackOrdinal = -1;
                    lastPosition = 0;
                    lastFilePacketId = 0;
                    samePacketCount = 0;
                    
                    lastSector = 0;
                    Arrays.fill(bestSectors, 9999999);
                    
                }
            else {
                isNewFileIndicated = false;
            }
            lastFilePacketId = physicsInfo.getPacketId();        
            
            // look for new lap
            if (lastLap != graFx.getCompletedLaps()  ||
                isNewFileIndicated) {
                    isNewLap = true;
                    logger.info(String.format("New lap %d, lastLap %d newFile %s", graFx.getCompletedLaps(), lastLap, isNewFileIndicated ? "true" : "false"));
                    String sectorLog = "";
                    for (int i = 0; i < bestSectors.length; i++) {
                        sectorLog += String.format("\n\tSector: %d %7.3f", i, (float)((float)bestSectors[i]/1000));
                    }
                    logger.info(sectorLog);
                    startLapDistance = graFx.getDistanceTraveled();
                    lastLap = graFx.getCompletedLaps();
                }
            else  {
                isNewLap = false;
            }
            lapDistance = graFx.getNormalizedCarPosition() * staticInfo.getTrackSPlineLength();
            lastPosition = graFx.getNormalizedCarPosition();
            
            try {
                carOrdinal = hash7(String.format("%s", staticInfo.getCarModel()));
                trackOrdinal = hash7(String.format("%s %s", staticInfo.getTrack(), staticInfo.getTrackConfiguration()));
            } 
            catch (Exception e) {
                logger.error("Failed to convert ordinals");
            }
        }
    }
    /**
     * Checks if the packet contains valid data that should be logged.
     * Used by the server to filter out idle or invalid telemetry.
     */
    public boolean LogThisPacket() {
        boolean retCd = false;
        if (lastPacketId == physicsInfo. getPacketId()) {
            samePacketCount++;
        }
        else {
            samePacketCount = 0;
        }
        lastPacketId = physicsInfo. getPacketId();
        
        retCd = 
        ((samePacketCount < 3) && 
            graFx.getStatus() == AcStatus.AC_LIVE  && 
            (graFx.getSession() != AcSessionType.AC_RACE || graFx.getNumberOfLaps() != graFx.getCompletedLaps())
        );
        return retCd;
    }
    
    /**
     * Determines if the current telemetry state requires a new file to be opened.
     * Likely checks if the CarOrdinal or TrackOrdinal has changed since the last packet.
     */
    public boolean IsNewFile() {
         boolean retCd = false;
        
        if (carOrdinal != lastCarOrdinal ||
            trackOrdinal != lastTrackOrdinal ||
            isNewFileIndicated ) {
                lastCarOrdinal = carOrdinal;
                lastTrackOrdinal = trackOrdinal;
                retCd = true;
            }
        
        return retCd;
        
    }
    
    /**
     * Generates a unique filename for the telemetry session.
     * Based on CarOrdinal, PerformanceIndex, and TrackOrdinal.
     */
    public String CreateFileName() {
        String retString = String.format("AC-%d-%d-%s.txt", trackOrdinal, carOrdinal, new Timestamp(System.currentTimeMillis()).toString());
        retString = retString.replace(":", ".");
        retString = retString.replace(" ", "_"); 
        
        fileName = retString;
        return retString;
    }
    
    /**
     * Returns the CSV header or the first line required for the telemetry file.
     */
    public String BuildFirstLine() {
        String firstLine = "";
        
        firstLine += "Packet\t";
        firstLine += "Lap\t";
        firstLine += "curremtLapTime\t";
        firstLine += "percentLapComplete\t";
        
        firstLine +=             "lapDistance\t";
        firstLine += "speed\t";
        firstLine += "velocityX\t";
        firstLine += "velocityY\t";
        firstLine += "velocityZ\t";
        firstLine += "accelerationX\t";
        firstLine += "accelerationY\t";
        firstLine += "accelerationZ\t";
        firstLine += "heading-yaw\t";
        firstLine += "brake\t";
        firstLine += "accel\t";
        
        firstLine += "RPM\t";
        
        
        firstLine += "Steer\t";
        firstLine += "Gear\t";
        
        firstLine += "SuspensionTravelFrontLeft\t";
        firstLine += "SuspensionTravelFrontRight\t";
        firstLine += "SuspensionTravelRearLeft\t";
        firstLine += "SuspensionTravelRearRight\t";
        
        firstLine += "WheelLoadFL\t";
        firstLine += "WheelLoadFR\t";
        firstLine += "WheelLoadRL\t";
        firstLine += "WheelLoadRR\t";
        
        firstLine += "RideHeight-F\t";
        firstLine += "RideHeight-R\t";
        
        firstLine += "LocalVelocityX\t";
        firstLine += "LocalVelocityY\t";
        firstLine += "LocalVelocityZ\t";
        
        firstLine += "WheelSpeedFL\t";
        firstLine += "WheelSpeedFR\t";
        firstLine += "WheelSpeedRL\t";
        firstLine += "WheelSpeedRR\t";
        
        firstLine += "WheelSlipFL\t";
        firstLine += "WheelSlipFR\t";
        firstLine += "WheelSlipRL\t";
        firstLine += "WheelSlipRR\t";
        
        firstLine += "Pitch\t";
        firstLine += "Roll\t";
        firstLine += "LocalAngularVelocityX\t";
        firstLine += "LocalAngularVelocityY\t";
        firstLine += "LocalAngularVelocityZ\t";
        
        firstLine += "positionX\t";
        firstLine += "positionY\t";
        firstLine += "positionZ\t";
        
        firstLine += "ACStatus\t";
        firstLine += "ACSessionType\t";
        
        
        
        
        /* statImfo */
        
//      firstLine += "String smVersion\t";
//      firstLine += "String acVersion\t";
//      firstLine += "int numberOfSessions\t";
//      firstLine += "int numCars\t";
        firstLine += "String carModel\t";
        firstLine += "String track\t";
//      firstLine += "String playerName\t";
//      firstLine += "String playerSurname\t";
//      firstLine += "String playerNick\t";
//      firstLine += "int sectorCount\t";
//      firstLine += "float maxTorque\t";
//      firstLine += "float maxPower\t";
        firstLine += "int maxRpm\t";
//      firstLine += "float maxFuel\t";
        firstLine += "float suspensionMaxTravelFL\t";
        firstLine += "float suspensionMaxTravelFR\t";
        firstLine += "float suspensionMaxTravelRL\t";
        firstLine += "float suspensionMaxTravelRR\t";
//      firstLine += "float tyreRadiusFL\t";
//      firstLine += "float tyreRadiusFR\t";
//      firstLine += "float tyreRadiusRL\t";
//      firstLine += "float tyreRadiusRR\t";
//      firstLine += "float maxTurboBoost\t";
//      firstLine += "boolean penaltiesEnabled\t";
//      firstLine += "float aidFuelRate\t";
//      firstLine += "float aidTireRate\t";
//      firstLine += "float aidMechanicalDamage\t";
//      firstLine += "boolean aidAllowTyreBlankets\t";
        firstLine += "float aidStability\t";
        firstLine += "boolean aidAutoClutch\t";
        firstLine += "boolean aidAutoBlip\t";
//      firstLine += "boolean hasDRS\t";
//      firstLine += "boolean hasERS\t";
//      firstLine += "boolean hasKERS\t";
//      firstLine += "float kersMaxJoules\t";
//      firstLine += "int engineBrakeSettingsCount\t";
//      firstLine += "int ersPowerControllerCount\t";
        firstLine += "float trackSPlineLength\t";
        firstLine += "String trackConfiguration\t";
//      firstLine += "float ersMaxJ\t";
//      firstLine += "boolean isTimedRace\t";
//      firstLine += "boolean hasExtraLap\t";
//      firstLine += "String carSkin\t";
//      firstLine += "int reversedGridPositions\t";
//      firstLine += "int pitWindowStart\t";
//      firstLine += "int pitWindowEnd\t";
        
        firstLine += "carOrdinal\t";
        firstLine += "trackOrdinal\t";
        firstLine += "fileName\t";
        
        
        
        
        
        firstLine += "\n";

        
        return firstLine;
    }
    
    
     /* 
    *  Formats the current telemetry object into a string for the data log.
     * @param buf The current forzaDash instance containing telemetry data.
     */
    public String BuildDataLine() {
        String dataLine = "";
        
        dataLine += String.format("%d\t", physicsInfo. getPacketId());
        dataLine += String.format("%d\t", graFx.getCompletedLaps());
        dataLine += String.format("%d\t", graFx.getCurrentTimeMs());
        dataLine += String.format("%5.3f\t", graFx.getNormalizedCarPosition());
        
        dataLine += String.format("%7.3f\t", this.lapDistance);
        dataLine += String.format("%7.3f\t", (float) (physicsInfo.getSpeedKmh() / 3.6));
        dataLine += String.format("%7.3f\t", physicsInfo.getVelocity()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getVelocity()[1]);
        dataLine += String.format("%7.3f\t", physicsInfo.getVelocity()[2]);
        dataLine += String.format("%7.3f\t", physicsInfo.getAccG()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getAccG()[1]);
        dataLine += String.format("%7.3f\t", physicsInfo.getAccG()[2]);
        dataLine += String.format("%7.3f\t", physicsInfo.getHeading());
        dataLine += String.format("%7.0f\t", physicsInfo.getBrake() * 255);
        dataLine += String.format("%7.0f\t", physicsInfo.getGas() * 255);
        
        dataLine += String.format("%d\t", physicsInfo.getRpms());
        
        dataLine += String.format("%7.3f\t", physicsInfo.getSteerAngle());
        dataLine += String.format("%d\t", physicsInfo.getGear());
        
        dataLine += String.format("%7.3f\t", physicsInfo.getSuspensionTravel()[0] );
        dataLine += String.format("%7.3f\t", physicsInfo.getSuspensionTravel()[1] );
        dataLine += String.format("%7.3f\t", physicsInfo.getSuspensionTravel()[2] );
        dataLine += String.format("%7.3f\t", physicsInfo.getSuspensionTravel()[3] );
        
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelLoad()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelLoad()[1]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelLoad()[2]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelLoad()[3]);
        
        dataLine += String.format("%7.3f\t", physicsInfo.getRideHeight()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getRideHeight()[1]);
        
        dataLine += String.format("%7.3f\t", physicsInfo.getLocalVelocity()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getLocalVelocity()[1]);
        dataLine += String.format("%7.3f\t", physicsInfo.getLocalVelocity()[2]);
        
        // wheel angular speeds
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelAngularSpeed()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelAngularSpeed()[1]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelAngularSpeed()[2]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelAngularSpeed()[3]);
        
        // wheel slip values
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelSlip()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelSlip()[1]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelSlip()[2]);
        dataLine += String.format("%7.3f\t", physicsInfo.getWheelSlip()[3]);
        
        
        dataLine += String.format("%7.3f\t", physicsInfo.getPitch());
        dataLine += String.format("%7.3f\t", physicsInfo.getRoll());
        dataLine += String.format("%7.3f\t", physicsInfo.getLocalAngularVelocity()[0]);
        dataLine += String.format("%7.3f\t", physicsInfo.getLocalAngularVelocity()[1]);
        dataLine += String.format("%7.3f\t", physicsInfo.getLocalAngularVelocity()[2]);
        
        dataLine += String.format("%7.3f\t", graFx.getCarCoordinates()[0]);
        dataLine += String.format("%7.3f\t", graFx.getCarCoordinates()[1]);
        dataLine += String.format("%7.3f\t", graFx.getCarCoordinates()[2]);
        
        
            
        dataLine += String.format("%2d\t", graFx.getStatus().getValue());
        dataLine += String.format("%2d\t", graFx.getSession().getValue());
        
        
        
        
        /* stat */
//      dataLine += String.format("%s\t", staticInfo.getSmVersion());
//      dataLine += String.format("%s\t", staticInfo.getAcVersion());
//      dataLine += String.format("%d\t", staticInfo.getNumberOfSessions());
//      dataLine += String.format("%d\t", staticInfo.getNumCars());
        dataLine += String.format("%s\t", staticInfo.getCarModel());
        dataLine += String.format("%s\t", staticInfo.getTrack());
//      dataLine += String.format("%s\t", staticInfo.getPlayerName());
//      dataLine += String.format("%s\t", staticInfo.getPlayerSurname());
//      dataLine += String.format("%s\t", staticInfo.getPlayerNick());
//      dataLine += String.format("%d\t", staticInfo.getSectorCount());
//      dataLine += String.format("%7.3f\t", staticInfo.getMaxTorque());
//      dataLine += String.format("%7.3f\t", staticInfo.getMaxPower());
        dataLine += String.format("%d\t", staticInfo.getMaxRpm());
//      dataLine += String.format("%7.3f\t", staticInfo.getMaxFuel());
        dataLine += String.format("%7.3f\t", staticInfo.getSuspensionMaxTravel()[0]);
        dataLine += String.format("%7.3f\t", staticInfo.getSuspensionMaxTravel()[1]);
        dataLine += String.format("%7.3f\t", staticInfo.getSuspensionMaxTravel()[3]);
        dataLine += String.format("%7.3f\t", staticInfo.getSuspensionMaxTravel()[3]);
//      dataLine += String.format("%7.3f\t", staticInfo.getTyreRadius()[0]);
//      dataLine += String.format("%7.3f\t", staticInfo.getTyreRadius()[1]);
//      dataLine += String.format("%7.3f\t", staticInfo.getTyreRadius()[2]);
//      dataLine += String.format("%7.3f\t", staticInfo.getTyreRadius()[3]);
//      dataLine += String.format("%7.3f\t", staticInfo.getMaxTurboBoost());
//      dataLine += String.format("%s\t", staticInfo.isPenaltiesEnabled());
//      dataLine += String.format("%7.3f\t", staticInfo.getAidFuelRate());
//      dataLine += String.format("%7.3f\t", staticInfo.getAidTireRate());
//      dataLine += String.format("%7.3f\t", staticInfo.getAidMechanicalDamage());
//      dataLine += String.format("%s\t", staticInfo.isAidAllowTyreBlankets());
        dataLine += String.format("%7.3f\t", staticInfo.getAidStability());
        dataLine += String.format("%s\t", staticInfo.isAidAutoClutch());
        dataLine += String.format("%s\t", staticInfo.isAidAutoBlip());
//      dataLine += String.format("%s\t", staticInfo.isHasDRS());
//      dataLine += String.format("%s\t", staticInfo.isHasERS());
//      dataLine += String.format("%s\t", staticInfo.isHasKERS());
//      dataLine += String.format("%7.3f\t", staticInfo.getKersMaxJoules());
//      dataLine += String.format("%d\t", staticInfo.getEngineBrakeSettingsCount());
//      dataLine += String.format("%d\t", staticInfo.getErsPowerControllerCount());
        dataLine += String.format("%7.3f\t", staticInfo.getTrackSPlineLength());
        dataLine += String.format("%s\t", staticInfo.getTrackConfiguration());
//      dataLine += String.format("%7.3f\t", staticInfo.getErsMaxJ());
//      dataLine += String.format("%s\t", staticInfo.isIsTimedRace());
//      dataLine += String.format("%s\t", staticInfo.isHasExtraLap());
//      dataLine += String.format("%s\t", staticInfo.getCarSkin());
//      dataLine += String.format("%d\t", staticInfo.getReversedGridPositions());
//      dataLine += String.format("%d\t", staticInfo.getPitWindowStart());
//      dataLine += String.format("%d\t", staticInfo.getPitWindowEnd());
        
        dataLine += String.format("%d\t", carOrdinal);
        dataLine += String.format("%d\t", trackOrdinal);
        dataLine += String.format("%s\t", fileName);
        
        
        dataLine += "\n";
        
        return dataLine;
    }
    
    public int getBufSize() {
        return 0;
    }
    
    public TelemetrySnapshot getTelemetrySnapshot() {
        /*        
        double distance,
        float speed,
        float vX, 
        float vZ,
        float gLat,
        float gLong,
        float yawRate, 
        float brake,
        float throttle
    
        */
    /*    TelemetrySnapshot ts = new TelemetrySnapshot(
            this.lapDistance,
            (float) (physicsInfo.getSpeedKmh() / 3.6),
            physicsInfo.getLocalAngularVelocity()[0],
            physicsInfo.getLocalAngularVelocity()[2],
            physicsInfo.getAccG()[0] * (float) G_TO_MS2,
            physicsInfo.getAccG()[2] * (float) G_TO_MS2,
            physicsInfo.getHeading(),
            physicsInfo.getBrake(),
            physicsInfo.getGas()     */
        
            /*
            double distance,
            float speed,
            float vX,        // car-frame lateral velocity
            float vZ,        // car-frame longitudinal velocity
            float gLat,
            float gLong,
            float yawRate,   // currently carries heading
            float brake,
            float throttle
            */
            
            // Rotate world-frame velocity into the car frame using heading (radians)
            float[] v = physicsInfo.getVelocity();
            double h  = physicsInfo.getHeading();
            
            float localX = (float) ( v[0] * Math.cos(h) + v[2] * Math.sin(h));  // lateral
            float localZ = (float) (-v[0] * Math.sin(h) + v[2] * Math.cos(h));  // longitudinal
            
            TelemetrySnapshot ts = new TelemetrySnapshot(
                this.lapDistance,
                (float) (physicsInfo.getSpeedKmh() / 3.6),
                localX,
                localZ,
                physicsInfo.getAccG()[0] * (float) G_TO_MS2,
                physicsInfo.getAccG()[2] * (float) G_TO_MS2,
                physicsInfo.getHeading(),
                physicsInfo.getBrake(),
                physicsInfo.getGas()
            );
            
        
        return ts;
    }
    public int getCarOrdinal() {
        return carOrdinal;
    }
    public int getTrackOrdinal() {
        return trackOrdinal;
    }
    public String getLapBoard() {
        String pitBoard = new String("");
        
         
        if (lastFlag == AcFlagType.AC_PENALTY_FLAG) {
            if (graFx.getFlag() == AcFlagType.AC_NO_FLAG) {
                pitBoard = "Penalty served. Go!";
            }
        }
        lastFlag = graFx.getFlag();
        
        if (lastSector != graFx.getCurrentSectorIndex()) {
            if (bestSectors[lastSector] > graFx.getLastSectorTime()) {
                bestSectors[lastSector] = graFx.getLastSectorTime();
                pitBoard += String.format("Purple sector %d.", lastSector);
                logger.info(String.format("Purple sector %d.", lastSector));
            }
            lastSector = graFx.getCurrentSectorIndex();
        }
        
        
        if (isNewLap) {
            pitBoard += String.format("Lap: %d P%d  %7.2f %s ",
                graFx.getCompletedLaps(), // lap
                graFx.getPosition(), // position
                (float) graFx.getLastTimeMs() / 1000, // last lap time
                (graFx.getBestTimeMs() == graFx.getLastTimeMs() ? "green" : String.format(" %5.2f", (float)(graFx.getLastTimeMs() - graFx.getBestTimeMs()/1000))) // best lap (green)  or not
            );
            
        }
        
        return pitBoard;
    }
    
    
    public static int hash7(String s) {
        if (s == null || s.isEmpty() || s.length() > 512) {
            throw new IllegalArgumentException("String must be 1-512 characters");
        }
        try {
            byte[] d = MessageDigest.getInstance("SHA-256")
                    .digest(s.getBytes(StandardCharsets.UTF_8));
            long v = 0;
            for (int i = 0; i < 8; i++) {
                v = (v << 8) | (d[i] & 0xFF);
            }
            // Map to 1,000,000 .. 9,999,999 so it is always exactly 7 digits
            return (int) (1_000_000L + Math.floorMod(v, 9_000_000L));
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e); // SHA-256 is guaranteed on every JVM
        }
    }
    
    
}