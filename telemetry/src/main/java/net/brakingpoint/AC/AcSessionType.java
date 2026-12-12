package net.brakingpoint.AC;

/** Session type reported in the graphics block. */
public enum AcSessionType {
    AC_UNKNOWN(-1),
    AC_PRACTICE(0),
    AC_QUALIFY(1),
    AC_RACE(2),
    AC_HOTLAP(3),
    AC_TIME_ATTACK(4),
    AC_DRIFT(5),
    AC_DRAG(6);

    private final int value;

    AcSessionType(int value) {
        this.value = value;
    }

    /** The raw integer AC uses for this value. */
    public int getValue() {
        return value;
    }

    /** Converts AC's raw integer; unrecognised values map to AC_UNKNOWN. */
    public static AcSessionType fromValue(int value) {
        for (AcSessionType e : values()) {
            if (e.value == value) return e;
        }
        return AC_UNKNOWN;
    }
}
