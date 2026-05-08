package com.chessengine.dto.request;

import com.chessengine.enums.EngineLevel;
import com.chessengine.enums.PlayerColor;
import com.chessengine.enums.TimeControl;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class StartGameRequest {

    @NotNull(message = "Engine level is required")
    private EngineLevel engineLevel;

    @NotNull(message = "Time control is required")
    private TimeControl timeControl;

    // WHITE, BLACK, or null (random)
    private PlayerColor playerColor;
}
