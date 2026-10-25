package com.votingapp.identity.entity;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.identity.enums.IdentityStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

/**
 * The stored record of an issued App Identity Number.
 *
 * LGA is a free-form String, not an enum. There are 774 LGAs in Nigeria and
 * they are not a closed set this project controls. Validation of LGA codes
 * is a separate concern tracked as IDENT-LGA-01. Ward is not stored here
 * because identity issuance is only about the person; ward belongs to voter
 * registration.
 */
@Entity
@Table(
        name = "identity_registration",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_identity_app_identity_number",
                columnNames = "app_identity_number"
        )
)
public class IdentityRegistration {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(name = "date_of_birth", nullable = false)
    private LocalDate dateOfBirth;

    @Enumerated(EnumType.STRING)
    @Column(name = "state_of_origin", nullable = false, length = 32)
    private NigerianState stateOfOrigin;

    @Column(name = "lga_of_origin", nullable = false, length = 100)
    private String lgaOfOrigin;

    @Enumerated(EnumType.STRING)
    @Column(name = "state_of_residence", nullable = false, length = 32)
    private NigerianState stateOfResidence;

    @Column(name = "email", nullable = false, length = 320)
    private String email;

    @Column(name = "selfie_ref", nullable = false, length = 500)
    private String selfieRef;

    /**
     * The issued App Identity Number.
     * Nullable until issuance. Unique when present.
     * Format is defined by IdentityRegistrationServiceImpl.
     */
    @Column(name = "app_identity_number", length = 32)
    private String appIdentityNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private IdentityStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /**
     * Optimistic-locking guard.
     * Two concurrent issuance attempts on the same row will fail one of them
     * rather than silently overwrite.
     */
    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "email_verification_attempts", nullable = false)
    private int emailVerificationAttempts = 0;

    /** Required by JPA. */
    protected IdentityRegistration() {
    }

    public IdentityRegistration(String fullName,
                                LocalDate dateOfBirth,
                                NigerianState stateOfOrigin,
                                String lgaOfOrigin,
                                NigerianState stateOfResidence,
                                String email,
                                String selfieRef,
                                Instant now) {
        this.fullName = fullName;
        this.dateOfBirth = dateOfBirth;
        this.stateOfOrigin = stateOfOrigin;
        this.lgaOfOrigin = lgaOfOrigin;
        this.stateOfResidence = stateOfResidence;
        this.email = email;
        this.selfieRef = selfieRef;
        this.status = IdentityStatus.PENDING_EMAIL_VERIFICATION;  // ← was ACTIVE
        this.emailVerificationAttempts = 0;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void issueIdentityNumber(String value, Instant now) {
        if (this.appIdentityNumber != null) {
            throw new IllegalStateException("App Identity Number already issued for this registration");
        }
        this.appIdentityNumber = value;
        this.updatedAt = now;
    }

    public void setStatus(IdentityStatus status, Instant now) {
        if (status == null) {
            throw new IllegalArgumentException("status is required");
        }
        this.status = status;
        this.updatedAt = now;
    }

    /**
     * Marks the identity as email-verified. Idempotent only in the sense
     * that a second call throws — the state machine forbids re-verifying.
     *
     * @throws IllegalStateException if the current status is not
     *         PENDING_EMAIL_VERIFICATION or EMAIL_VERIFIED.
     */
    public void markEmailVerified(Instant now) {
        if (this.status == IdentityStatus.EMAIL_VERIFIED) {
            return;  // idempotent
        }
        if (this.status != IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            throw new IllegalStateException(
                    "Cannot mark email verified from status " + this.status);
        }
        this.status = IdentityStatus.EMAIL_VERIFIED;
        this.emailVerifiedAt = now;
        this.updatedAt = now;
    }

    /**
     * Records a failed verification attempt. Called from the service
     * before throwing the invalid-OTP error, so the attempt count
     * persists even if the exception handler commits nothing else.
     */
    public void recordFailedVerificationAttempt(Instant now) {
        this.emailVerificationAttempts++;
        this.updatedAt = now;
    }

    public void resetVerificationAttempts(Instant now) {
        this.emailVerificationAttempts = 0;
        this.updatedAt = now;
    }

    // Getters

    public UUID getId() { return id; }
    public String getFullName() { return fullName; }
    public LocalDate getDateOfBirth() { return dateOfBirth; }
    public NigerianState getStateOfOrigin() { return stateOfOrigin; }
    public String getLgaOfOrigin() { return lgaOfOrigin; }
    public NigerianState getStateOfResidence() { return stateOfResidence; }
    public String getEmail() { return email; }
    public String getSelfieRef() { return selfieRef; }
    public String getAppIdentityNumber() { return appIdentityNumber; }
    public IdentityStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public int getEmailVerificationAttempts() { return emailVerificationAttempts; }
}