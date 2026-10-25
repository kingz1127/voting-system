package com.votingapp.notification.repository;

import com.votingapp.notification.entity.NotificationLog;
import com.votingapp.notification.enums.NotificationStatus;
import org.springframework.data.domain.Limit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface NotificationLogRepository extends JpaRepository<NotificationLog, UUID> {

    /**
     * Rows scheduled for retry whose next attempt is due. Bounded by `limit`
     * so a large backlog cannot overwhelm a single scheduler tick — the
     * scheduler runs on a fixed interval and processes at most this many
     * per tick. Combined with optimistic locking this prevents the scheduler
     * from thrashing.
     */
    @Query("""
            SELECT n FROM NotificationLog n
            WHERE n.status = :status
              AND n.nextRetryAt <= :now
            ORDER BY n.nextRetryAt ASC
            """)
    List<NotificationLog> findDueForRetry(
            @Param("status") NotificationStatus status,
            @Param("now") Instant now,
            Limit limit);

    /**
     * Idempotency lookup: has this exact dispatch already succeeded? Used by
     * NotificationDispatcherImpl to avoid double-sending if the same event
     * arrives twice from Kafka.
     *
     * <p>Note: the requestId (not recipient) is the idempotency key. Two
     * legitimate dispatches to the same recipient (e.g., OTP then voter ID)
     * are distinct events and both must be sent.
     */
    Optional<NotificationLog> findById(UUID id);

    /**
     * Count of recent dispatches for a given recipient. Used by the future
     * rate-limiter (Scope C). Not used in Scope B; here for structural
     * completeness so the query plan is documented.
     */
    @Query("""
            SELECT COUNT(n) FROM NotificationLog n
            WHERE n.recipient = :recipient
              AND n.createdAt >= :since
            """)
    long countRecentByRecipient(
            @Param("recipient") String recipient,
            @Param("since") Instant since);
}