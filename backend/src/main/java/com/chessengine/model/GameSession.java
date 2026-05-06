package com.chessengine.model;

import com.chessengine.enums.*;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "game_sessions")
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class GameSession {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    private String id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", nullable = false)
    private User user;

    // ── Chess Setup ─────────────────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PlayerColor playerColor; // WHITE or BLACK

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private EngineLevel engineLevel;

    // Current board state as FEN string
    @Column(nullable = false, length = 200)
    @Builder.Default
    private String currentFen = "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    // Full PGN of the game (updated after each move)
    @Column(columnDefinition = "TEXT")
    @Builder.Default
    private String pgn = "";

    // Opening name detected from ECO code
    private String openingName;

    // ── Game Status ──────────────────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    @Builder.Default
    private GameStatus status = GameStatus.WAITING;

    // Who won? "player", "engine", "draw", null if ongoing
    private String winner;

    // How the game ended: "checkmate", "timeout", "resign", "stalemate",
    // "threefold_repetition", "fifty_move_rule", "insufficient_material"
    private String terminationReason;

    // ── Chess Clock ──────────────────────────────────────────────────────────
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private TimeControl timeControl;

    // Remaining time in milliseconds for each side
    @Column(nullable = false)
    private long playerTimeRemainingMs;

    @Column(nullable = false)
    private long engineTimeRemainingMs;

    // Timestamp when the current player's clock started ticking
    private LocalDateTime clockStartedAt;

    // Whose turn it currently is
    @Enumerated(EnumType.STRING)
    @Builder.Default
    private PlayerColor currentTurn = PlayerColor.WHITE;

    // ── Move Tracking ────────────────────────────────────────────────────────
    @Column(nullable = false)
    @Builder.Default
    private int totalMoves = 0;

    // ── Analysis Results (populated after game ends) ─────────────────────────
    private Double playerAccuracy;       // 0–100
    private Integer blunderCount;
    private Integer mistakeCount;
    private Integer inaccuracyCount;
    private Integer bestMoveCount;

    // AI Coach feedback text from Claude
    @Column(columnDefinition = "TEXT")
    private String aiCoachFeedback;

    // Analysis status: "pending", "in_progress", "completed", "failed"
    @Column(nullable = false)
    @Builder.Default
    private String analysisStatus = "not_started";

    // ── Timestamps ───────────────────────────────────────────────────────────
    @CreationTimestamp
    private LocalDateTime createdAt;

    private LocalDateTime startedAt;
    private LocalDateTime endedAt;

    // ── Relationships ─────────────────────────────────────────────────────────
    @OneToMany(mappedBy = "gameSession", cascade = CascadeType.ALL, fetch = FetchType.LAZY)
    @Builder.Default
    private List<MoveRecord> moves = new ArrayList<>();

    // ── Helper Methods ────────────────────────────────────────────────────────

    public boolean isPlayerTurn() {
        return currentTurn == playerColor;
    }

    public boolean isEngineTurn() {
        return currentTurn == playerColor.opposite();
    }

    public long getElapsedSinceClockStart() {
        if (clockStartedAt == null) return 0;
        return java.time.Duration.between(clockStartedAt, LocalDateTime.now()).toMillis();
    }

    /**
     * Deducts elapsed time from the current active player's clock.
     * Call this before switching turns.
     */
    public void deductElapsedTime() {
        long elapsed = getElapsedSinceClockStart();
        if (isPlayerTurn()) {
            this.playerTimeRemainingMs = Math.max(0, this.playerTimeRemainingMs - elapsed);
        } else {
            this.engineTimeRemainingMs = Math.max(0, this.engineTimeRemainingMs - elapsed);
        }
    }

    public boolean hasPlayerTimedOut() {
        if (!isPlayerTurn()) return false;
        return (playerTimeRemainingMs - getElapsedSinceClockStart()) <= 0;
    }

    public long getLivePlayerTimeMs() {
        if (!isPlayerTurn() || clockStartedAt == null) return playerTimeRemainingMs;
        return Math.max(0, playerTimeRemainingMs - getElapsedSinceClockStart());
    }

    public long getLiveEngineTimeMs() {
        if (!isEngineTurn() || clockStartedAt == null) return engineTimeRemainingMs;
        return Math.max(0, engineTimeRemainingMs - getElapsedSinceClockStart());
    }
}