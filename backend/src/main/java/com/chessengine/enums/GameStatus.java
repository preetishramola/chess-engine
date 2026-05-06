package com.chessengine.enums;

public enum GameStatus {
    WAITING,      // Game created, not yet started
    IN_PROGRESS,  // Game is active
    COMPLETED,    // Game ended normally (checkmate / stalemate / draw)
    RESIGNED,     // Player resigned
    TIMEOUT,      // A player ran out of time
    ABANDONED     // Player disconnected / never made a move
}