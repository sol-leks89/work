package net.brakingpoint.speech;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;

/**

- TTSEngine handles platform detection and delegates speech synthesis
- to the appropriate native TTS backend.
- 
- Supported platforms:
- Mac     -> say (built-in)
- Windows -> PowerShell System.Speech
- Linux   -> espeak-ng (sudo apt install espeak-ng)
- 
- Optional higher-quality Pi voice:
- sudo apt install espeak-ng mbrola mbrola-en1
- Then set useMbrola = true in constructor.
  */
  public class TTSEngine {

private static final Logger logger = LogManager.getLogger(TTSEngine.class);

public enum Platform { MAC, WINDOWS, LINUX }

private final Platform platform;
private final int speechRate;
private final boolean useMbrola;

/**
 * @param speechRate  Words per minute. Mac default ~175, espeak ~160
 * @param useMbrola   Linux only: use mbrola mb-en1 voice for better quality
 */
public TTSEngine(int speechRate, boolean useMbrola) {
    this.speechRate = speechRate;
    this.useMbrola  = useMbrola;
    this.platform   = detectPlatform();
    logger.info("TTSEngine initialized on platform: {}", platform);
}

public TTSEngine() {
    this(240, false);
}

// -------------------------------------------------------------------------
// Public API
// -------------------------------------------------------------------------

/**
 * Speak the given text synchronously. This blocks until the OS process
 * finishes. Always call from a dedicated speech thread.
 */
public void speak(String text) {
    if (text == null || text.isBlank()) return;
    try {
        ProcessBuilder pb = buildProcess(sanitize(text));
        pb.redirectErrorStream(true);
        Process proc = pb.start();
        int exit = proc.waitFor();
        if (exit != 0) {
            logger.warn("TTS process exited with code {}", exit);
        }
    } catch (IOException e) {
        logger.error("TTS IO error: {}", e.getMessage());
    } catch (InterruptedException e) {
        Thread.currentThread().interrupt();
    }
}

public Platform getPlatform() {
    return platform;
}

// -------------------------------------------------------------------------
// Private helpers
// -------------------------------------------------------------------------

private ProcessBuilder buildProcess(String text) {
    return switch (platform) {
        case MAC     -> buildMac(text);
        case WINDOWS -> buildWindows(text);
        case LINUX   -> buildLinux(text);
    };
}

private ProcessBuilder buildMac(String text) {
    // -r speech rate (words per minute)
    // -v voice — Alex or Samantha are clearest for noisy environments
    return new ProcessBuilder("say", "-r", String.valueOf(speechRate), text);
}

private ProcessBuilder buildWindows(String text) {
    // Rate is -10 to +10 in SAPI; map our WPM roughly to that scale
    int sapiRate = wpmToSapiRate(speechRate);
    String script = String.format(
        "Add-Type -AssemblyName System.Speech;" +
        "$s = New-Object System.Speech.Synthesis.SpeechSynthesizer;" +
        "$s.Rate = %d;" +
        "$s.Speak('%s');",
        sapiRate, text
    );
    return new ProcessBuilder("powershell", "-NoProfile", "-NonInteractive", "-Command", script);
}

private ProcessBuilder buildLinux(String text) {
    if (useMbrola) {
        // Requires: sudo apt install espeak-ng mbrola mbrola-en1
        return new ProcessBuilder(
            "espeak-ng", "-v", "mb-en1",
            "-s", String.valueOf(speechRate),
            "-a", "200",
            text
        );
    } else {
        return new ProcessBuilder(
            "espeak-ng",
            "-s", String.valueOf(speechRate),
            "-a", "200",
            text
        );
    }
}

private static Platform detectPlatform() {
    String os = System.getProperty("os.name", "").toLowerCase();
    if (os.contains("mac"))  return Platform.MAC;
    if (os.contains("win"))  return Platform.WINDOWS;
    return Platform.LINUX;
}

/**
 * Strip characters that could break shell commands.
 * Single quotes are the main risk in the PowerShell path.
 */
private static String sanitize(String text) {
    return text.replaceAll("['\"`]", "");
}

/**
 * Rough mapping: 150 WPM -> rate 0, each 15 WPM -> +/- 1 SAPI unit.
 * Clamped to [-5, 8] to stay intelligible.
 */
private static int wpmToSapiRate(int wpm) {
    int rate = (wpm - 150) / 15;
    return Math.max(-5, Math.min(8, rate));
}

}