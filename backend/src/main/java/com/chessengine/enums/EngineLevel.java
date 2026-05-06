package com.chessengine.enums;

public enum EngineLevel {

    BEGINNER(600, 800, 0, 800),
    INTERMEDIATE(800, 1200, 5, 1100),
    ADVANCED_INTERMEDIATE(1200, 1800, 12, 1600),
    ADVANCED(1800, 2500, 20, 2500);

    private final int minRating;
    private final int maxRating;
    private final int stockfishSkillLevel;   // UCI Skill Level (0–20)
    private final int stockfishEloLimit;     // UCI UCI_Elo cap

    EngineLevel(int minRating, int maxRating, int stockfishSkillLevel, int stockfishEloLimit) {
        this.minRating = minRating;
        this.maxRating = maxRating;
        this.stockfishSkillLevel = stockfishSkillLevel;
        this.stockfishEloLimit = stockfishEloLimit;
    }

    public int getMinRating() { return minRating; }
    public int getMaxRating() { return maxRating; }
    public int getStockfishSkillLevel() { return stockfishSkillLevel; }
    public int getStockfishEloLimit() { return stockfishEloLimit; }

    public static EngineLevel fromRating(int rating) {
        for (EngineLevel level : values()) {
            if (rating >= level.minRating && rating <= level.maxRating) {
                return level;
            }
        }
        return ADVANCED; // default to highest
    }

    public String getDisplayName() {
        return switch (this) {
            case BEGINNER -> "Beginner (600–800)";
            case INTERMEDIATE -> "Intermediate (800–1200)";
            case ADVANCED_INTERMEDIATE -> "Advanced Intermediate (1200–1800)";
            case ADVANCED -> "Advanced (1800–2500)";
        };
    }
}