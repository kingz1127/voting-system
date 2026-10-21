package com.votingapp.tally.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.UUID;

/**
 * A single entry in the hash-chained tally history for a (election_cycle,
 * office) race.
 *
 * Every accepted vote increments the count for a candidate and creates a new
 * tally_entry row. Each row's `current_hash` is the SHA-256 of
 * (election_cycle_id || office_id || candidate_id || aggregate_count ||
 * previous_hash), concatenated in that canonical order with the same
 * separator on every line.
 *
 * `previous_hash` for the first entry in a chain is "0" * 64 (64 hex zeros) —
 * the "genesis hash" for that chain. Every subsequent entry links to the
 * previous one.
 *
 * Any modification to any earlier row breaks the chain: the recomputed hash
 * will not match. A verification utility (Batch 7.3) can be run against the
 * exported chain to detect tampering.
 */
@Entity
@Table(
        name = "tally_entry",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_tally_chain_position",
                columnNames = {"election_cycle_id", "office_id", "sequence_number"}),
        indexes = {
                @Index(name = "idx_tally_entry_election_office",
                        columnList = "election_cycle_id, office_id"),
                @Index(name = "idx_tally_entry_candidate", columnList = "candidate_id")
        }
)
public class TallyEntry {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "election_cycle_id", nullable = false, updatable = false)
    private UUID electionCycleId;

    @Column(name = "office_id", nullable = false, updatable = false)
    private UUID officeId;

    @Column(name = "candidate_id", nullable = false, updatable = false)
    private UUID candidateId;

    @Column(name = "aggregate_count", nullable = false)
    private long aggregateCount;

    @Column(name = "previous_hash", nullable = false, updatable = false, length = 64)
    private String previousHash;

    @Column(name = "current_hash", nullable = false, length = 64)
    private String currentHash;

    @Column(name = "sequence_number", nullable = false, updatable = false)
    private long sequenceNumber;

    @Column(name = "updated_at", nullable = false)
    private Instant updatedAt;

    protected TallyEntry() {}

    public TallyEntry(UUID electionCycleId, UUID officeId, UUID candidateId,
                      long aggregateCount, String previousHash, String currentHash,
                      long sequenceNumber, Instant updatedAt) {
        this.electionCycleId = electionCycleId;
        this.officeId = officeId;
        this.candidateId = candidateId;
        this.aggregateCount = aggregateCount;
        this.previousHash = previousHash;
        this.currentHash = currentHash;
        this.sequenceNumber = sequenceNumber;
        this.updatedAt = updatedAt;
    }

    // Getters

    public UUID getId() { return id; }
    public UUID getElectionCycleId() { return electionCycleId; }
    public UUID getOfficeId() { return officeId; }
    public UUID getCandidateId() { return candidateId; }
    public long getAggregateCount() { return aggregateCount; }
    public String getPreviousHash() { return previousHash; }
    public String getCurrentHash() { return currentHash; }
    public long getSequenceNumber() { return sequenceNumber; }
    public Instant getUpdatedAt() { return updatedAt; }
}