//package com.votingapp.voter.entity;
//
//import com.votingapp.common.enums.NigerianState;
//import com.votingapp.voter.enums.VerificationStatus;
//import jakarta.persistence.Column;
//import jakarta.persistence.Entity;
//import jakarta.persistence.EnumType;
//import jakarta.persistence.Enumerated;
//import jakarta.persistence.GeneratedValue;
//import jakarta.persistence.GenerationType;
//import jakarta.persistence.Id;
//import jakarta.persistence.Index;
//import jakarta.persistence.Table;
//import jakarta.persistence.UniqueConstraint;
//import jakarta.persistence.Version;
//
//import java.time.Instant;
//import java.util.UUID;
//
//@Entity
//@Table(
//        name = "voter_profile",
//        uniqueConstraints = {
//                @UniqueConstraint(name = "uk_voter_profile_user_id", columnNames = "user_id"),
//                @UniqueConstraint(name = "uk_voter_profile_ain", columnNames = "app_identity_number"),
//                @UniqueConstraint(name = "uk_voter_profile_voter_id", columnNames = "voter_id")
//        },
//        indexes = {
//                @Index(name = "idx_voter_profile_status", columnList = "verification_status"),
//                @Index(name = "idx_voter_profile_voter_id", columnList = "voter_id"),
//                @Index(name = "idx_voter_profile_state", columnList = "registered_state"),
//                @Index(name = "idx_voter_profile_state_lga", columnList = "registered_state, registered_lga"),
//                @Index(name = "idx_voter_profile_duplicate", columnList = "is_duplicate_suspect"),
//                @Index(name = "idx_voter_profile_name_state", columnList = "registered_state, full_name")
//        }
//)
//public class VoterProfile {
//
//    @Id
//    @GeneratedValue(strategy = GenerationType.UUID)
//    @Column(name = "id", nullable = false, updatable = false)
//    private UUID id;
//
//    @Column(name = "user_id", nullable = false, updatable = false)
//    private UUID userId;
//
//    @Column(name = "app_identity_number", nullable = false, updatable = false, length = 32)
//    private String appIdentityNumber;
//
//    @Column(name = "voter_id", length = 32)
//    private String voterId;
//
//    @Column(name = "full_name", nullable = false, length = 200)
//    private String fullName;
//
//    @Enumerated(EnumType.STRING)
//    @Column(name = "registered_state", nullable = false, length = 32)
//    private NigerianState registeredState;
//
//    @Column(name = "registered_lga", nullable = false, length = 100)
//    private String registeredLga;
//
//    @Column(name = "registered_ward", nullable = false, length = 100)
//    private String registeredWard;
//
//    @Column(name = "senatorial_district", length = 100)
//    private String senatorialDistrict;
//
//    @Column(name = "federal_constituency", length = 100)
//    private String federalConstituency;
//
//    @Enumerated(EnumType.STRING)
//    @Column(name = "verification_status", nullable = false, length = 32)
//    private VerificationStatus verificationStatus;
//
//    @Column(name = "verified_by_admin_id")
//    private UUID verifiedByAdminId;
//
//    @Column(name = "verified_at")
//    private Instant verifiedAt;
//
//    @Column(name = "rejection_reason", length = 500)
//    private String rejectionReason;
//
//    // ── Anti-Fraud Quality Control Fields ──
//    @Column(name = "is_duplicate_suspect", nullable = false)
//    private boolean isDuplicateSuspect = false;
//
//    @Column(name = "duplicate_risk_score")
//    private Double duplicateRiskScore = 0.0;
//
//    @Column(name = "suspected_original_id")
//    private UUID suspectedOriginalId;
//
//    @Column(name = "suspected_original_voter_id", length = 64)
//    private String suspectedOriginalVoterId;
//
//    @Column(name = "duplicate_reason", length = 500)
//    private String duplicateReason;
//
//    @Column(name = "created_at", nullable = false, updatable = false)
//    private Instant createdAt;
//
//    @Column(name = "updated_at", nullable = false)
//    private Instant updatedAt;
//
//    @Version
//    @Column(name = "version", nullable = false)
//    private long version;
//
//    protected VoterProfile() {}
//
//    public VoterProfile(UUID userId,
//                        String appIdentityNumber,
//                        String fullName,
//                        NigerianState registeredState,
//                        String registeredLga,
//                        String registeredWard,
//                        Instant now) {
//        if (userId == null) throw new IllegalArgumentException("userId is required");
//        if (appIdentityNumber == null || appIdentityNumber.isBlank()) throw new IllegalArgumentException("appIdentityNumber is required");
//        if (fullName == null || fullName.isBlank()) throw new IllegalArgumentException("fullName is required");
//        if (registeredState == null) throw new IllegalArgumentException("registeredState is required");
//        if (registeredLga == null || registeredLga.isBlank()) throw new IllegalArgumentException("registeredLga is required");
//        if (registeredWard == null || registeredWard.isBlank()) throw new IllegalArgumentException("registeredWard is required");
//        this.userId = userId;
//        this.appIdentityNumber = appIdentityNumber.trim();
//        this.fullName = fullName.trim();
//        this.registeredState = registeredState;
//        this.registeredLga = registeredLga.trim();
//        this.registeredWard = registeredWard.trim();
//        this.verificationStatus = VerificationStatus.PENDING_VERIFICATION;
//        this.isDuplicateSuspect = false;
//        this.duplicateRiskScore = 0.0;
//        this.createdAt = now;
//        this.updatedAt = now;
//    }
//
//    // Getters
//    public UUID getId() { return id; }
//    public UUID getUserId() { return userId; }
//    public String getAppIdentityNumber() { return appIdentityNumber; }
//    public String getVoterId() { return voterId; }
//    public String getFullName() { return fullName; }
//    public NigerianState getRegisteredState() { return registeredState; }
//    public String getRegisteredLga() { return registeredLga; }
//    public String getRegisteredWard() { return registeredWard; }
//    public VerificationStatus getVerificationStatus() { return verificationStatus; }
//    public UUID getVerifiedByAdminId() { return verifiedByAdminId; }
//    public Instant getVerifiedAt() { return verifiedAt; }
//    public String getRejectionReason() { return rejectionReason; }
//    public boolean isDuplicateSuspect() { return isDuplicateSuspect; }
//    public Double getDuplicateRiskScore() { return duplicateRiskScore; }
//    public UUID getSuspectedOriginalId() { return suspectedOriginalId; }
//    public String getSuspectedOriginalVoterId() { return suspectedOriginalVoterId; }
//    public String getDuplicateReason() { return duplicateReason; }
//    public Instant getCreatedAt() { return createdAt; }
//    public Instant getUpdatedAt() { return updatedAt; }
//    public long getVersion() { return version; }
//    public String getSenatorialDistrict() { return senatorialDistrict; }
//    public String getFederalConstituency() { return federalConstituency; }
//
//    // Mutator for Anti-Fraud Flagging
//    public void flagAsDuplicateSuspect(double riskScore,
//                                       UUID suspectedOriginalId,
//                                       String suspectedOriginalVoterId,
//                                       String reason,
//                                       Instant now) {
//        this.isDuplicateSuspect = true;
//        this.duplicateRiskScore = riskScore;
//        this.suspectedOriginalId = suspectedOriginalId;
//        this.suspectedOriginalVoterId = suspectedOriginalVoterId;
//        this.duplicateReason = reason;
//        this.updatedAt = now;
//    }
//
//    // State transitions
//    public void approve(UUID verifierId, String voterId, Instant now) {
//        if (this.verificationStatus != VerificationStatus.PENDING_VERIFICATION) {
//            throw new IllegalStateException("Cannot approve a voter in status " + this.verificationStatus);
//        }
//        if (verifierId == null) throw new IllegalArgumentException("verifierId is required");
//        if (voterId == null || voterId.isBlank()) throw new IllegalArgumentException("voterId is required");
//        this.verificationStatus = VerificationStatus.APPROVED;
//        this.verifiedByAdminId = verifierId;
//        this.voterId = voterId.trim();
//        this.verifiedAt = now;
//        this.updatedAt = now;
//    }
//
//    public void reject(UUID verifierId, String reason, Instant now) {
//        if (this.verificationStatus != VerificationStatus.PENDING_VERIFICATION) {
//            throw new IllegalStateException("Cannot reject a voter in status " + this.verificationStatus);
//        }
//        if (verifierId == null) throw new IllegalArgumentException("verifierId is required");
//        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("A reason is required for rejection");
//        if (reason.length() > 500) throw new IllegalArgumentException("Reason must be at most 500 characters");
//        this.verificationStatus = VerificationStatus.REJECTED;
//        this.verifiedByAdminId = verifierId;
//        this.verifiedAt = now;
//        this.rejectionReason = reason.trim();
//        this.updatedAt = now;
//    }
//
//    public void setDerivedDistricts(String senatorialDistrict, String federalConstituency, Instant now) {
//        this.senatorialDistrict = senatorialDistrict;
//        this.federalConstituency = federalConstituency;
//        this.updatedAt = now;
//    }
//}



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

@Entity
@Table(
        name = "voter_profile",
        uniqueConstraints = {
                @UniqueConstraint(name = "uk_voter_profile_user_id", columnNames = "user_id"),
                @UniqueConstraint(name = "uk_voter_profile_ain", columnNames = "app_identity_number"),
                @UniqueConstraint(name = "uk_voter_profile_voter_id", columnNames = "voter_id")
        },
        indexes = {
                @Index(name = "idx_voter_profile_status", columnList = "verification_status"),
                @Index(name = "idx_voter_profile_voter_id", columnList = "voter_id"),
                @Index(name = "idx_voter_profile_state", columnList = "registered_state"),
                @Index(name = "idx_voter_profile_state_lga", columnList = "registered_state, registered_lga"),
                @Index(name = "idx_voter_profile_duplicate", columnList = "is_duplicate_suspect"),
                @Index(name = "idx_voter_profile_name_state", columnList = "registered_state, full_name"),
                @Index(name = "idx_voter_profile_email", columnList = "email")
        }
)
public class VoterProfile {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "user_id", nullable = false, updatable = false)
    private UUID userId;

    @Column(name = "app_identity_number", nullable = false, updatable = false, length = 32)
    private String appIdentityNumber;

    @Column(name = "voter_id", length = 32)
    private String voterId;

    @Column(name = "full_name", nullable = false, length = 200)
    private String fullName;

    @Column(name = "email", length = 320)
    private String email;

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

    // ── Anti-Fraud Quality Control Fields ──
    @Column(name = "is_duplicate_suspect", nullable = false)
    private boolean isDuplicateSuspect = false;

    @Column(name = "duplicate_risk_score")
    private Double duplicateRiskScore = 0.0;

    @Column(name = "suspected_original_id")
    private UUID suspectedOriginalId;

    @Column(name = "suspected_original_voter_id", length = 64)
    private String suspectedOriginalVoterId;

    @Column(name = "duplicate_reason", length = 500)
    private String duplicateReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    @Column(name = "date_of_birth", length = 32)
    private String dateOfBirth;

    public String getDateOfBirth() { return dateOfBirth; }
    public void setDateOfBirth(String dateOfBirth) { this.dateOfBirth = dateOfBirth; }

    protected VoterProfile() {}

    public VoterProfile(UUID userId,
                        String appIdentityNumber,
                        String fullName,
                        NigerianState registeredState,
                        String registeredLga,
                        String registeredWard,
                        Instant now) {
        if (userId == null) throw new IllegalArgumentException("userId is required");
        if (appIdentityNumber == null || appIdentityNumber.isBlank()) throw new IllegalArgumentException("appIdentityNumber is required");
        if (fullName == null || fullName.isBlank()) throw new IllegalArgumentException("fullName is required");
        if (registeredState == null) throw new IllegalArgumentException("registeredState is required");
        if (registeredLga == null || registeredLga.isBlank()) throw new IllegalArgumentException("registeredLga is required");
        if (registeredWard == null || registeredWard.isBlank()) throw new IllegalArgumentException("registeredWard is required");
        this.userId = userId;
        this.appIdentityNumber = appIdentityNumber.trim();
        this.fullName = fullName.trim();
        this.registeredState = registeredState;
        this.registeredLga = registeredLga.trim();
        this.registeredWard = registeredWard.trim();
        this.verificationStatus = VerificationStatus.PENDING_VERIFICATION;
        this.isDuplicateSuspect = false;
        this.duplicateRiskScore = 0.0;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // Getters
    public UUID getId() { return id; }
    public UUID getUserId() { return userId; }
    public String getAppIdentityNumber() { return appIdentityNumber; }
    public String getVoterId() { return voterId; }
    public String getFullName() { return fullName; }
    public String getEmail() { return email; }
    public NigerianState getRegisteredState() { return registeredState; }
    public String getRegisteredLga() { return registeredLga; }
    public String getRegisteredWard() { return registeredWard; }
    public VerificationStatus getVerificationStatus() { return verificationStatus; }
    public UUID getVerifiedByAdminId() { return verifiedByAdminId; }
    public Instant getVerifiedAt() { return verifiedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public boolean isDuplicateSuspect() { return isDuplicateSuspect; }
    public Double getDuplicateRiskScore() { return duplicateRiskScore; }
    public UUID getSuspectedOriginalId() { return suspectedOriginalId; }
    public String getSuspectedOriginalVoterId() { return suspectedOriginalVoterId; }
    public String getDuplicateReason() { return duplicateReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }
    public String getSenatorialDistrict() { return senatorialDistrict; }
    public String getFederalConstituency() { return federalConstituency; }

    // Setters
    public void setEmail(String email) {
        this.email = email;
    }

    public void flagAsDuplicateSuspect(double riskScore,
                                       UUID suspectedOriginalId,
                                       String suspectedOriginalVoterId,
                                       String reason,
                                       Instant now) {
        this.isDuplicateSuspect = true;
        this.duplicateRiskScore = riskScore;
        this.suspectedOriginalId = suspectedOriginalId;
        this.suspectedOriginalVoterId = suspectedOriginalVoterId;
        this.duplicateReason = reason;
        this.updatedAt = now;
    }

    public void approve(UUID verifierId, String voterId, Instant now) {
        if (this.verificationStatus != VerificationStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException("Cannot approve a voter in status " + this.verificationStatus);
        }
        if (verifierId == null) throw new IllegalArgumentException("verifierId is required");
        if (voterId == null || voterId.isBlank()) throw new IllegalArgumentException("voterId is required");
        this.verificationStatus = VerificationStatus.APPROVED;
        this.verifiedByAdminId = verifierId;
        this.voterId = voterId.trim();
        this.verifiedAt = now;
        this.updatedAt = now;
    }

    public void reject(UUID verifierId, String reason, Instant now) {
        if (this.verificationStatus != VerificationStatus.PENDING_VERIFICATION) {
            throw new IllegalStateException("Cannot reject a voter in status " + this.verificationStatus);
        }
        if (verifierId == null) throw new IllegalArgumentException("verifierId is required");
        if (reason == null || reason.isBlank()) throw new IllegalArgumentException("A reason is required for rejection");
        if (reason.length() > 500) throw new IllegalArgumentException("Reason must be at most 500 characters");
        this.verificationStatus = VerificationStatus.REJECTED;
        this.verifiedByAdminId = verifierId;
        this.verifiedAt = now;
        this.rejectionReason = reason.trim();
        this.updatedAt = now;
    }

    public void setDerivedDistricts(String senatorialDistrict, String federalConstituency, Instant now) {
        this.senatorialDistrict = senatorialDistrict;
        this.federalConstituency = federalConstituency;
        this.updatedAt = now;
    }
}