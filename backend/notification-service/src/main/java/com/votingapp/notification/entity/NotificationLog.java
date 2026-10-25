package com.votingapp.notification.entity;

import com.votingapp.notification.enums.NotificationChannel;
import com.votingapp.notification.enums.NotificationStatus;
import com.votingapp.notification.enums.NotificationType;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * Log entry for one notification dispatch attempt.
 *
 * <p>Deliberately does NOT store the notification body. OTPs, password reset
 * links, and similar sensitive content never touch this table.
 *
 * <p>Retry pipeline: a notification in RETRY_SCHEDULED status with
 * nextRetryAt <= now is picked up by RetryScheduler and re-dispatched. The
 * attemptCount field increments on every attempt. Once attemptCount reaches
 * maxAttempts, the notification transitions to FAILED and no further retry
 * is attempted.
 *
 * <p>failureCategory distinguishes transient failures (network blip, 4xx
 * provider error, temporary rate limit) from permanent ones (invalid
 * recipient, bad credentials, sender not verified). Permanent failures skip
 * the retry pipeline entirely.
 */
@Entity
@Table(
        name = "notification_log",
        indexes = {
                @Index(name = "idx_notification_log_recipient", columnList = "recipient"),
                @Index(name = "idx_notification_log_status", columnList = "status"),
                @Index(name = "idx_notification_log_created_at", columnList = "created_at"),
                @Index(name = "idx_notification_log_next_retry", columnList = "status, next_retry_at")
        }
)
public class NotificationLog {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "recipient", nullable = false, length = 320)
    private String recipient;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 64)
    private NotificationType type;

    @Enumerated(EnumType.STRING)
    @Column(name = "channel", nullable = false, length = 32)
    private NotificationChannel channel;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private NotificationStatus status;

    @Column(name = "attempt_count", nullable = false)
    private int attemptCount;

    @Column(name = "max_attempts", nullable = false)
    private int maxAttempts;

    @Column(name = "failure_category", length = 32)
    private String failureCategory;

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "provider_message_id", length = 200)
    private String providerMessageId;

    @Column(name = "next_retry_at")
    private Instant nextRetryAt;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "last_attempt_at")
    private Instant lastAttemptAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    /**
     * Optimistic locking. The retry scheduler and any concurrent dispatch
     * attempt on the same row will fail one of them rather than silently
     * double-dispatch.
     */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected NotificationLog() {}

    public NotificationLog(String recipient,
                           NotificationType type,
                           NotificationChannel channel,
                           int maxAttempts,
                           Instant now) {
        if (maxAttempts < 1) {
            throw new IllegalArgumentException("maxAttempts must be >= 1");
        }
        this.recipient = recipient;
        this.type = type;
        this.channel = channel;
        this.status = NotificationStatus.PENDING;
        this.attemptCount = 0;
        this.maxAttempts = maxAttempts;
        this.createdAt = now;
    }

    public void markProcessing(Instant now) {
        this.status = NotificationStatus.PROCESSING;
        this.lastAttemptAt = now;
        this.attemptCount++;
    }

    public void markAcceptedByProvider(String providerMessageId, Instant now) {
        this.status = NotificationStatus.ACCEPTED_BY_PROVIDER;
        this.providerMessageId = providerMessageId;
        this.sentAt = now;
        this.errorMessage = null;
        this.failureCategory = null;
        this.nextRetryAt = null;
    }

    public void markRetryScheduled(String failureCategory, String error, Instant nextRetryAt) {
        this.status = NotificationStatus.RETRY_SCHEDULED;
        this.failureCategory = failureCategory;
        this.errorMessage = truncate(error);
        this.nextRetryAt = nextRetryAt;
    }

    public void markFailed(String failureCategory, String error, Instant now) {
        this.status = NotificationStatus.FAILED;
        this.failureCategory = failureCategory;
        this.errorMessage = truncate(error);
        this.nextRetryAt = null;
        this.lastAttemptAt = now;
    }

    public boolean canRetry() {
        return attemptCount < maxAttempts;
    }

    private static String truncate(String s) {
        if (s == null) return null;
        return s.length() > 500 ? s.substring(0, 500) : s;
    }

    // Getters omitted for brevity in this message — will be included in the full file.
    // (id, recipient, type, channel, status, attemptCount, maxAttempts,
    //  failureCategory, errorMessage, providerMessageId, nextRetryAt, sentAt,
    //  lastAttemptAt, createdAt, version)
}