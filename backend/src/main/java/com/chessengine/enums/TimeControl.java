package com.chessengine.enums;

public enum TimeControl {

    BLITZ_3(3, "Blitz 3 min"),
    BLITZ_5(5, "Blitz 5 min"),
    RAPID_10(10, "Rapid 10 min"),
    RAPID_15(15, "Rapid 15 min"),
    RAPID_30(30, "Rapid 30 min");

    private final int minutes;
    private final String displayName;

    TimeControl(int minutes, String displayName) {
        this.minutes = minutes;
        this.displayName = displayName;
    }

    public int getMinutes() { return minutes; }
    public long getMilliseconds() { return (long) minutes * 60 * 1000; }
    public String getDisplayName() { return displayName; }

    public String getCategory() {
        return minutes <= 5 ? "Blitz" : "Rapid";
    }
}
