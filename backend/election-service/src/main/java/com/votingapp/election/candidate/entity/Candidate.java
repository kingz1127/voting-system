package com.votingapp.election.candidate.entity;

import com.votingapp.election.candidate.enums.CandidateStatus;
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
 * A candidate for an elective office.
 *
 * Cross-service references (partyId, officeId, electionCycleId) are UUIDs
 * with no foreign key. They refer to entities in election-service. The API
 * validates them at creation time (see CandidateServiceImpl in Batch 4.5);
 * database-level enforcement would defeat independent service ownership.
 *
 * jurisdictionValue is denormalized from the office. Offices are immutable
 * after creation, so this stays in sync. It exists so that listing candidates
 * by jurisdiction does not require a cross-service call.
 */
@Entity
@Table(
        name = "candidate",
        indexes = {
                @Index(name = "idx_candidate_office", columnList = "office_id"),
                @Index(name = "idx_candidate_cycle", columnList = "election_cycle_id"),
                @Index(name = "idx_candidate_party", columnList = "party_id"),
                @Index(name = "idx_candidate_status", columnList = "status")
        }
)
public class Candidate {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "name", nullable = false, length = 200)
    private String name;

    @Column(name = "party_id", nullable = false, updatable = false)
    private UUID partyId;

    @Column(name = "office_id", nullable = false, updatable = false)
    private UUID officeId;

    @Column(name = "election_cycle_id", nullable = false, updatable = false)
    private UUID electionCycleId;

    @Column(name = "jurisdiction_value", nullable = false, length = 200)
    private String jurisdictionValue;

    @Column(name = "photo_ref", length = 500)
    private String photoRef;

    @Column(name = "manifesto", columnDefinition = "TEXT")
    private String manifesto;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private com.votingapp.election.candidate.enums.CandidateStatus status;

    @Column(name = "registered_by_admin_id", nullable = false, updatable = false)
    private UUID registeredByAdminId;

    @Column(name = "approved_by_admin_id")
    private UUID approvedByAdminId;

    @Column(name = "approved_at")
    private Instant approvedAt;

    @Column(name = "rejection_reason", length = 500)
    private String rejectionReason;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected Candidate() {}

    public Candidate(String name,
                     UUID partyId,
                     UUID officeId,
                     UUID electionCycleId,
                     String jurisdictionValue,
                     String photoRef,
                     String manifesto,
                     UUID registeredByAdminId,
                     Instant now) {
        if (name == null || name.isBlank()) {
            throw new IllegalArgumentException("name is required");
        }
        if (name.length() > 200) {
            throw new IllegalArgumentException("name must be at most 200 characters");
        }
        if (partyId == null) {
            throw new IllegalArgumentException("partyId is required");
        }
        if (officeId == null) {
            throw new IllegalArgumentException("officeId is required");
        }
        if (electionCycleId == null) {
            throw new IllegalArgumentException("electionCycleId is required");
        }
        if (jurisdictionValue == null || jurisdictionValue.isBlank()) {
            throw new IllegalArgumentException("jurisdictionValue is required");
        }
        if (registeredByAdminId == null) {
            throw new IllegalArgumentException("registeredByAdminId is required");
        }
        this.name = name.trim();
        this.partyId = partyId;
        this.officeId = officeId;
        this.electionCycleId = electionCycleId;
        this.jurisdictionValue = jurisdictionValue.trim();
        this.photoRef = photoRef;
        this.manifesto = manifesto;
        this.status = CandidateStatus.PENDING;
        this.registeredByAdminId = registeredByAdminId;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // Getters

    public UUID getId() { return id; }
    public String getName() { return name; }
    public UUID getPartyId() { return partyId; }
    public UUID getOfficeId() { return officeId; }
    public UUID getElectionCycleId() { return electionCycleId; }
    public String getJurisdictionValue() { return jurisdictionValue; }
    public String getPhotoRef() { return photoRef; }
    public String getManifesto() { return manifesto; }
    public com.votingapp.election.candidate.enums.CandidateStatus getStatus() { return status; }
    public UUID getRegisteredByAdminId() { return registeredByAdminId; }
    public UUID getApprovedByAdminId() { return approvedByAdminId; }
    public Instant getApprovedAt() { return approvedAt; }
    public String getRejectionReason() { return rejectionReason; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    // Mutators

    public void approve(UUID approverId, Instant now) {
        if (this.status != com.votingapp.election.candidate.enums.CandidateStatus.PENDING) {
            throw new IllegalStateException(
                    "Cannot approve a candidate in status " + this.status);
        }
        if (approverId == null) {
            throw new IllegalArgumentException("approverId is required");
        }
        this.status = com.votingapp.election.candidate.enums.CandidateStatus.APPROVED;
        this.approvedByAdminId = approverId;
        this.approvedAt = now;
        this.updatedAt = now;
    }

    public void reject(UUID approverId, String reason, Instant now) {
        if (this.status != CandidateStatus.PENDING) {
            throw new IllegalStateException(
                    "Cannot reject a candidate in status " + this.status);
        }
        if (approverId == null) {
            throw new IllegalArgumentException("approverId is required");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required for rejection");
        }
        if (reason.length() > 500) {
            throw new IllegalArgumentException("Reason must be at most 500 characters");
        }
        this.status = CandidateStatus.REJECTED;
        this.approvedByAdminId = approverId;
        this.approvedAt = now;
        this.rejectionReason = reason.trim();
        this.updatedAt = now;
    }
}