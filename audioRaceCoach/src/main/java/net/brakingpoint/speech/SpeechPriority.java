package net.brakingpoint.speech;

/**

- Priority levels for coaching speech.
- Higher priority messages jump the queue ahead of lower priority ones.
- 
- CRITICAL  - Immediate safety/braking alerts. Dumps the current queue.
- HIGH      - Important coaching tips (corner entry, trail brake)
- NORMAL    - General feedback (lap summary, grip status)
- LOW       - Ambient commentary, encouragement
  */
  public enum SpeechPriority {
  CRITICAL(0),
  HIGH(1),
  NORMAL(2),
  LOW(3);
  
  public final int level;
  
  SpeechPriority(int level) {
  this.level = level;
  }
  }