package com.chessengine.dto.response;

import com.chessengine.enums.GameStatus;
import com.chessengine.enums.MoveClassification;
import com.chessengine.enums.PlayerColor;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

@Data @Builder @NoArgsConstructor @AllArgsConstructor
public class MoveResponse {

    // Updated board state after both player and engine move
    private String fen;
    private String pgn;
    private GameStatus gameStatus;
    private PlayerColor currentTurn;

    // Player's move info
    private String playerMove;
    private MoveClassification playerMoveClassification;
    private int playerEvaluation;        // centipawn score after player's move
    private int playerCentipawnLoss;

    // Engine's response move
    private String engineMove;           // null if game ended on player's move
    private int engineEvaluation;        // centipawn score after engine's move

    // Live clocks after the move pair
    private long playerTimeRemainingMs;
    private long engineTimeRemainingMs;

    // Game over info
    private String winner;               // "player", "engine", "draw"
    private String terminationReason;

    // Is player in check after engine's move?
    private boolean isCheck;
}
