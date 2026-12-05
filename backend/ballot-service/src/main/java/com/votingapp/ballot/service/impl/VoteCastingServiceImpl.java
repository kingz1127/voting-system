package com.votingapp.ballot.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.entity.Vote;
import com.votingapp.ballot.entity.VoteOutbox;
import com.votingapp.ballot.entity.VoterBallotStatus;
import com.votingapp.ballot.repository.VoteOutboxRepository;
import com.votingapp.ballot.repository.VoteRepository;
import com.votingapp.ballot.repository.VoterBallotStatusRepository;
import com.votingapp.ballot.service.EligibilityCheckService;
import com.votingapp.ballot.service.FacialVerificationService;
import com.votingapp.ballot.service.VoteCastingService;
import com.votingapp.ballot.service.VoteEncryptionService;
import com.votingapp.common.events.VoteCastEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@Service
public class VoteCastingServiceImpl implements VoteCastingService {

    private static final Logger log = LoggerFactory.getLogger(VoteCastingServiceImpl.class);

    private final VoterServiceClient voterClient;
    private final ElectionServiceClient electionClient;
    private final EligibilityCheckService eligibility;
    private final FacialVerificationService facialVerification;
    private final VoteEncryptionService encryption;
    private final VoteRepository voteRepo;
    private final VoterBallotStatusRepository statusRepo;
    private final VoteOutboxRepository outboxRepo;
    private final ObjectMapper objectMapper;
    private final SecureRandom secureRandom;
    private final Clock clock;

    public VoteCastingServiceImpl(VoterServiceClient voterClient,
                                  ElectionServiceClient electionClient,
                                  EligibilityCheckService eligibility,
                                  FacialVerificationService facialVerification,
                                  VoteEncryptionService encryption,
                                  VoteRepository voteRepo,
                                  VoterBallotStatusRepository statusRepo,
                                  VoteOutboxRepository outboxRepo,
                                  ObjectMapper objectMapper,
                                  SecureRandom secureRandom,
                                  Clock clock) {
        this.voterClient = voterClient;
        this.electionClient = electionClient;
        this.eligibility = eligibility;
        this.facialVerification = facialVerification;
        this.encryption = encryption;
        this.voteRepo = voteRepo;
        this.statusRepo = statusRepo;
        this.outboxRepo = outboxRepo;
        this.objectMapper = objectMapper;
        this.secureRandom = secureRandom;
        this.clock = clock;
    }

    @Override
    @Transactional
    public VoteCastResult castVote(UUID voterId, UUID electionCycleId, UUID officeId,
                                   UUID candidateId, UUID clientIdempotencyKey,
                                   String facialMatchToken) {
        // 1. Fetch voter
        VoterServiceClient.VoterProfileSnapshot voter = voterClient.getMyProfile(voterId);
        if (voter == null) {
            throw new IllegalArgumentException("No voter profile exists for this user");
        }

        // 1b. Facial cross-check — the voter's live face must match the selfie on file.
        // A valid, single-use facialMatchToken is required before any vote is accepted.
        facialVerification.verify(facialMatchToken, voterId);

        // 2. Fetch office
        List<ElectionServiceClient.OfficeSnapshot> offices =
                electionClient.getOfficesByElectionCycle(electionCycleId);
        ElectionServiceClient.OfficeSnapshot office = offices.stream()
                .filter(o -> o.officeId().equals(officeId))
                .findFirst()
                .orElseThrow(() -> new IllegalArgumentException("Office not found"));

        // 3. Check eligibility
        if (!eligibility.isEligible(voter, office)) {
            throw new NotEligibleException(
                    "Voter is not eligible to vote for this office");
        }

        // 4. Check has-voted (idempotent path)
        var existing = statusRepo.findByVoterIdAndElectionCycleIdAndOfficeId(
                voterId, electionCycleId, officeId);
        if (existing.isPresent()) {
            throw new AlreadyVotedException(
                    "You have already voted for this office");
        }

        // 4b. The chosen candidate must be an APPROVED candidate of THIS office
        //     (getCandidatesByOffice already drops non-approved ones). Without this a
        //     modified client could submit any UUID and have it counted.
        boolean candidateOnBallot = electionClient.getCandidatesByOffice(officeId).stream()
                .anyMatch(c -> c.id().equals(candidateId));
        if (!candidateOnBallot) {
            throw new IllegalArgumentException("Candidate is not on the ballot for this office");
        }

        // 5. Generate ballot_token
        UUID ballotToken = UUID.randomUUID();
        Instant now = Instant.now(clock);

        // 6. Encrypt candidate_id
        String encryptedChoice = encryption.encrypt(candidateId);

        // 7. Insert vote (no voter identity in this row)
        // 7. Insert vote (no voter identity, no plaintext candidate choice)
        Vote vote = new Vote(electionCycleId, officeId,
                ballotToken, encryptedChoice, now);
        voteRepo.save(vote);

        // 8. Insert voter_ballot_status
        VoterBallotStatus status = new VoterBallotStatus(
                voterId, electionCycleId, officeId, now, now);
        try {
            statusRepo.saveAndFlush(status);
        } catch (DataIntegrityViolationException e) {
            // Concurrent double vote — the unique constraint fired.
            throw new AlreadyVotedException("You have already voted for this office");
        }

        // 9. Insert outbox row (in the same transaction)
        VoteCastEvent event = new VoteCastEvent(
                ballotToken, electionCycleId, officeId, encryptedChoice, now);
        String payload;
        try {
            payload = objectMapper.writeValueAsString(event);
        } catch (JsonProcessingException e) {
            throw new IllegalStateException("Failed to serialize vote event", e);
        }
        VoteOutbox outbox = new VoteOutbox("VoteCast", payload, now);
        outboxRepo.save(outbox);

        log.info("Vote cast: ballotToken={} electionCycle={} office={}",
                ballotToken, electionCycleId, officeId);

        return new VoteCastResult(ballotToken, now);
    }
}