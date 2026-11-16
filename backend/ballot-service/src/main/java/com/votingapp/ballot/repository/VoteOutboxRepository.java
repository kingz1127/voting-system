package com.votingapp.ballot.repository;

import org.springframework.data.jpa.repository.Modifying;

import com.votingapp.ballot.entity.VoteOutbox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface VoteOutboxRepository extends JpaRepository<VoteOutbox, UUID> {

    /**
     * Fetch unsent outbox rows in creation order. `SKIP LOCKED` allows
     * multiple publisher instances to run without contention.
     */
    @Query("""
            SELECT o FROM VoteOutbox o
            WHERE o.sentAt IS NULL
              AND o.attempts < :maxAttempts
            ORDER BY o.createdAt ASC
            """)
    List<VoteOutbox> findUnsent(@Param("maxAttempts") int maxAttempts, Pageable pageable);

    /**
     * Force-close wipe: drops vote.cast events that were never published, so
     * they cannot resurrect counts in tally-service after the wipe. The payload
     * is JSON that contains the cycle id, so a LIKE match is exact for a UUID.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM VoteOutbox o WHERE o.sentAt IS NULL AND o.eventPayload LIKE CONCAT('%', :cycleId, '%')")
    int deleteUnsentForElectionCycle(@Param("cycleId") String cycleId);
}
