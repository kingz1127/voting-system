package com.votingapp.election.repository;

import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.enums.ElectionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

public interface ElectionCycleRepository extends JpaRepository<ElectionCycle, UUID> {

    List<ElectionCycle> findByStatus(ElectionStatus status);

    /** Elections that should be ACTIVE at the given instant (start has passed, end has not). */
    @Query("""
            SELECT e FROM ElectionCycle e
            WHERE e.status = 'SCHEDULED'
              AND e.startDateTime <= :now
              AND e.endDateTime > :now
            """)
    List<ElectionCycle> findScheduledToActivate(@Param("now") Instant now);

    /** Elections that should be CLOSED at the given instant (end has passed). */
    @Query("""
            SELECT e FROM ElectionCycle e
            WHERE (e.status = 'SCHEDULED' OR e.status = 'ACTIVE')
              AND e.endDateTime <= :now
            """)
    List<ElectionCycle> findDueForClosure(@Param("now") Instant now);

    /**
     * Atomic bulk close: transitions all ACTIVE cycles whose end time has
     * passed to CLOSED, in a single UPDATE statement. Safe to run on multiple
     * instances concurrently — the WHERE clause is idempotent (running it twice
     * does not re-close already-closed cycles).
     *
     * Returns the number of rows affected.
     */
    @Modifying
    @Query("""
            UPDATE ElectionCycle e
            SET e.status = 'CLOSED',
                e.updatedAt = :now
            WHERE e.status = 'ACTIVE'
              AND e.endDateTime <= :now
            """)
    int closeDueActiveElections(@Param("now") Instant now);

    /**
     * Atomic bulk activate: transitions SCHEDULED cycles whose start time
     * has passed (and end time has not) to ACTIVE.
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
}