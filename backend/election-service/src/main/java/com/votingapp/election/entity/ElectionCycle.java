package com.votingapp.election.entity;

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

    public UUID getId() { return id; }
    public int getYear() { return year; }
    public Instant getStartDateTime() { return startDateTime; }
    public Instant getEndDateTime() { return endDateTime; }
    public ElectionStatus getStatus() { return status; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getUpdatedAt() { return updatedAt; }
    public long getVersion() { return version; }

    public void transitionTo(ElectionStatus newStatus, Instant now) {
        if (this.status == newStatus) {
            return;
        }
        if (this.status == ElectionStatus.CLOSED) {
            throw new IllegalStateException("Cannot transition a CLOSED election");
        }
        if (newStatus == ElectionStatus.SCHEDULED) {
            throw new IllegalStateException("Cannot transition back to SCHEDULED");
        }
        this.status = newStatus;
        this.updatedAt = now;
    }
}