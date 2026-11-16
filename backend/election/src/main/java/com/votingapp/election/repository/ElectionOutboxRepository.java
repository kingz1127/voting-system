package com.votingapp.election.repository;

import com.votingapp.election.entity.ElectionOutbox;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface ElectionOutboxRepository extends JpaRepository<ElectionOutbox, UUID> {

    @Query("""
            SELECT o FROM ElectionOutbox o
            WHERE o.sentAt IS NULL
              AND o.attempts < :maxAttempts
            ORDER BY o.createdAt ASC
            """)
    List<ElectionOutbox> findUnsent(@Param("maxAttempts") int maxAttempts, Pageable pageable);
}
