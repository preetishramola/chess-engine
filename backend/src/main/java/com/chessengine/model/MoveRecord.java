package com.chessengine.model;

import com.chessengine.enums.MoveClassification;
import com.chessengine.enums.PlayerColor;
import jakarta.persistence.*;
import lombok.*;
import org.hibernate.annotations.CreationTimestamp;

import java.time.LocalDateTime;

@Entity
@Table(name = "move_records",
        indexes = {
                @Index(name = "idx_move_game", columnList = "game_session_id"),
                @Index(name = "idx_move_number", columnList = "game_session_id, moveNumber")
        })
@Getter @Setter @NoArgsConstructor @AllArgsConstructor @Builder
public class MoveRecord {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "game_session_id", nullable = false)
    private GameSession gameSession;

    // Move number in the game (1, 2, 3...)
    @Column(nullable = false)
    private int moveNumber;

    // Whose move this is
    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private PlayerColor color;

    // Move in algebraic notation e.g. "e4", "Nf3", "O-O"
    @Column(nullable = false, length = 10)
    private String move;

    // Best move Stockfish suggested (in UCI format e.g. "e2e4")
    @Column(length = 10)
    private String bestMove;

    // FEN before this move was played
    @Column(nullable = false, length = 200)
    private String fenBefore;

    // FEN after this move was played
    @Column(nullable = false, length = 200)
    private String fenAfter;

    // Stockfish evaluation (centipawns) from the perspective of White
    // Positive = White advantage, Negative = Black advantage
    private Integer evaluationCentipawns;

    // Centipawn loss for the player who made this move (always >= 0)
    private Integer centipawnLoss;

    // Is this move a checkmate?
    private boolean isMate;

    // Mate in N moves (null if not a forced mate)
    private Integer mateIn;

    // Classification of this move
    @Enumerated(EnumType.STRING)
    private MoveClassification classification;

    // Was this move played by the engine or the player?
    @Column(nullable = false)
    private boolean isEngineMove;

    // How much time was left on the player's clock when this move was made (ms)
    private Long playerClockMsAtMove;

    // How long the player thought for this move (ms)
    private Long timeSpentMs;

    @CreationTimestamp
    private LocalDateTime playedAt;
}