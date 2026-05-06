package com.chessengine.enums;

public enum MoveClassification {

    BRILLIANT(0, 0, "!!", "#27ae60"),      // Exceptionally creative move
    BEST(0, 10, "!", "#2ecc71"),           // 0–10 cp loss
    EXCELLENT(10, 25, "", "#82e0aa"),      // 10–25 cp loss
    GOOD(25, 50, "", "#f7dc6f"),           // 25–50 cp loss (borderline)
    INACCURACY(25, 50, "?!", "#f39c12"),   // 25–50 cp loss
    MISTAKE(50, 100, "?", "#e67e22"),      // 50–100 cp loss
    BLUNDER(100, Integer.MAX_VALUE, "??", "#e74c3c"); // 100+ cp loss

    private final int minCpLoss;
    private final int maxCpLoss;
    private final String symbol;
    private final String color;

    MoveClassification(int minCpLoss, int maxCpLoss, String symbol, String color) {
        this.minCpLoss = minCpLoss;
        this.maxCpLoss = maxCpLoss;
        this.symbol = symbol;
        this.color = color;
    }

    public String getSymbol() { return symbol; }
    public String getColor() { return color; }

    public static MoveClassification classify(int cpLoss) {
        if (cpLoss <= 10) return BEST;
        if (cpLoss <= 25) return EXCELLENT;
        if (cpLoss <= 50) return INACCURACY;
        if (cpLoss <= 100) return MISTAKE;
        return BLUNDER;
    }
}