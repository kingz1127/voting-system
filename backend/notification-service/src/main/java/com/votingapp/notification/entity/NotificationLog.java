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

import java.time.Instant;
import java.util.UUID;

/**
 * Log entry for one notification attempt.
 *
 * Deliberately does NOT store the notification body. OTPs, password reset
 * links, and similar sensitive content never touch this table.
 */
@Entity
@Table(
        name = "notification_log",
        indexes = {
                @Index(name = "idx_notification_log_recipient", columnList = "recipient"),
                @Index(name = "idx_notification_log_status", columnList = "status"),
                @Index(name = "idx_notification_log_created_at", columnList = "created_at")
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

    @Column(name = "error_message", length = 500)
    private String errorMessage;

    @Column(name = "sent_at")
    private Instant sentAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected NotificationLog() {}

    public NotificationLog(String recipient,
                           NotificationType type,
                           NotificationChannel channel,
                           Instant now) {
        this.recipient = recipient;
        this.type = type;
        this.channel = channel;
        this.status = NotificationStatus.QUEUED;
        this.createdAt = now;
    }

    public void markSent(Instant now) {
        this.status = NotificationStatus.SENT;
        this.sentAt = now;
        this.errorMessage = null;
    }

    public void markFailed(String error, Instant now) {
        this.status = NotificationStatus.FAILED;
        this.errorMessage = error;
    }

    // Getters

    public UUID getId() { return id; }
    public String getRecipient() { return recipient; }
    public NotificationType getType() { return type; }
    public NotificationChannel getChannel() { return channel; }
    public NotificationStatus getStatus() { return status; }
    public String getErrorMessage() { return errorMessage; }
    public Instant getSentAt() { return sentAt; }
    public Instant getCreatedAt() { return createdAt; }
}