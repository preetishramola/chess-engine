package com.chessengine.enums;

public enum PlayerColor {
    WHITE, BLACK;

    public PlayerColor opposite() {
        return this == WHITE ? BLACK : WHITE;
    }
}
