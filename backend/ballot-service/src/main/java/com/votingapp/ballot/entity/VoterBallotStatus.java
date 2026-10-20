package com.votingapp.ballot.entity;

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
 * One row per (voter, election_cycle, office). Enforces the one-vote-per-
 * office rule via the unique constraint.
 *
 * The `hasVoted` flag prevents double-voting. When a voter submits a vote,
 * we insert this row with has_voted=true. A second submission tries to
 * insert a duplicate row and the database's unique constraint rejects it
 * with a DataIntegrityViolationException, which the service layer catches
 * and returns as 409 Conflict.
 *
 * IMPORTANT: This table does NOT contain any reference to a specific vote.
 * No ballot_token, no vote_id. The only thing it knows is that "voter X
 * voted for office O in cycle C". It does NOT know which candidate.
 */
@Entity
@Table(
        name = "voter_ballot_status",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_voter_ballot_status_unique",
                columnNames = {"voter_id", "election_cycle_id", "office_id"}),
        indexes = @Index(
                name = "idx_voter_ballot_status_election_office",
                columnList = "election_cycle_id, office_id")
)
public class VoterBallotStatus {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Column(name = "voter_id", nullable = false, updatable = false)
    private UUID voterId;

    @Column(name = "election_cycle_id", nullable = false, updatable = false)
    private UUID electionCycleId;

    @Column(name = "office_id", nullable = false, updatable = false)
    private UUID officeId;

    @Column(name = "has_voted", nullable = false)
    private boolean hasVoted;

    @Column(name = "voted_at")
    private Instant votedAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected VoterBallotStatus() {}

    public VoterBallotStatus(UUID voterId, UUID electionCycleId, UUID officeId,
                             Instant votedAt, Instant createdAt) {
        if (voterId == null) throw new IllegalArgumentException("voterId is required");
        if (electionCycleId == null) throw new IllegalArgumentException("electionCycleId is required");
        if (officeId == null) throw new IllegalArgumentException("officeId is required");
        this.voterId = voterId;
        this.electionCycleId = electionCycleId;
        this.officeId = officeId;
        this.hasVoted = true;
        this.votedAt = votedAt;
        this.createdAt = createdAt;
    }

    // Getters

    public UUID getId() { return id; }
    public UUID getVoterId() { return voterId; }
    public UUID getElectionCycleId() { return electionCycleId; }
    public UUID getOfficeId() { return officeId; }
    public boolean isHasVoted() { return hasVoted; }
    public Instant getVotedAt() { return votedAt; }
    public Instant getCreatedAt() { return createdAt; }
}