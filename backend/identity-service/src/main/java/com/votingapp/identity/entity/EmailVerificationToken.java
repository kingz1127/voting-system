package com.votingapp.identity.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.ForeignKey;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.UUID;

/**
 * A single email verification OTP.
 *
 * <p>Only the SHA-256 hash of the OTP is stored. The plaintext leaves this
 * service only in the notification.requested event, and only as a member of
 * templateData (see Scope C for the fix to remove OTPs from Kafka entirely).
 *
 * <p>Single-use: consumed_at is set on successful verification. A new OTP
 * consumed the previous one in the same transaction — see the partial unique
 * index in V2.
 *
 * <p>Attempts count is stored on both this table and on
 * IdentityRegistration.email_verification_attempts. The former is per-token
 * (5 wrong guesses on this token invalidate it); the latter is per-identity
 * (across all tokens, for rate limiting / abuse detection). Both must be
 * checked.
 */
@Entity
@Table(
        name = "email_verification_token",
        indexes = @Index(
                name = "idx_email_verification_identity_active",
                columnList = "identity_id"
        )
)
public class EmailVerificationToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "identity_id", nullable = false, updatable = false,
            foreignKey = @ForeignKey(name = "fk_email_verification_identity"))
    private IdentityRegistration identity;

    @Column(name = "token_hash", nullable = false, length = 128)
    private String tokenHash;

    @Column(name = "expires_at", nullable = false)
    private Instant expiresAt;

    @Column(name = "consumed_at")
    private Instant consumedAt;

    @Column(name = "attempts", nullable = false)
    private int attempts;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected EmailVerificationToken() {}

    public EmailVerificationToken(IdentityRegistration identity,
                                  String tokenHash,
                                  Instant expiresAt,
                                  Instant now) {
        if (tokenHash == null || tokenHash.isBlank()) {
            throw new IllegalArgumentException("tokenHash is required");
        }
        this.identity = identity;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.attempts = 0;
        this.createdAt = now;
    }

    public void consume(Instant now) {
        if (this.consumedAt != null) {
            throw new IllegalStateException("Token already consumed");
        }
        this.consumedAt = now;
    }

    public void incrementAttempts() {
        this.attempts++;
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(this.expiresAt);
    }

    public boolean isConsumed() {
        return this.consumedAt != null;
    }

    public UUID getId() { return id; }
    public IdentityRegistration getIdentity() { return identity; }
    public String getTokenHash() { return tokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConsumedAt() { return consumedAt; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
}