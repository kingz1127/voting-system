package com.votingapp.auth.identity.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(
        name = "email_verification_token",
        indexes = @Index(name = "idx_email_verification_identity_active", columnList = "identity_id")
)
public class EmailVerificationToken {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "identity_id", nullable = false, updatable = false)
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

    public EmailVerificationToken(IdentityRegistration identity, String tokenHash, Instant expiresAt, Instant now) {
        this.identity = identity;
        this.tokenHash = tokenHash;
        this.expiresAt = expiresAt;
        this.attempts = 0;
        this.createdAt = now;
    }

    public void consume(Instant now) {
        this.consumedAt = now;
    }

    public void incrementAttempts() {
        this.attempts++;
    }

    public boolean isExpired(Instant now) {
        return now.isAfter(this.expiresAt);
    }

    public UUID getId() { return id; }
    public IdentityRegistration getIdentity() { return identity; }
    public String getTokenHash() { return tokenHash; }
    public Instant getExpiresAt() { return expiresAt; }
    public Instant getConsumedAt() { return consumedAt; }
    public int getAttempts() { return attempts; }
    public Instant getCreatedAt() { return createdAt; }
}