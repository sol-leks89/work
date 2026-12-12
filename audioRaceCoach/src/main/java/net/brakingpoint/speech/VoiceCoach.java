package net.brakingpoint.speech;

import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.concurrent.*;

/**

- VoiceCoach manages real-time coaching speech for a sim racing session.
- 
- Design goals:
- - Non-blocking: say() returns immediately; never stalls the telemetry loop
- - Priority queue: CRITICAL messages (brake alerts) jump ahead of NORMAL tips
- - CRITICAL flush: posting a CRITICAL message clears pending lower-priority items
- - Per-category cooldown: prevents the same tip from repeating too quickly
- - Single speech thread: tips never overlap
- 
- Usage:
- VoiceCoach coach = new VoiceCoach();
- coach.say(“Comm check!”);
- coach.say(“Brake now”, SpeechPriority.CRITICAL);
- coach.say(“You’re carrying too much speed”, SpeechPriority.HIGH, “corner_entry”);
- coach.shutdown();
  */
  public class VoiceCoach {

private static final Logger logger = LogManager.getLogger(VoiceCoach.class);

// Max queued messages — older low-priority items are dropped when full
private static final int QUEUE_CAPACITY = 10;

// Default cooldown per category (ms) — prevents tip spam
private static final long DEFAULT_COOLDOWN_MS = 4_000;

// -------------------------------------------------------------------------
// Internal message wrapper
// -------------------------------------------------------------------------

private record SpeechMessage(String text, SpeechPriority priority)
    implements Comparable<SpeechMessage> {

    @Override
    public int compareTo(SpeechMessage other) {
        return Integer.compare(this.priority.level, other.priority.level);
    }
}

// -------------------------------------------------------------------------
// Fields
// -------------------------------------------------------------------------

private final TTSEngine engine;
private final PriorityBlockingQueue<SpeechMessage> queue;
private final ExecutorService executor;
private final ConcurrentHashMap<String, Long> lastSpokenTime;
private final long cooldownMs;

private volatile boolean running = true;

// -------------------------------------------------------------------------
// Constructors
// -------------------------------------------------------------------------

public VoiceCoach(TTSEngine engine, long cooldownMs) {
    this.engine       = engine;
    this.cooldownMs   = cooldownMs;
    this.queue        = new PriorityBlockingQueue<>(QUEUE_CAPACITY);
    this.lastSpokenTime = new ConcurrentHashMap<>();
    this.executor     = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "VoiceCoach-speech");
        t.setDaemon(true);
        return t;
    });
    executor.submit(this::processQueue);
    logger.info("VoiceCoach started (cooldown={}ms, platform={})",
        cooldownMs, engine.getPlatform());
}

public VoiceCoach(TTSEngine engine) {
    this(engine, DEFAULT_COOLDOWN_MS);
}

/** Convenience constructor with default engine settings. */
public VoiceCoach() {
    this(new TTSEngine());
}

// -------------------------------------------------------------------------
// Public API
// -------------------------------------------------------------------------

/**
 * Queue a message with NORMAL priority and no cooldown category.
 */
public void say(String text) {
    say(text, SpeechPriority.NORMAL, null);
}

/**
 * Queue a message with the given priority and no cooldown category.
 */
public void say(String text, SpeechPriority priority) {
    say(text, priority, null);
}

/**
 * Queue a message with priority and a cooldown category.
 *
 * @param text      The phrase to speak
 * @param priority  Controls queue ordering; CRITICAL flushes lower items
 * @param category  Cooldown key — e.g. "corner_entry", "oversteer"
 *                  Pass null to skip cooldown enforcement
 */
public void say(String text, SpeechPriority priority, String category) {
    if (!running || text == null || text.isBlank()) return;

    // Enforce per-category cooldown
    if (category != null) {
        long now = System.currentTimeMillis();
        Long last = lastSpokenTime.get(category);
        if (last != null && (now - last) < cooldownMs) {
            logger.debug("Skipping '{}' — category '{}' on cooldown", text, category);
            return;
        }
    }

    // CRITICAL: flush everything below CRITICAL priority before adding
    if (priority == SpeechPriority.CRITICAL) {
        queue.removeIf(m -> m.priority() != SpeechPriority.CRITICAL);
        logger.debug("CRITICAL message flushed queue: {}", text);
    }

    // Drop oldest if at capacity (offer returns false if queue is full
    // for ArrayBlockingQueue, but PriorityBlockingQueue is unbounded —
    // we enforce capacity manually here)
    if (queue.size() >= QUEUE_CAPACITY) {
        // Remove the lowest-priority (highest level number) item
        SpeechMessage lowest = queue.stream()
            .max(java.util.Comparator.comparingInt(m -> m.priority().level))
            .orElse(null);
        if (lowest != null && lowest.priority().level >= priority.level) {
            queue.remove(lowest);
        } else {
            logger.debug("Queue full, dropping: {}", text);
            return;
        }
    }

    queue.offer(new SpeechMessage(text, priority));
}

/**
 * Immediately clear all pending speech.
 */
public void flush() {
    queue.clear();
    logger.debug("Speech queue flushed");
}

/**
 * Shut down the speech thread cleanly.
 */
public void shutdown() {
    running = false;
    executor.shutdownNow();
    logger.info("VoiceCoach shut down");
}

// -------------------------------------------------------------------------
// Private: speech thread
// -------------------------------------------------------------------------

private void processQueue() {
    while (running && !Thread.currentThread().isInterrupted()) {
        try {
            // Block until a message is available (100ms timeout to check running flag)
            SpeechMessage msg = queue.poll(100, TimeUnit.MILLISECONDS);
            if (msg == null) continue;

            logger.debug("Speaking [{}]: {}", msg.priority(), msg.text());
            engine.speak(msg.text());

        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
}