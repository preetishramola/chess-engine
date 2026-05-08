package com.chessengine.service;
import com.chessengine.service.GeminiAIService;
import com.chessengine.dto.response.AnalysisResponse;
import com.chessengine.enums.MoveClassification;
import com.chessengine.enums.PlayerColor;
import com.chessengine.model.GameSession;
import com.chessengine.model.MoveRecord;
import com.chessengine.repository.GameSessionRepository;
import com.chessengine.repository.MoveRecordRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
@Slf4j
public class AnalysisService {

    private final GameSessionRepository gameSessionRepository;
    private final MoveRecordRepository moveRecordRepository;
    private final StockfishService stockfishService;
    private final GeminiAIService claudeAIService;

    /**
     * Triggers async post-game analysis.
     * Called automatically when a game ends.
     */
    @Async("analysisExecutor")
    public void triggerAnalysis(String gameId) {
        GameSession check = gameSessionRepository.findById(gameId).orElse(null);
        if (check == null) return;
        String status = check.getAnalysisStatus();
        if ("in_progress".equals(status) || "completed".equals(status)) {
            log.info("Analysis already {} for game {}, skipping duplicate trigger", status, gameId);
            return;
        }
        log.info("Starting post-game analysis for game {}", gameId);
        try {
            analyzeGame(gameId);
        } catch (Exception e) {
            log.error("Analysis failed for game {}: {}", gameId, e.getMessage());
            gameSessionRepository.findById(gameId).ifPresent(game -> {
                game.setAnalysisStatus("failed");
                gameSessionRepository.save(game);
            });
        }
    }

    /**
     * Get analysis results for a completed game.
     * If analysis is still running, returns current status.
     */
    @Transactional(readOnly = true)
    public AnalysisResponse getAnalysis(String gameId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found: " + gameId));

        List<MoveRecord> playerMoves = moveRecordRepository
                .findByGameSessionIdAndIsEngineMoveOrderByMoveNumberAsc(gameId, false);

        if ("not_started".equals(game.getAnalysisStatus()) ||
                "in_progress".equals(game.getAnalysisStatus())) {
            return AnalysisResponse.builder()
                    .gameId(gameId)
                    .analysisStatus(game.getAnalysisStatus())
                    .build();
        }

        // Build move breakdown
        List<AnalysisResponse.MoveSummary> breakdown = playerMoves.stream()
                .map(this::toMoveSummary)
                .collect(Collectors.toList());

        // Top 3 mistakes (highest cp loss, player moves only)
        List<AnalysisResponse.MoveSummary> topMistakes = breakdown.stream()
                .filter(m -> m.getCentipawnLoss() >= 50)
                .sorted(Comparator.comparingInt(AnalysisResponse.MoveSummary::getCentipawnLoss).reversed())
                .limit(3)
                .collect(Collectors.toList());

        // Best move (lowest cp loss, i.e. most accurate)
        AnalysisResponse.MoveSummary bestMove = breakdown.stream()
                .min(Comparator.comparingInt(AnalysisResponse.MoveSummary::getCentipawnLoss))
                .orElse(null);

        // Worst move (highest cp loss)
        AnalysisResponse.MoveSummary worstMove = breakdown.stream()
                .max(Comparator.comparingInt(AnalysisResponse.MoveSummary::getCentipawnLoss))
                .orElse(null);

        // Phase-based accuracy
        List<MoveRecord> openingMoves = playerMoves.stream()
                .filter(m -> m.getMoveNumber() <= 20).collect(Collectors.toList());
        List<MoveRecord> middlegameMoves = playerMoves.stream()
                .filter(m -> m.getMoveNumber() > 20 && m.getMoveNumber() <= 60).collect(Collectors.toList());
        List<MoveRecord> endgameMoves = playerMoves.stream()
                .filter(m -> m.getMoveNumber() > 60).collect(Collectors.toList());

        return AnalysisResponse.builder()
                .gameId(gameId)
                .analysisStatus(game.getAnalysisStatus())
                .overallAccuracy(game.getPlayerAccuracy() != null ? game.getPlayerAccuracy() : 0)
                .openingAccuracy(calculateAccuracy(openingMoves))
                .middlegameAccuracy(calculateAccuracy(middlegameMoves))
                .endgameAccuracy(calculateAccuracy(endgameMoves))
                .brilliantCount(countByClassification(playerMoves, MoveClassification.BRILLIANT))
                .bestCount(countByClassification(playerMoves, MoveClassification.BEST))
                .excellentCount(countByClassification(playerMoves, MoveClassification.EXCELLENT))
                .inaccuracyCount(game.getInaccuracyCount() != null ? game.getInaccuracyCount() : 0)
                .mistakeCount(game.getMistakeCount() != null ? game.getMistakeCount() : 0)
                .blunderCount(game.getBlunderCount() != null ? game.getBlunderCount() : 0)
                .bestMove(bestMove)
                .worstMove(worstMove)
                .topMistakes(topMistakes)
                .moveBreakdown(breakdown)
                .openingName(game.getOpeningName())
                .totalMoves(game.getTotalMoves())
                .aiCoachFeedback(game.getAiCoachFeedback())
                .build();
    }

    // ── Core Analysis Logic ───────────────────────────────────────────────────

    @Transactional
    protected void analyzeGame(String gameId) {
        GameSession game = gameSessionRepository.findById(gameId)
                .orElseThrow(() -> new RuntimeException("Game not found"));

        game.setAnalysisStatus("in_progress");
        gameSessionRepository.save(game);

        // Get all player moves that weren't already evaluated during gameplay
        List<MoveRecord> playerMoves = moveRecordRepository
                .findByGameSessionIdAndIsEngineMoveOrderByMoveNumberAsc(gameId, false);

        if (playerMoves.isEmpty()) {
            game.setAnalysisStatus("completed");
            game.setPlayerAccuracy(100.0);
            gameSessionRepository.save(game);
            return;
        }

        // Re-evaluate any moves that weren't evaluated (shouldn't happen but just in case)
        for (MoveRecord move : playerMoves) {
            if (move.getCentipawnLoss() == null) {
                StockfishService.EvaluationResult eval =
                        stockfishService.evaluatePosition(move.getFenBefore(), 20);
                StockfishService.EvaluationResult evalAfter =
                        stockfishService.evaluatePosition(move.getFenAfter(), 20);

                int cpLoss = Math.max(0, game.getPlayerColor() == PlayerColor.WHITE
                        ? eval.getCentipawns() - evalAfter.getCentipawns()
                        : evalAfter.getCentipawns() - eval.getCentipawns());

                move.setCentipawnLoss(cpLoss);
                move.setBestMove(eval.getBestMove());
                move.setClassification(MoveClassification.classify(cpLoss));
                move.setEvaluationCentipawns(evalAfter.getCentipawns());
                moveRecordRepository.save(move);
            }
        }

        // Calculate overall accuracy (Chess.com formula)
        double accuracy = calculateAccuracy(playerMoves);

        // Count move classifications
        int blunders = countByClassification(playerMoves, MoveClassification.BLUNDER);
        int mistakes = countByClassification(playerMoves, MoveClassification.MISTAKE);
        int inaccuracies = countByClassification(playerMoves, MoveClassification.INACCURACY);
        int bestMoves = countByClassification(playerMoves, MoveClassification.BEST) +
                countByClassification(playerMoves, MoveClassification.BRILLIANT);

        game.setPlayerAccuracy(accuracy);
        game.setBlunderCount(blunders);
        game.setMistakeCount(mistakes);
        game.setInaccuracyCount(inaccuracies);
        game.setBestMoveCount(bestMoves);

        // Get top mistakes for AI feedback
        List<MoveRecord> topMistakes = playerMoves.stream()
                .filter(m -> m.getCentipawnLoss() != null && m.getCentipawnLoss() >= 50)
                .sorted(Comparator.comparingInt(MoveRecord::getCentipawnLoss).reversed())
                .limit(3)
                .collect(Collectors.toList());

        // Request AI coach feedback from Claude
        try {
            String aiFeedback = claudeAIService.generateCoachFeedback(game, playerMoves, topMistakes, accuracy);
            game.setAiCoachFeedback(aiFeedback);
        } catch (Exception e) {
            log.warn("Claude AI feedback failed for game {}: {}", gameId, e.getMessage());
            game.setAiCoachFeedback("Analysis complete. AI coaching feedback is temporarily unavailable.");
        }

        game.setAnalysisStatus("completed");
        gameSessionRepository.save(game);

        log.info("Analysis complete for game {}. Accuracy: {}%, Blunders: {}, Mistakes: {}",
                gameId, String.format("%.1f", accuracy), blunders, mistakes);
    }

    // ── Accuracy Formula ──────────────────────────────────────────────────────

    /**
     * Accuracy formula based on Chess.com's approach:
     * accuracy = mean(2 / (1 + exp(0.004 * cpLoss)) * 100)
     *
     * This maps:
     *  0 cp loss  → 100% accuracy
     *  50 cp loss → ~90% accuracy
     *  100 cp loss → ~82% accuracy
     *  500 cp loss → ~33% accuracy
     */
    private double calculateAccuracy(List<MoveRecord> moves) {
        if (moves.isEmpty()) return 100.0;

        double sum = moves.stream()
                .filter(m -> m.getCentipawnLoss() != null)
                .mapToDouble(m -> {
                    double cpLoss = Math.min(m.getCentipawnLoss(), 1000); // Cap at 1000
                    return 2.0 / (1.0 + Math.exp(0.004 * cpLoss)) * 100.0;
                })
                .sum();

        long count = moves.stream().filter(m -> m.getCentipawnLoss() != null).count();
        return count > 0 ? Math.round(sum / count * 10.0) / 10.0 : 100.0;
    }

    private int countByClassification(List<MoveRecord> moves, MoveClassification target) {
        return (int) moves.stream()
                .filter(m -> target.equals(m.getClassification()))
                .count();
    }

    private AnalysisResponse.MoveSummary toMoveSummary(MoveRecord move) {
        return AnalysisResponse.MoveSummary.builder()
                .moveNumber(move.getMoveNumber())
                .move(move.getMove())
                .bestMove(move.getBestMove())
                .fenBefore(move.getFenBefore())
                .centipawnLoss(move.getCentipawnLoss() != null ? move.getCentipawnLoss() : 0)
                .evaluationAfter(move.getEvaluationCentipawns() != null ? move.getEvaluationCentipawns() : 0)
                .classification(move.getClassification())
                .build();
    }
}