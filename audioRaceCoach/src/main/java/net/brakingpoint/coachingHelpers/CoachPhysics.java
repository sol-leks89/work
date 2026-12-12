package net.brakingpoint.coachingHelpers;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import net.brakingpoint.telemetryInterfaces.*;
import net.brakingpoint.trackInfo.BrakingZone;
import net.brakingpoint.audio.AudioMixer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.File;
import java.nio.file.Paths;
import java.util.List;
import java.util.Arrays;

public class CoachPhysics {
private static final Logger logger = LogManager.getLogger(CoachPhysics.class);
private final ObjectMapper mapper = new ObjectMapper();


private List<BrakingZone> trackMap;
private int nextZoneIndex = 0;      // The "Scout" for shouldChirp
private int scoringZoneIndex = 0;   // The "Clean-up" for physics scoring
private double distanceToNextApex = 0;
private static boolean startChirp = false;

private boolean lapSavePending = false;
private boolean logZoneStart = true;

private double lastTuningNoteDistance = -1000.0;

// Filtering Constants
private final int SUSTAINED_PACKET_THRESHOLD = 10;
private final float G_WINDOW_TOLERANCE = 0.06f;
private final float LAT_RESET_THRESHOLD = 0.5f; 
private final double IMPACT_G_JUMP_CUTOFF = 3.5; 
private final int APEX_WINDOW = 100;
private final int STRAIGHTAWAY = 300;

// Dynamic Accumulators
private int sustainedLongCount = 0;
private float pendingHighLong = 0.0f;

private int sustainedLatCount = 0;
private float pendingHighLat = 0.0f;
private float lapLatSum = 0.0f;
private int lapLatValidEvents = 0;

// Blending & Scoring State
private float lastBrakeBlendScore = 0.0f;
private float lastThrottleBlendScore = 0.0f;
private float entryGSumSum = 0.0f;
private int entrySampleCount = 0;
private float exitGSumSum = 0.0f;
private int exitSampleCount = 0;
private boolean isRecordingEntry = false;
private boolean isRecordingExit = false;

// Apex Speed Tracking
private double apexTargetSpeed = 0.0;
private double apexActualSpeed = 0.0;
private boolean apexSpeedCaptured = false;

private String sayCornerScore = "";

// Limits & Profile Data
private final double limitUnderDriven;
private final double limitOverDriven;
private final float limitBrakeThreshold;
private final double limitInstability;

private double refMaxLatG;
private double refMaxLongG;
private int trackOrdinal;
private int carOrdinal;

private float learnedMaxLongG;
private float learnedMaxLatG;

private final double G_TO_MS2 = 9.80665;
private final String PROFILE_DIR = "maps/profiles/";

// Musical Sonar Constants
private final double TARGET_PITCH = 440.0; 
private final double MAX_DISPARITY = 80.0; 

public CoachPhysics(int trackId, int carId, String masterMapPath, float brakeThreshold, double under, double over, double instability) {
    this.limitUnderDriven = under;
    this.limitOverDriven = over;
    this.limitInstability = instability;
    this.limitBrakeThreshold = brakeThreshold;
    this.trackOrdinal = trackId;
    this.carOrdinal = carId;

    new File(PROFILE_DIR).mkdirs();
    String profileName = String.format("profile_%d_%d.json", trackOrdinal, carOrdinal);
    File profileFile = new File(Paths.get(PROFILE_DIR, profileName).toString());

    if (profileFile.exists()) {
        loadMap(profileFile.getAbsolutePath());
    } else {
        loadMap(masterMapPath);
    }
}

private void loadMap(String path) {
    try {
        JsonNode root = mapper.readTree(new File(path));
        this.refMaxLatG = root.get("referenceMaxLatG").asDouble();
        this.refMaxLongG = root.get("referenceMaxLongG").asDouble();
        this.learnedMaxLatG = (float) refMaxLatG;
        this.learnedMaxLongG = (float) refMaxLongG;
        BrakingZone[] zones = mapper.readerFor(BrakingZone[].class).readValue(root.get("zones"));
        this.trackMap = Arrays.asList(zones);
    } catch (Exception e) {
        logger.error("Mapping Load Failed: {}", e.getMessage());
    }
}

public void updateGripLimits(TelemetrySnapshot snapshot) {
    float currentLongG = Math.abs(snapshot.gLong()) / (float)G_TO_MS2;
    float currentLatG = Math.abs(snapshot.gLat()) / (float)G_TO_MS2;
    double slipPct = calculateSlipPercentage(snapshot);

    // 1. BRAKING LOGIC
    // 20261016 bug fix -- prolonged brake hold with the car not moving will corrupt the braking values.
    if (snapshot.brake() > limitBrakeThreshold && currentLongG > 0.5) {
        sustainedLongCount++;
        pendingHighLong += currentLongG;
    }

    // 2. CORNERING LOGIC
    if (currentLatG < LAT_RESET_THRESHOLD) {
        sustainedLatCount = 0;
        pendingHighLat = 0.0f;
    }

    if (currentLatG > 0.7f && slipPct < limitOverDriven) {
        if (Math.abs(currentLatG - pendingHighLat) < G_WINDOW_TOLERANCE) {
            sustainedLatCount++;
        } else {
            pendingHighLat = currentLatG;
            sustainedLatCount = 0;
        }

        if (sustainedLatCount == SUSTAINED_PACKET_THRESHOLD) {
            if (pendingHighLat < learnedMaxLatG + IMPACT_G_JUMP_CUTOFF) {
                lapLatSum += pendingHighLat;
                lapLatValidEvents++;
            }
        }
    }

    // 3. BLENDING ANALYSIS
    processBlending(snapshot);
}

public void processBlending(TelemetrySnapshot snapshot) {
    if (trackMap == null || nextZoneIndex >= trackMap.size()) return;
    
    double currentLatG = Math.abs(snapshot.gLat()) / G_TO_MS2;
    double currentLongG = Math.abs(snapshot.gLong()) / G_TO_MS2;
    double gSum = Math.sqrt(Math.pow(currentLatG, 2) + Math.pow(currentLongG, 2));
    double efficiency = Math.min(gSum / learnedMaxLatG, 1.1);
    double slipPct = calculateSlipPercentage(snapshot);

    // if we are beyond the apex...
    BrakingZone priorZone = trackMap.get(scoringZoneIndex);
    if ((scoringZoneIndex != nextZoneIndex) 
        || (snapshot.distance() > priorZone.getLocationMeters() + APEX_WINDOW && scoringZoneIndex == trackMap.size()-1)) {
        BrakingZone curZone = trackMap.get(nextZoneIndex);
                    
        // if throttle is pinned and we are beyond the apex or we are within 50 meters of the next apex, finalize the scoring
        if ((snapshot.distance() > priorZone.getLocationMeters() + APEX_WINDOW && snapshot.throttle() > 0.9)  
            || snapshot.distance() > curZone.getLocationMeters() - APEX_WINDOW) {
            finalizeScores(trackMap.get(scoringZoneIndex).getId());
            scoringZoneIndex = nextZoneIndex;
            apexSpeedCaptured = false; // reset for next zone
        }
    }
    
    BrakingZone activeZone = trackMap.get(scoringZoneIndex);
    double apexDist = (double) activeZone.getLocationMeters();
    double currentDist = (double) snapshot.distance();

    // Capture apex speed: take the speed sample closest to the apex location
    double latMultiplier = (double) learnedMaxLatG / refMaxLatG;
    double adjApexSpeed  = activeZone.getApexSpeed() * Math.sqrt(latMultiplier);
    if (!apexSpeedCaptured && Math.abs(currentDist - apexDist) <= APEX_WINDOW) {
        // Continuously update until we pass the apex — last sample wins (closest post-apex)
        apexTargetSpeed = adjApexSpeed;
        apexActualSpeed = snapshot.speed();
        if (currentDist >= apexDist) {
            apexSpeedCaptured = true;
        }
    }
    
    if (currentDist < apexDist) {
        // ENTRY PHASE
        if (snapshot.brake() > limitBrakeThreshold || currentLatG > 0.4) {
            isRecordingEntry = true;
            double frameScore = (slipPct > limitOverDriven) ? efficiency * 0.5 : efficiency;
            entryGSumSum += (float) frameScore;
            entrySampleCount++;
        }
    } else {
        // EXIT PHASE
        isRecordingEntry = false; 
        if (snapshot.throttle() > 0.05 && snapshot.throttle() < 0.98) {
            isRecordingExit = true;
            double frameScore = (slipPct > limitOverDriven) ? efficiency * 0.4 : efficiency;
            exitGSumSum += (float) frameScore;
            exitSampleCount++;
        }
    }
}

private void finalizeScores(String zoneId) {
    lastBrakeBlendScore = (entrySampleCount > 5) ? (entryGSumSum / (float)entrySampleCount) * 100.0f : 0.0f;
    lastThrottleBlendScore = (exitSampleCount > 5) ? (exitGSumSum / (float)exitSampleCount) * 100.0f : 0.0f;

    // Determine apex speed guidance
    double speedDelta = apexActualSpeed - apexTargetSpeed;
    String apexGuidance;
    if (Math.abs(speedDelta) <= 1.0) {
        apexGuidance = "target";
    } else if (speedDelta < -1.0) {
        apexGuidance = "below target";
    } else {
        apexGuidance = "above target";
    }

    logger.info(String.format(
        "Zone %s | Entry: %.1f | Exit: %.1f | Apex Speed: %.1f (target %.1f) [%s]",
        zoneId,
        (double)lastBrakeBlendScore,
        (double)lastThrottleBlendScore,
        apexActualSpeed,
        apexTargetSpeed,
        apexGuidance));

    this.sayCornerScore = String.format("T%d Entry %.0f percent",
        scoringZoneIndex + 1,
        (double)lastBrakeBlendScore);
    
    if (lastThrottleBlendScore != 0) {
        this.sayCornerScore = String.format("%s Exit %.0f percent", 
            this.sayCornerScore,
            lastThrottleBlendScore);
    }

    this.sayCornerScore = String.format("%s apex %s", this.sayCornerScore, apexGuidance);
    
    entryGSumSum = 0.0f; entrySampleCount = 0;
    exitGSumSum = 0.0f; exitSampleCount = 0;
    isRecordingEntry = false;
    isRecordingExit = false;
}

public double calculateSlipPercentage(TelemetrySnapshot snapshot) {
    if (snapshot.speed() < 1.0f) return 0.0;
    // Approximation: Tan of the angle between longitudinal and lateral velocity
    // multiplied by 100 to convert to a percentage comparable to 6-10% limits.
    return Math.abs(Math.tan(Math.atan2(snapshot.vX(), snapshot.vZ()))) * 100.0;
}


public boolean shouldChirp(TelemetrySnapshot snapshot, float reactionTime) {
    
    // -----------------------------------------------------------------------
    // LAP RESET: triggers when distance wraps back near zero
    // -----------------------------------------------------------------------
    if (snapshot.distance() < 10.0) {
        if (lapSavePending) {
            nextZoneIndex    = 0;
            scoringZoneIndex = 0;  // keep in sync
            startChirp       = false;
            apexSpeedCaptured = false;
            
            if (sustainedLongCount > SUSTAINED_PACKET_THRESHOLD) {
                float lapLongAverage = pendingHighLong / (float) sustainedLongCount;
                learnedMaxLongG = (learnedMaxLongG * 0.3f) + (lapLongAverage * 0.7f);
                
            }
            
            if (lapLatValidEvents > 0) {
                float lapLatAverage = lapLatSum / (float) lapLatValidEvents;
                if (learnedMaxLatG < lapLatAverage)
                    learnedMaxLatG = (learnedMaxLatG * 0.6f) + (lapLatAverage * 0.4f);
            }
            
            sustainedLongCount = 0; pendingHighLong = 0.0f;
            lapLatSum = 0.0f;       lapLatValidEvents = 0;
            sustainedLatCount = 0;
            
            saveCurrentProfile();
            lapSavePending = false;
        }
    } else {
        lapSavePending = true;
    }
    
    if (trackMap == null || nextZoneIndex >= trackMap.size()) return false;
    
    // -----------------------------------------------------------------------
    // HARD ADVANCE: sweep forward past any zones the car has already cleared.
    // Catches zones missed when braking window was never entered —
    // e.g. T4 at 890.8m when car is full throttle from 858m,
    // or the entire T5 sweeper if approach speed never exceeded adjApexSpeed.
    // The while loop handles multiple consecutive missed zones in one packet.
    // -----------------------------------------------------------------------
    while (nextZoneIndex < trackMap.size()) {
        BrakingZone currentZone = trackMap.get(nextZoneIndex);
        if (snapshot.distance() > currentZone.getLocationMeters() + APEX_WINDOW) {
            logger.info("Zone {} auto-advanced at {:.1f}m (apex window missed)",
                currentZone.getId(), snapshot.distance());
            startChirp   = false;
            logZoneStart = true;
            apexSpeedCaptured = false;
            nextZoneIndex++;
        } else {
            break;
        }
    }
    
    // Guard after potential advance — may have run off end of zone list
    if (nextZoneIndex >= trackMap.size()) return false;
    
    // Re-fetch zone and recalculate after possible advance
    BrakingZone zone     = trackMap.get(nextZoneIndex);
    double latMultiplier = (double) learnedMaxLatG / refMaxLatG;
    double adjApexSpeed  = zone.getApexSpeed() * Math.sqrt(latMultiplier);
    
    distanceToNextApex = zone.getLocationMeters() - snapshot.distance();
    
    // -----------------------------------------------------------------------
    // NORMAL ZONE EXIT: car reached or is slow enough near the apex
    // -----------------------------------------------------------------------
    if (snapshot.distance() > zone.getLocationMeters()
            || snapshot.speed() <= adjApexSpeed + 1.0) {
        if (snapshot.distance() > zone.getLocationMeters() - 50.0) {
            logger.info(String.format("Turn %s finished at %7.1f meters",
                zone.getId(), snapshot.distance()));
            startChirp   = false;
            nextZoneIndex++;
            logZoneStart = true;
            apexSpeedCaptured = false;
            return false;
        }
    }
    
    // -----------------------------------------------------------------------
    // CHIRP TRIGGER: calculate braking distance and fire if past trigger point
    // -----------------------------------------------------------------------
    double localDecel    = (zone.getBaselineLongG() * learnedMaxLongG) * 9.80665;
    
    double brakingDist   = (Math.pow(snapshot.speed(), 2) - Math.pow(adjApexSpeed, 2))
                            / (2 * localDecel);
    double triggerPoint  = zone.getLocationMeters()
                            - (brakingDist + (snapshot.speed() * reactionTime));
    
    if (snapshot.distance() >= triggerPoint && logZoneStart) {
        logZoneStart = false;
    }
    
    if (snapshot.distance() >= triggerPoint && !startChirp) {
        startChirp = true;
        logger.info(String.format(
            "Turn %s chirp started at %7.1f m, speed %7.1f target speed %7.1f distance to apex %7.1f m LongG %7.3f",
            zone.getId(), snapshot.distance(), snapshot.speed(),
            adjApexSpeed, distanceToNextApex, localDecel));
    }
    
    return (snapshot.distance() >= triggerPoint);
}

public void prepareChirp(TelemetrySnapshot snapshot, AudioMixer mixer) {
    if (trackMap != null && nextZoneIndex < trackMap.size()) {
        BrakingZone zone = trackMap.get(nextZoneIndex);
        double latMultiplier = (double)learnedMaxLatG / refMaxLatG;
        double adjApexSpeed = zone.getApexSpeed() * Math.sqrt(latMultiplier);
        double speedDelta = snapshot.speed() - adjApexSpeed;
        if (speedDelta > 0) {
            double freq = TARGET_PITCH * Math.pow(2, (speedDelta / MAX_DISPARITY));
            mixer.setChirpFreq(freq);
        }
    }
}

public void saveCurrentProfile() {
    String fileName = String.format("profile_%d_%d.json", trackOrdinal, carOrdinal);
    File saveFile = new File(Paths.get(PROFILE_DIR, fileName).toString());
    try {
        ObjectNode root = mapper.createObjectNode();
        root.put("referenceCarOrdinal", this.carOrdinal);
        root.put("referenceTrackOrdinal", this.trackOrdinal);
        root.put("referenceMaxLatG", (double)this.learnedMaxLatG);
        root.put("referenceMaxLongG", (double)this.learnedMaxLongG);
        root.set("zones", mapper.valueToTree(this.trackMap));
        mapper.writerWithDefaultPrettyPrinter().writeValue(saveFile, root);
    } catch (Exception e) { logger.error("Save failed: {}", e.getMessage()); }
}

public float getUnderDrivenVolume(TelemetrySnapshot snapshot) {
    if (snapshot.throttle() > 0.95 || snapshot.speed() < 10.0f) return 0.0f;
    double slip = calculateSlipPercentage(snapshot);
    if (Math.abs(snapshot.gLat() / G_TO_MS2) < 0.5 || slip >= limitUnderDriven) return 0.0f;
    return (float) ((limitUnderDriven - slip) / limitUnderDriven);
}

public float getOverDrivenVolume(TelemetrySnapshot snapshot) {
    double slip = calculateSlipPercentage(snapshot);
    if (slip <= limitOverDriven) return 0.0f;
    if (slip >= limitInstability) return 1.0f;
    return (float) ((slip - limitOverDriven) / (limitInstability - limitOverDriven));
}

public float getLastBrakeBlendScore() { return lastBrakeBlendScore; }
public float getLastThrottleBlendScore() { return lastThrottleBlendScore; }

public void analyzeDrivingStyle(TelemetrySnapshot snapshot) {
    double slip = calculateSlipPercentage(snapshot);
    double currentDist = snapshot.distance();
    if (snapshot.throttle() > 0.95 && slip < (limitUnderDriven * 0.5) && Math.abs(snapshot.gLat() / G_TO_MS2) > 0.5) {
        if (Math.abs(currentDist - lastTuningNoteDistance) > 100.0) {
            lastTuningNoteDistance = currentDist;
        }
    }
}

public String getCornerScore() {
    String text = "";
    if (!sayCornerScore.equals("") && distanceToNextApex > STRAIGHTAWAY) {
        text = sayCornerScore;
        sayCornerScore = "";
    }
    return text;
}

}