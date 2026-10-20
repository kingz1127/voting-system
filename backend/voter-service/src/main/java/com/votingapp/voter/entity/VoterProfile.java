package com.votingapp.voter.entity;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.enums.VerificationStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import jakarta.persistence.Version;

import java.time.Instant;
import java.util.UUID;

/**
 * A registered voter profile. Created via POST /voters/me (Batch 5.4) after
 * an admin's review confirms the applicant against identity-service.
 *
 * Jurisdiction (state, LGA, ward) is captured at registration and locked in
 * at verification. It is the authoritative eligibility baseline for ballot
 * generation in Batch 6.
 *
 * user_id refers to a user_account.id in auth-service, with no database FK.
 * app_identity_number refers to an App Identity Number issued by identity-service.
 * Both are cross-service references expressed as UUIDs / opaque strings.
 */
@Entity
@Table(
        name = "voter_profile",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_voter_profile_user_id",
                        columnNames = "user_id"),
                @UniqueConstraint(name = "uk_voter_profile_ain",
                        columnNames = "app_identity_number")
        },
        indexes = {
                @Index(name = "idx_voter_profile_status",
                        columnList = "verification_status"),
                @Index(name = "idx_voter_profile_state",
                        columnList = "registered_state"),
                @Index(name = "idx_voter_profile_state_lga",
                        columnList = "registered_state, registered_lga")
        }
)
public class VoterProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    /** Cross-service reference to auth-service's user_account.id. */
    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    /** Cross-service reference to identity-service's app_identity_number. */
    @Column(name = "app_identity_number", nullable = false, updatable = false, length = 32)
    private String appIdentityNumber;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Enumerated(EnumType.STRING)
    @Column(name = "registered_state", nullable = false, length = 32)
    private NigerianState registeredState;

    @Column(name = "registered_lga", nullable = false, length = 100)
    private String registeredLga;

    @Column(name = "registered_ward", nullable = false, length = 100)
    private String registeredWard;

    @Column(name = "senatorial_district", length = 100)
    private String senatorialDistrict;

    @Column(name = "federal_constituency", length = 100)
    private String federalConstituency;

    @Enumerated(EnumType.STRING)
    @Column(name = "verification_status", nullable = false, length = 32)
    private VerificationStatus verificationStatus;

    @Column(name = "verified_by_admin_id")
    private UUID verifiedByAdminId;

    @Column(name = "verified_at")
    private Instant verifiedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected VoterProfile() {}

    public VoterProfile(UUID userId,
                        String appIdentityNumber,
                        String fullName,
                        NigerianState registeredState,
                        String registeredLga,
                        String registeredWard,
                        Instant now) {
        if (userId == null) {
            throw new IllegalArgumentException("userId is required");
        }
        if (appIdentityNumber == null || appIdentityNumber.isBlank()) {
            throw new IllegalArgumentException("appIdentityNumber is required");
        }
        if (fullName == null || fullName.isBlank()) {
            throw new IllegalArgumentException("fullName is required");
        }
        if (registeredState == null) {
            throw new IllegalArgumentException("registeredState is required");
        }
        if (registeredLga == null || registeredLga.isBlank()) {
            throw new IllegalArgumentException("registeredLga is required");
        }
        if (registeredWard == null || registeredWard.isBlank()) {
            throw new IllegalArgumentException("registeredWard is required");
        }
        this.userId = userId;
        this.appIdentityNumber = appIdentityNumber.trim();
        this.fullName = fullName.trim();
        this.registeredState = registeredState;
        this.registeredLga = registeredLga.trim();
        this.registeredWard = registeredWard.trim();
        this.verificationStatus = VerificationStatus.PENDING_VERIFICATION;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // Getters

    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getAppIdentityNumber() { return appIdentityNumber; }
    public String getFullName() { return fullName; }
    public NigerianState getRegisteredState() { return registeredState; }
    public String getRegisteredLga() { return registeredLga; }
    public String getRegisteredWard() { return registeredWard; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public UUID getVerifiedByAdminId() { return verifiedByAdminId; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public String getSenatorialDistrict() { return senatorialDistrict; }
    public String getFederalConstituency() { return federalConstituency; }

    // State transitions

    public void approve(UUID verifierId, Instant now) {
        if (this.verificationStatus != VerificationStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException(
                    "Cannot approve a voter in status " + this.verificationStatus);
        }
        if (verifierId == null) {
            throw new IllegalArgumentException("verifierId is required");
        }
        this.verificationStatus = VerificationStatus.APPROVED;
        this.verifiedByAdminId = verifierId;
        this.verifiedAt = now;
        this.updatedAt = now;
    }

    public void reject(UUID verifierId, String reason, Instant now) {
        if (this.verificationStatus != VerificationStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException(
                    "Cannot reject a voter in status " + this.verificationStatus);
        }
        if (verifierId == null) {
            throw new IllegalArgumentException("verifierId is required");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required for rejection");
        }
        if (reason.length() > 500) {
            throw new IllegalArgumentException("Reason must be at most 500 characters");
        }
        this.verificationStatus = VerificationStatus.REJECTED;
        this.verifiedByAdminId = verifierId;
        this.verifiedAt = now;
        this.rejectionReason = reason.trim();
        this.updatedAt = now;
    }

    /**
     * Sets the derived senatorial district and federal constituency. Both
     * are nullable — if the LGA has no mapping, they remain null and the
     * voter is eligible for President/Governor/Chairman/Councillor races
     * only. Senate and House of Reps races are omitted from their ballot.
     */
    public void setDerivedDistricts(String senatorialDistrict,
                                    String federalConstituency,
                                    Instant now) {
        this.senatorialDistrict = senatorialDistrict;
        this.federalConstituency = federalConstituency;
        this.updatedAt = now;
    }
}