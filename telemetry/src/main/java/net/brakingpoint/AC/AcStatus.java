package net.brakingpoint.AC;

/** Game status reported in the graphics block. */
public enum AcStatus {
    AC_OFF(0),
    AC_REPLAY(1),
    AC_LIVE(2),
    AC_PAUSE(3);

    private final int value;

    AcStatus(int value) {
        this.value = value;
    }

    /** The raw integer AC uses for this value. */
    public int getValue() {
        return value;
    }

    /** Converts AC's raw integer; unrecognised values map to AC_OFF. */
    public static AcStatus fromValue(int value) {
        for (AcStatus e : values()) {
            if (e.value == value) return e;
        }
        return AC_OFF;
    }
}
