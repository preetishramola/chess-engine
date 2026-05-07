package com.chessengine.dto.response;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class UserProfileResponse {
    private Long id;
    private String username;
    private String email;
    private int playerRating;
    private int gamesPlayed;
    private int gamesWon;
    private int gamesLost;
    private int gamesDraw;
    private double averageAccuracy;
    private double winRate;
    private LocalDateTime memberSince;
    private List<GameHistoryItem> recentGames;

    @Data @Builder @NoArgsConstructor @AllArgsConstructor
    public static class GameHistoryItem {
        private String gameId;
        private String engineLevel;
        private String timeControl;
        private String result;
        private Double accuracy;
        private int totalMoves;
        private LocalDateTime playedAt;
    }
}