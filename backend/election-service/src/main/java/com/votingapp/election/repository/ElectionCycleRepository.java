package com.votingapp.election.repository;

import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.enums.ElectionStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ElectionCycleRepository extends JpaRepository<ElectionCycle, UUID> {

    List<ElectionCycle> findByStatus(ElectionStatus status);

    Page<ElectionCycle> findByStatus(ElectionStatus status, Pageable pageable);

    /**
     * Atomic bulk activate: transitions SCHEDULED cycles whose start has
     * passed (and end has not) to ACTIVE. Returns the number of rows
     * affected. Safe to run on multiple instances concurrently.
     */
    @Modifying
    @Query("""
            UPDATE ElectionCycle e
            SET e.status = 'ACTIVE',
                e.updatedAt = :now
            WHERE e.status = 'SCHEDULED'
              AND e.startDateTime <= :now
              AND e.endDateTime > :now
            """)
    int activateScheduledElections(@Param("now") Instant now);

    /**
     * Atomic bulk close: transitions ACTIVE cycles whose end has passed to
     * CLOSED, recording the closure metadata (closedAt, closureKind). Safe
     * for concurrent multi-instance execution.
     */
    @Modifying
    @Query("""
            UPDATE ElectionCycle e
            SET e.status = 'CLOSED',
                e.closedAt = :now,
                e.closureKind = 'SCHEDULED',
                e.updatedAt = :now
            WHERE e.status = 'ACTIVE'
              AND e.endDateTime <= :now
            """)
    int closeDueActiveElections(@Param("now") Instant now);

    /**
     * Ids of ACTIVE cycles whose end time has passed. Read BEFORE the bulk
     * close so the service knows which cycles to publish "closed" events for.
     */
    @Query("""
            SELECT e.id FROM ElectionCycle e
            WHERE e.status = 'ACTIVE'
              AND e.endDateTime <= :now
            """)
    List<UUID> findDueActiveIds(@Param("now") Instant now);
}
