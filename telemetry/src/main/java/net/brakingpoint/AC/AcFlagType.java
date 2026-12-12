package net.brakingpoint.AC;

/** Flag shown to the player, reported in the graphics block. */
public enum AcFlagType {
    AC_NO_FLAG(0),
    AC_BLUE_FLAG(1),
    AC_YELLOW_FLAG(2),
    AC_BLACK_FLAG(3),
    AC_WHITE_FLAG(4),
    AC_CHECKERED_FLAG(5),
    AC_PENALTY_FLAG(6);

    private final int value;

    AcFlagType(int value) {
        this.value = value;
    }

    /** The raw integer AC uses for this value. */
    public int getValue() {
        return value;
    }

    /** Converts AC's raw integer; unrecognised values map to AC_NO_FLAG. */
    public static AcFlagType fromValue(int value) {
        for (AcFlagType e : values()) {
            if (e.value == value) return e;
        }
        return AC_NO_FLAG;
    }
}
