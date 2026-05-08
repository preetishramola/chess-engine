package com.chessengine.dto.request;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class MakeMoveRequest {

    // Move in UCI format: "e2e4", "g1f3", "e7e8q" (promotion)
    @NotBlank(message = "Move is required")
    private String move;

    // Current FEN from client (used to verify board state matches server)
    private String clientFen;
}