package com.votingapp.auth.identity.entity;

import com.votingapp.auth.identity.enums.IdentityStatus;
import com.votingapp.common.enums.NigerianState;
import jakarta.persistence.*;
import java.time.Instant;
import java.time.LocalDate;
import java.util.UUID;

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

    @Column(name = "app_identity_number", length = 32)
    private String appIdentityNumber;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private IdentityStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "email_verified_at")
    private Instant emailVerifiedAt;

    @Column(name = "email_verification_attempts", nullable = false)
    private int emailVerificationAttempts = 0;

    @Column(name = "review_note", length = 500)
    private String reviewNote;

    @Column(name = "reviewed_by")
    private UUID reviewedBy;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;

    protected IdentityRegistration() {}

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
        this.status = IdentityStatus.PENDING_EMAIL_VERIFICATION;
        this.emailVerificationAttempts = 0;
        this.createdAt = now;
        this.updatedAt = now;
    }

    public void issueIdentityNumber(String value, Instant now) {
        if (this.appIdentityNumber != null) {
            throw new IllegalStateException("App Identity Number already issued");
        }
        this.appIdentityNumber = value;
        this.updatedAt = now;
    }

    public void markEmailVerified(Instant now) {
        if (this.status == IdentityStatus.EMAIL_VERIFIED) return;
        if (this.status != IdentityStatus.PENDING_EMAIL_VERIFICATION) {
            throw new IllegalStateException("Cannot mark email verified from status " + this.status);
        }
        this.status = IdentityStatus.EMAIL_VERIFIED;
        this.emailVerifiedAt = now;
        this.updatedAt = now;
    }

    public void recordFailedVerificationAttempt(Instant now) {
        this.emailVerificationAttempts++;
        this.updatedAt = now;
    }

    public void resetVerificationAttempts(Instant now) {
        this.emailVerificationAttempts = 0;
        this.updatedAt = now;
    }

    /** Support desk: flag as a suspected duplicate. */
    public void flagDuplicate(String note, UUID reviewer, Instant now) {
        if (status == IdentityStatus.REVOKED) {
            throw new IllegalStateException("Identity is revoked");
        }
        this.status = IdentityStatus.FLAGGED_DUPLICATE;
        stampReview(note, reviewer, now);
    }

    /** Support desk: permanently revoke. */
    public void revoke(String note, UUID reviewer, Instant now) {
        this.status = IdentityStatus.REVOKED;
        stampReview(note, reviewer, now);
    }

    /** Support desk: undo a flag/revoke. Goes back to the state the email step had reached. */
    public void restore(String note, UUID reviewer, Instant now) {
        if (status != IdentityStatus.FLAGGED_DUPLICATE && status != IdentityStatus.REVOKED) {
            throw new IllegalStateException("Only flagged or revoked identities can be restored");
        }
        this.status = emailVerifiedAt != null
                ? IdentityStatus.EMAIL_VERIFIED
                : IdentityStatus.PENDING_EMAIL_VERIFICATION;
        stampReview(note, reviewer, now);
    }

    private void stampReview(String note, UUID reviewer, Instant now) {
        this.reviewNote = note;
        this.reviewedBy = reviewer;
        this.reviewedAt = now;
        this.updatedAt = now;
    }

    public String getReviewNote() { return reviewNote; }
    public UUID getReviewedBy() { return reviewedBy; }
    public Instant getReviewedAt() { return reviewedAt; }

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
    public Instant getEmailVerifiedAt() { return emailVerifiedAt; }
    public int getEmailVerificationAttempts() { return emailVerificationAttempts; }
}