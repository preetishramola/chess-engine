package com.chessengine.repository;

import com.chessengine.model.MoveRecord;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface MoveRecordRepository extends JpaRepository<MoveRecord, Long> {

    List<MoveRecord> findByGameSessionIdOrderByMoveNumberAsc(String gameSessionId);

    List<MoveRecord> findByGameSessionIdAndIsEngineMoveOrderByMoveNumberAsc(
            String gameSessionId, boolean isEngineMove);

    int countByGameSessionId(String gameSessionId);
}
