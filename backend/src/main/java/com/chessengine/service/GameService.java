package com.chessengine.service;

import com.chessengine.dto.request.MakeMoveRequest;
import com.chessengine.dto.request.StartGameRequest;
import com.chessengine.dto.response.GameStateResponse;
import com.chessengine.dto.response.MoveResponse;
import com.chessengine.enums.*;
import com.chessengine.exception.GameNotFoundException;
import com.chessengine.exception.InvalidMoveException;
import com.chessengine.model.GameSession;
import com.chessengine.model.MoveRecord;
import com.chessengine.model.User;
import com.chessengine.repository.GameSessionRepository;
import com.chessengine.repository.MoveRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.Random;

@Service
@RequiredArgsConstructor
@Slf4j
public class GameService {

    private final GameSessionRepository gameSessionRepository;
    private final MoveRecordRepository moveRecordRepository;
    private final StockfishService stockfishService;
    private final TimerService timerService;
    private final AnalysisService analysisService;
    private final FenService fenService;

    private static final String STARTING_FEN =
            "rnbqkbnr/pppppppp/8/8/8/8/PPPPPPPP/RNBQKBNR w KQkq - 0 1";

    // ── Start Game ────────────────────────────────────────────────────────────

    @Transactional
    public GameStateResponse startGame(User user, StartGameRequest request) {

        // Cancel any existing active game for this user
        gameSessionRepository.findByUserAndStatus(user, GameStatus.IN_PROGRESS)
                .ifPresent(activeGame -> {
                    activeGame.setStatus(GameStatus.ABANDONED);
                    activeGame.setEndedAt(LocalDateTime.now());
                    activeGame.setTerminationReason("new_game_started");
                    gameSessionRepository.save(activeGame);
                    log.info("Abandoned previous game {} for user {}", activeGame.getId(), user.getUsername());
                });

        // Determine player color
        PlayerColor playerColor = request.getPlayerColor();
        if (playerColor == null) {
            playerColor = new Random().nextBoolean() ? PlayerColor.WHITE : PlayerColor.BLACK;
        }

        long timeMs = request.getTimeControl().getMilliseconds();

        GameSession game = GameSession.builder()
                .user(user)
                .playerColor(playerColor)
                .engineLevel(request.getEngineLevel())
                .timeControl(request.getTimeControl())
                .playerTimeRemainingMs(timeMs)
                .engineTimeRemainingMs(timeMs)
                .currentFen(STARTING_FEN)
                .currentTurn(PlayerColor.WHITE)  // White always moves first
                .status(GameStatus.IN_PROGRESS)
                .startedAt(LocalDateTime.now())
                .build();

        game = gameSessionRepository.save(game);

        // Start the clock for whoever moves first (White)
        timerService.startClock(game);
        gameSessionRepository.save(game);

        // If player is Black, engine (White) moves first
        if (playerColor == PlayerColor.BLACK) {
            return makeEngineMove(game);
        }

        log.info("Game {} started: {} vs engine ({}), time: {}",
                game.getId(), user.getUsername(),
                request.getEngineLevel().getDisplayName(),
                request.getTimeControl().getDisplayName());

        return buildGameStateResponse(game);
    }

    // ── Make Move ─────────────────────────────────────────────────────────────

    @Transactional
    public MoveResponse makeMove(User user, String gameId, MakeMoveRequest request) {

        GameSession game = getActiveGame(user, gameId);

        // ── Guard: is it the player's turn? ──
        if (!game.isPlayerTurn()) {
            throw new InvalidMoveException("It is not your turn.");
        }

        // ── Guard: timeout check ──
        if (timerService.isTimedOut(game)) {
            endGame(game, "engine", "timeout");
            return buildTimeoutResponse(game);
        }

        // ── Validate and apply the player's move ──
        String fenBefore = game.getCurrentFen();
        FenService.MoveResult moveResult = fenService.applyMove(fenBefore, request.getMove());

        if (!moveResult.isValid()) {
            throw new InvalidMoveException("Illegal move: " + request.getMove());
        }

        // ── Evaluate the player's move with Stockfish ──
        StockfishService.EvaluationResult evalBefore = stockfishService.evaluatePosition(fenBefore);
        StockfishService.EvaluationResult evalAfter = stockfishService.evaluatePosition(moveResult.getNewFen());

        // Centipawn loss: how much worse was the played move vs best move?
        // Negate the after-eval because the score switches perspective after a move
        int cpLoss = calculateCpLoss(evalBefore.getCentipawns(), evalAfter.getCentipawns(),
                game.getPlayerColor());
        MoveClassification classification = MoveClassification.classify(cpLoss);

        // ── Stop player's clock, switch to engine ──
        long timeSpentMs = timerService.stopAndSwitch(game);

        // ── Save player's move record ──
        MoveRecord playerMoveRecord = MoveRecord.builder()
                .gameSession(game)
                .moveNumber(game.getTotalMoves() + 1)
                .color(game.getPlayerColor())
                .move(moveResult.getAlgebraicNotation())
                .bestMove(evalBefore.getBestMove())
                .fenBefore(fenBefore)
                .fenAfter(moveResult.getNewFen())
                .evaluationCentipawns(evalAfter.getCentipawns())
                .centipawnLoss(cpLoss)
                .isMate(evalAfter.isMate())
                .mateIn(evalAfter.getMateIn())
                .classification(classification)
                .isEngineMove(false)
                .playerClockMsAtMove(game.getPlayerTimeRemainingMs())
                .timeSpentMs(timeSpentMs)
                .build();

        moveRecordRepository.save(playerMoveRecord);

        // ── Update game state ──
        game.setCurrentFen(moveResult.getNewFen());
        game.setPgn(game.getPgn() + " " + moveResult.getAlgebraicNotation());
        game.setTotalMoves(game.getTotalMoves() + 1);

        // ── Check if game ended on player's move ──
        if (moveResult.isCheckmate()) {
            endGame(game, "player", "checkmate");
            return buildMoveResponse(game, request.getMove(), classification, cpLoss,
                    evalAfter.getCentipawns(), null, 0, null);
        }

        if (moveResult.isStalemate() || moveResult.isDraw()) {
            endGame(game, "draw", moveResult.getDrawReason());
            return buildMoveResponse(game, request.getMove(), classification, cpLoss,
                    evalAfter.getCentipawns(), null, 0, null);
        }

        gameSessionRepository.save(game);

        // ── Get engine's response move ──
        return makeEngineResponseMove(game, request.getMove(), classification, cpLoss,
                evalAfter.getCentipawns());
    }

    // ── Engine Move Logic ─────────────────────────────────────────────────────

    private MoveResponse makeEngineResponseMove(GameSession game, String playerMove,
                                                MoveClassification playerClassification,
                                                int playerCpLoss, int evalAfterPlayer) {

        // Engine is now "in its turn" — get best move
        String engineMoveUci = stockfishService.getBestMove(game.getCurrentFen(), game.getEngineLevel());

        if (engineMoveUci == null) {
            // Engine has no moves = checkmate or stalemate
            boolean isCheckmate = fenService.isInCheck(game.getCurrentFen());
            endGame(game, isCheckmate ? "player" : "draw",
                    isCheckmate ? "checkmate" : "stalemate");
            return buildMoveResponse(game, playerMove, playerClassification, playerCpLoss,
                    evalAfterPlayer, null, 0, null);
        }

        String fenBeforeEngine = game.getCurrentFen();
        FenService.MoveResult engineMoveResult = fenService.applyMove(fenBeforeEngine, engineMoveUci);
        StockfishService.EvaluationResult evalAfterEngine =
                stockfishService.evaluatePosition(engineMoveResult.getNewFen());

        // Stop engine's clock, switch back to player
        timerService.stopAndSwitch(game);

        // Save engine's move record
        MoveRecord engineRecord = MoveRecord.builder()
                .gameSession(game)
                .moveNumber(game.getTotalMoves() + 1)
                .color(game.getPlayerColor().opposite())
                .move(engineMoveResult.getAlgebraicNotation())
                .fenBefore(fenBeforeEngine)
                .fenAfter(engineMoveResult.getNewFen())
                .evaluationCentipawns(evalAfterEngine.getCentipawns())
                .centipawnLoss(0)
                .isMate(engineMoveResult.isCheckmate())
                .isEngineMove(true)
                .build();

        moveRecordRepository.save(engineRecord);

        game.setCurrentFen(engineMoveResult.getNewFen());
        game.setPgn(game.getPgn() + " " + engineMoveResult.getAlgebraicNotation());
        game.setTotalMoves(game.getTotalMoves() + 1);

        // Check if engine delivered checkmate or draw
        if (engineMoveResult.isCheckmate()) {
            endGame(game, "engine", "checkmate");
        } else if (engineMoveResult.isStalemate() || engineMoveResult.isDraw()) {
            endGame(game, "draw", engineMoveResult.getDrawReason());
        }

        gameSessionRepository.save(game);

        return buildMoveResponse(game, playerMove, playerClassification, playerCpLoss,
                evalAfterPlayer, engineMoveResult.getAlgebraicNotation(),
                evalAfterEngine.getCentipawns(), engineMoveResult);
    }

    /**
     * Used when engine is playing as White (player is Black), for first move.
     */
    private GameStateResponse makeEngineMove(GameSession game) {
        String engineMoveUci = stockfishService.getBestMove(game.getCurrentFen(), game.getEngineLevel());
        if (engineMoveUci == null) {
            log.error("Stockfish returned no move for game {} at starting position", game.getId());
            return buildGameStateResponse(game);
        }
        FenService.MoveResult result = fenService.applyMove(game.getCurrentFen(), engineMoveUci);

        timerService.stopAndSwitch(game);

        MoveRecord record = MoveRecord.builder()
                .gameSession(game)
                .moveNumber(1)
                .color(PlayerColor.WHITE)
                .move(result.getAlgebraicNotation())
                .fenBefore(game.getCurrentFen())
                .fenAfter(result.getNewFen())
                .isEngineMove(true)
                .build();

        moveRecordRepository.save(record);
        game.setCurrentFen(result.getNewFen());
        game.setPgn(result.getAlgebraicNotation());
        game.setTotalMoves(1);
        gameSessionRepository.save(game);

        return buildGameStateResponse(game);
    }

    // ── Resign ────────────────────────────────────────────────────────────────

    @Transactional
    public GameStateResponse resign(User user, String gameId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> new GameNotFoundException(gameId));

        if (!game.getUser().getId().equals(user.getId())) {
            throw new SecurityException("You do not have access to this game.");
        }

        // If the game already ended server-side (e.g. timeout), return current state
        // so the frontend can sync and show the correct GameOverModal.
        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            return buildGameStateResponse(game);
        }

        endGame(game, "engine", "resign");
        return buildGameStateResponse(game);
    }

    // ── Offer Draw ────────────────────────────────────────────────────────────

    @Transactional
    public GameStateResponse offerDraw(User user, String gameId) {
        GameSession game = getActiveGame(user, gameId);
        // Engine accepts draws when it's at a disadvantage (eval < -100 cp)
        StockfishService.EvaluationResult eval =
                stockfishService.evaluatePosition(game.getCurrentFen(), 12);

        boolean engineAccepts = isEngineDisadvantaged(eval, game.getPlayerColor());
        if (engineAccepts) {
            endGame(game, "draw", "draw_agreement");
            return buildGameStateResponse(game);
        } else {
            // Return current state with a message that engine declined
            GameStateResponse response = buildGameStateResponse(game);
            return response; // Frontend will check status remains IN_PROGRESS
        }
    }

    // ── Get Game State ────────────────────────────────────────────────────────

    @Transactional(readOnly = true)
    public GameStateResponse getGameState(User user, String gameId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> new GameNotFoundException(gameId));

        if (!game.getUser().getId().equals(user.getId())) {
            throw new SecurityException("You do not have access to this game.");
        }

        return buildGameStateResponse(game);
    }

    // ── Game End Helper ───────────────────────────────────────────────────────

    private void endGame(GameSession game, String winner, String reason) {
        game.setStatus(winner.equals("draw") ? GameStatus.COMPLETED :
                reason.equals("resign") ? GameStatus.RESIGNED :
                        reason.equals("timeout") ? GameStatus.TIMEOUT : GameStatus.COMPLETED);
        game.setWinner(winner);
        game.setTerminationReason(reason);
        game.setEndedAt(LocalDateTime.now());
        game.setClockStartedAt(null);
        gameSessionRepository.save(game);

        // Trigger async post-game analysis
        analysisService.triggerAnalysis(game.getId());

        log.info("Game {} ended. Winner: {}, Reason: {}", game.getId(), winner, reason);
    }

    // ── Helper: Centipawn Loss ─────────────────────────────────────────────────

    private int calculateCpLoss(int evalBefore, int evalAfter, PlayerColor playerColor) {
        // evalBefore: eval before player's move (from White's perspective)
        // evalAfter: eval after player's move (from White's perspective)
        // If player is White: higher eval is better, so loss = evalBefore - evalAfter
        // If player is Black: lower eval is better, so loss = evalAfter - evalBefore

        int loss = playerColor == PlayerColor.WHITE
                ? evalBefore - evalAfter
                : evalAfter - evalBefore;

        return Math.max(0, loss); // Never negative
    }

    private boolean isEngineDisadvantaged(StockfishService.EvaluationResult eval, PlayerColor playerColor) {
        int threshold = -100; // Engine is losing by at least 1 pawn
        return playerColor == PlayerColor.WHITE
                ? eval.getCentipawns() >= -threshold  // Player is White, engine is Black
                : eval.getCentipawns() <= threshold;
    }

    // ── Lookup Helper ─────────────────────────────────────────────────────────

    private GameSession getActiveGame(User user, String gameId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> new GameNotFoundException(gameId));

        if (!game.getUser().getId().equals(user.getId())) {
            throw new SecurityException("You do not have access to this game.");
        }

        if (game.getStatus() != GameStatus.IN_PROGRESS) {
            throw new InvalidMoveException("Game is not in progress. Status: " + game.getStatus());
        }

        return game;
    }

    // ── Response Builders ─────────────────────────────────────────────────────

    private GameStateResponse buildGameStateResponse(GameSession game) {
        TimerService.ClockSnapshot clock = timerService.getSnapshot(game);

        return GameStateResponse.builder()
                .gameId(game.getId())
                .fen(game.getCurrentFen())
                .pgn(game.getPgn())
                .status(game.getStatus())
                .playerColor(game.getPlayerColor())
                .currentTurn(game.getCurrentTurn())
                .engineLevel(game.getEngineLevel())
                .timeControl(game.getTimeControl())
                .playerTimeRemainingMs(clock.getPlayerTimeMs())
                .engineTimeRemainingMs(clock.getEngineTimeMs())
                .totalMoves(game.getTotalMoves())
                .openingName(game.getOpeningName())
                .winner(game.getWinner())
                .terminationReason(game.getTerminationReason())
                .analysisStatus(game.getAnalysisStatus())
                .build();
    }

    private MoveResponse buildMoveResponse(GameSession game, String playerMove,
                                           MoveClassification classification, int cpLoss,
                                           int evalAfterPlayer, String engineMove,
                                           int evalAfterEngine,
                                           FenService.MoveResult engineMoveResult) {
        TimerService.ClockSnapshot clock = timerService.getSnapshot(game);

        return MoveResponse.builder()
                .fen(game.getCurrentFen())
                .pgn(game.getPgn())
                .gameStatus(game.getStatus())
                .currentTurn(game.getCurrentTurn())
                .playerMove(playerMove)
                .playerMoveClassification(classification)
                .playerEvaluation(evalAfterPlayer)
                .playerCentipawnLoss(cpLoss)
                .engineMove(engineMove)
                .engineEvaluation(evalAfterEngine)
                .playerTimeRemainingMs(clock.getPlayerTimeMs())
                .engineTimeRemainingMs(clock.getEngineTimeMs())
                .winner(game.getWinner())
                .terminationReason(game.getTerminationReason())
                .isCheck(engineMoveResult != null && engineMoveResult.isCheck())
                .build();
    }

    private MoveResponse buildTimeoutResponse(GameSession game) {
        TimerService.ClockSnapshot clock = timerService.getSnapshot(game);
        return MoveResponse.builder()
                .fen(game.getCurrentFen())
                .gameStatus(GameStatus.TIMEOUT)
                .winner(game.getWinner())
                .terminationReason("timeout")
                .playerTimeRemainingMs(clock.getPlayerTimeMs())
                .engineTimeRemainingMs(clock.getEngineTimeMs())
                .build();
    }
}