package com.chessengine.service;

import com.chessengine.enums.GameStatus;
import com.chessengine.model.GameSession;
import com.chessengine.repository.GameSessionRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;

@Service
@RequiredArgsConstructor
@Slf4j
public class TimerService {

    private final GameSessionRepository gameSessionRepository;
    private final AnalysisService analysisService;

    public void startClock(GameSession game) {
        game.setClockStartedAt(LocalDateTime.now());
    }

    public long stopAndSwitch(GameSession game) {
        long elapsed = game.getElapsedSinceClockStart();

        if (game.isPlayerTurn()) {
            long remaining = Math.max(0, game.getPlayerTimeRemainingMs() - elapsed);
            game.setPlayerTimeRemainingMs(remaining);
        } else {
            long remaining = Math.max(0, game.getEngineTimeRemainingMs() - elapsed);
            game.setEngineTimeRemainingMs(remaining);
        }

        game.setCurrentTurn(game.getCurrentTurn().opposite());
        game.setClockStartedAt(LocalDateTime.now());

        return elapsed;
    }

    public boolean isTimedOut(GameSession game) {
        if (game.getStatus() != GameStatus.IN_PROGRESS) return false;
        if (game.getClockStartedAt() == null) return false;

        long elapsed = game.getElapsedSinceClockStart();

        if (game.isPlayerTurn()) {
            return (game.getPlayerTimeRemainingMs() - elapsed) <= 0;
        } else {
            return (game.getEngineTimeRemainingMs() - elapsed) <= 0;
        }
    }

    public ClockSnapshot getSnapshot(GameSession game) {
        return ClockSnapshot.builder()
                .playerTimeMs(game.getLivePlayerTimeMs())
                .engineTimeMs(game.getLiveEngineTimeMs())
                .build();
    }

    @Scheduled(fixedDelay = 5000)
    @Transactional
    public void checkForTimeouts() {
        List<GameSession> activeGames = gameSessionRepository.findByStatus(GameStatus.IN_PROGRESS);
        for (GameSession game : activeGames) {
            if (isTimedOut(game)) {
                handleTimeout(game);
            }
        }
    }

    private void handleTimeout(GameSession game) {
        log.info("Timeout detected in game {}, active player: {}", game.getId(), game.getCurrentTurn());

        boolean isPlayerTimeout = game.isPlayerTurn();
        String winner = isPlayerTimeout ? "engine" : "player";

        // Atomic conditional update — only succeeds if the game is still IN_PROGRESS.
        // Returns 0 if makeMove already committed a state change (e.g. checkmate on the same move),
        // which prevents a phantom timeout from overriding a valid game result.
        int updated = gameSessionRepository.timeoutIfActive(game.getId(), winner, LocalDateTime.now());
        if (updated == 0) {
            log.debug("Game {} status already changed by another transaction, skipping timeout", game.getId());
            return;
        }

        // Zero out the timed-out side's clock in the entity so the next DB read is consistent
        if (isPlayerTimeout) {
            game.setPlayerTimeRemainingMs(0);
        } else {
            game.setEngineTimeRemainingMs(0);
        }

        log.info("Game {} ended by timeout. Winner: {}", game.getId(), winner);

        // Trigger async post-game analysis (same as GameService.endGame)
        analysisService.triggerAnalysis(game.getId());
    }

    // ── Clock Snapshot ────────────────────────────────────────────────────────

    @lombok.Builder
    @lombok.Data
    public static class ClockSnapshot {
        private long playerTimeMs;
        private long engineTimeMs;

        public long getPlayerTimeSecs() { return playerTimeMs / 1000; }
        public long getEngineTimeSecs() { return engineTimeMs / 1000; }
    }
}
