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
 * A cast vote. Never linked to a voter in any way.
 *
 * The `ballotToken` is random and unrelated to the voter's identity. It is
 * used as an idempotency key by the tally service (see D12). The tally
 * service never receives the voter_id — only the ballot_token and the
 * encrypted choice.
 *
 * The `encryptedChoice` field is AES-256-GCM-encrypted JSON of the
 * candidate_id. Whoever holds the AES key (ballot-service operator) can
 * decrypt; anyone with database-only access cannot.
 *
 * DO NOT add a voter_id, user_id, or any identity field to this table.
 * A test (VoterUnlinkabilityTest) fails the build if you do.
 */
@Entity
@Table(
        name = "votes",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_votes_ballot_token", columnNames = "ballot_token"),
        indexes = {
                @Index(name = "idx_votes_election_office",
                        columnList = "election_cycle_id, office_id"),
                @Index(name = "idx_votes_candidate", columnList = "candidate_id")
        }
)
public class Vote {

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

    /**
     * Random UUID, unrelated to voter identity. Used by tally-service as an
     * idempotency key. NEVER set this to anything derived from a voter.
     */
    @Column(name = "ballot_token", nullable = false, updatable = false)
    private UUID ballotToken;

    @Column(name = "encrypted_choice", nullable = false, columnDefinition = "TEXT")
    private String encryptedChoice;

    @Column(name = "cast_at", nullable = false, updatable = false)
    private Instant castAt;

    protected Vote() {}

    public Vote(UUID electionCycleId, UUID officeId, UUID candidateId,
                UUID ballotToken, String encryptedChoice, Instant castAt) {
        if (electionCycleId == null) throw new IllegalArgumentException("electionCycleId is required");
        if (officeId == null) throw new IllegalArgumentException("officeId is required");
        if (candidateId == null) throw new IllegalArgumentException("candidateId is required");
        if (ballotToken == null) throw new IllegalArgumentException("ballotToken is required");
        if (encryptedChoice == null || encryptedChoice.isBlank()) {
            throw new IllegalArgumentException("encryptedChoice is required");
        }
        this.electionCycleId = electionCycleId;
        this.officeId = officeId;
        this.candidateId = candidateId;
        this.ballotToken = ballotToken;
        this.encryptedChoice = encryptedChoice;
        this.castAt = castAt;
    }

    // Getters

    public UUID getId() { return id; }
    public UUID getElectionCycleId() { return electionCycleId; }
    public UUID getOfficeId() { return officeId; }
    public UUID getCandidateId() { return candidateId; }
    public UUID getBallotToken() { return ballotToken; }
    public String getEncryptedChoice() { return encryptedChoice; }
    public Instant getCastAt() { return castAt; }
}