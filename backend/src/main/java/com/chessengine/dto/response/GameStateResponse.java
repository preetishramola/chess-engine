package com.chessengine.dto.response;

import com.chessengine.enums.*;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class GameStateResponse {
    private String gameId;
    private String fen;
    private String pgn;
    private GameStatus status;
    private PlayerColor playerColor;
    private PlayerColor currentTurn;
    private EngineLevel engineLevel;
    private TimeControl timeControl;

    // Live clock values in milliseconds
    private long playerTimeRemainingMs;
    private long engineTimeRemainingMs;

    private int totalMoves;
    private String openingName;
    private String winner;
    private String terminationReason;
    private boolean isCheck;
    private boolean isCheckmate;
    private boolean isStalemate;
    private String analysisStatus;
}
