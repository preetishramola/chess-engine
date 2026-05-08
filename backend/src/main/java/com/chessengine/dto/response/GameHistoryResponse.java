package com.chessengine.dto.response;

import com.chessengine.enums.EngineLevel;
import com.chessengine.enums.PlayerColor;
import com.chessengine.enums.TimeControl;
import lombok.Builder;
import lombok.Data;

import java.time.LocalDateTime;

@Data
@Builder
public class GameHistoryResponse {
    private String gameId;
    private String result;
    private String resultReason;
    private EngineLevel engineLevel;
    private String engineLevelDisplay;
    private PlayerColor playerColor;
    private TimeControl timeControl;
    private Integer totalMoves;
    private Double accuracy;
    private String openingName;
    private LocalDateTime playedAt;
    private boolean analysisAvailable;
}