package com.chessengine.repository;

import com.chessengine.enums.GameStatus;
import com.chessengine.model.User;
import com.chessengine.model.GameSession;   // ← ADD THIS

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface GameSessionRepository extends JpaRepository<GameSession, String> {
    Optional<GameSession> findByUserAndStatus(User user, GameStatus status);
    List<GameSession> findByStatus(GameStatus status);
    Page<GameSession> findByUserOrderByCreatedAtDesc(User user, Pageable pageable);

    // Atomic: only marks TIMEOUT if the game is still IN_PROGRESS.
    // Returns 1 if the update happened, 0 if another transaction already changed status.
    @Modifying
    @Query("UPDATE GameSession g SET g.status = com.chessengine.enums.GameStatus.TIMEOUT, " +
           "g.winner = :winner, g.terminationReason = 'timeout', g.endedAt = :endedAt, " +
           "g.clockStartedAt = null " +
           "WHERE g.id = :id AND g.status = com.chessengine.enums.GameStatus.IN_PROGRESS")
    int timeoutIfActive(@Param("id") String id,
                        @Param("winner") String winner,
                        @Param("endedAt") LocalDateTime endedAt);

    @Query("SELECT COUNT(g) FROM GameSession g WHERE g.user = :user AND g.winner = 'player'")
    long countWins(@Param("user") User user);

    @Query("SELECT AVG(g.playerAccuracy) FROM GameSession g WHERE g.user = :user AND g.playerAccuracy IS NOT NULL")
    Double getAverageAccuracy(@Param("user") User user);
}