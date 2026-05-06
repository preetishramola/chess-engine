package com.chessengine.enums;

import lombok.Getter;

@Getter
public enum TimeControlType {

    BLITZ(180, 300, "Blitz", "3-5 minutes per player"),
    RAPID(600, 1800, "Rapid", "10-30 minutes per player");

    private final int minSeconds;
    private final int maxSeconds;
    private final String displayName;
    private final String description;

    TimeControlType(int minSeconds, int maxSeconds, String displayName, String description) {
        this.minSeconds = minSeconds;
        this.maxSeconds = maxSeconds;
        this.displayName = displayName;
        this.description = description;
    }

    public static TimeControlType fromSeconds(int seconds) {
        if (seconds >= BLITZ.minSeconds && seconds <= BLITZ.maxSeconds) return BLITZ;
        if (seconds >= RAPID.minSeconds && seconds <= RAPID.maxSeconds) return RAPID;
        throw new IllegalArgumentException(
                "Invalid time control. Blitz: 3-5 min, Rapid: 10-30 min. Got: " + seconds + "s"
        );
    }
}