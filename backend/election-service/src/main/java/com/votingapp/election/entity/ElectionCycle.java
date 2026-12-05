package com.votingapp.election.entity;

import com.votingapp.election.enums.ClosureKind;
import com.votingapp.election.enums.ElectionStatus;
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

@Entity
@Table(
        name = "election_cycle",
        indexes = {
                @Index(name = "idx_election_cycle_status", columnList = "status"),
                @Index(name = "idx_election_cycle_end_time", columnList = "end_date_time")
        }
)
public class ElectionCycle {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "year", nullable = false)
    private int year;

    @Column(name = "start_date_time", nullable = false)
    private Instant startDateTime;

    @Column(name = "end_date_time", nullable = false)
    private Instant endDateTime;

    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 32)
    private ElectionStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    /** Set when the election is closed (either path). */
    @Column(name = "closed_at")
    private Instant closedAt;

    /** auth-service user id of the Super Admin who force-closed. Null for scheduled close. */
    @Column(name = "closed_by")
    private UUID closedBy;

    /** Free-text reason from the Super Admin. Null for scheduled close. */
    @Column(name = "close_reason", length = 500)
    private String closeReason;

    @Enumerated(EnumType.STRING)
    @Column(name = "closure_kind", length = 32)
    private ClosureKind closureKind;

    @Version
    @Column(name = "version", nullable = false)
    private long version;

    protected ElectionCycle() {}

    public ElectionCycle(int year,
                         Instant startDateTime,
                         Instant endDateTime,
                         Instant now) {
        if (year < 2000 || year > 2200) {
            throw new IllegalArgumentException("year must be between 2000 and 2200");
        }
        if (startDateTime == null || endDateTime == null) {
            throw new IllegalArgumentException("startDateTime and endDateTime are required");
        }
        if (!endDateTime.isAfter(startDateTime)) {
            throw new IllegalArgumentException("endDateTime must be after startDateTime");
        }
        this.year = year;
        this.startDateTime = startDateTime;
        this.endDateTime = endDateTime;
        this.status = ElectionStatus.SCHEDULED;
        this.createdAt = now;
        this.updatedAt = now;
    }

    // Getters

    public UUID getId() { return id; }
    public int getYear() { return year; }
    public Instant getStartDateTime() { return startDateTime; }
    public Instant getEndDateTime() { return endDateTime; }
    public ElectionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public Instant getClosedAt() { return closedAt; }
    public UUID getClosedBy() { return closedBy; }
    public String getCloseReason() { return closeReason; }
    public ClosureKind getClosureKind() { return closureKind; }
    public long getVersion() { return version; }

    // State transitions

    /**
     * Scheduled transition (driven by ElectionCloseJob):
     * SCHEDULED -> ACTIVE, or SCHEDULED/ACTIVE -> CLOSED.
     * No closer or reason recorded because the system closed it.
     */
    public void transitionToScheduled(ElectionStatus newStatus, Instant now) {
        if (this.status == newStatus) {
            return;
        }
        if (this.status == ElectionStatus.CLOSED) {
            throw new IllegalStateException("Cannot transition a CLOSED election");
        }
        if (newStatus == ElectionStatus.SCHEDULED) {
            throw new IllegalStateException("Cannot transition back to SCHEDULED");
        }
        if (newStatus == ElectionStatus.ACTIVE && this.status != ElectionStatus.SCHEDULED) {
            throw new IllegalStateException("Only SCHEDULED cycles can be activated");
        }
        this.status = newStatus;
        if (newStatus == ElectionStatus.CLOSED) {
            this.closedAt = now;
            this.closureKind = ClosureKind.SCHEDULED;
        }
        this.updatedAt = now;
    }

    /**
     * Force-close by a Super Admin. Requires an explicit reason.
     * Can be called on SCHEDULED or ACTIVE cycles; CLOSED is rejected.
     */
    public void forceClose(UUID closerId, String reason, Instant now) {
        if (this.status == ElectionStatus.CLOSED) {
            throw new IllegalStateException("Election is already CLOSED");
        }
        if (this.status == ElectionStatus.ACTIVE) {
            throw new IllegalStateException(
                "Cannot force-close an ACTIVE election. An election that has already started " +
                "must run to its scheduled end time. Force-close is only permitted on SCHEDULED elections."
            );
        }
        if (closerId == null) {
            throw new IllegalArgumentException("closerId is required");
        }
        if (reason == null || reason.isBlank()) {
            throw new IllegalArgumentException("A reason is required for force-close");
        }
        if (reason.length() > 500) {
            throw new IllegalArgumentException("Reason must be at most 500 characters");
        }
        this.status = ElectionStatus.CLOSED;
        this.closedAt = now;
        this.closedBy = closerId;
        this.closeReason = reason.trim();
        this.closureKind = ClosureKind.FORCED;
        this.updatedAt = now;
    }
}