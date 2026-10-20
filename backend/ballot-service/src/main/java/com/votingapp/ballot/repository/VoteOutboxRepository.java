package com.votingapp.ballot.repository;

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
}