package com.chessengine.dto.response;

import com.chessengine.enums.MoveClassification;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class AnalysisResponse {

    private String gameId;
    private String analysisStatus;  // "completed", "in_progress", "failed"

    // Accuracy metrics
    private double overallAccuracy;      // 0–100
    private double openingAccuracy;      // First 10 moves
    private double middlegameAccuracy;   // Moves 11–30
    private double endgameAccuracy;      // Moves 31+

    // Move quality counts
    private int brilliantCount;
    private int bestCount;
    private int excellentCount;
    private int inaccuracyCount;
    private int mistakeCount;
    private int blunderCount;

    // Notable moves
    private MoveSummary bestMove;        // Highest eval gain move
    private MoveSummary worstMove;       // Biggest blunder

    // Top 3 mistakes with suggestions
    private List<MoveSummary> topMistakes;

    // Per-move breakdown
    private List<MoveSummary> moveBreakdown;

    // Game metadata
    private String openingName;
    private String result;               // "1-0", "0-1", "1/2-1/2"
    private int totalMoves;

    // AI coach feedback from Claude
    private String aiCoachFeedback;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class MoveSummary {
        private int moveNumber;
        private String move;
        private String bestMove;
        private String fenBefore;
        private int centipawnLoss;
        private int evaluationBefore;
        private int evaluationAfter;
        private MoveClassification classification;
        private String explanation;      // AI-generated explanation for top mistakes
    }
}
