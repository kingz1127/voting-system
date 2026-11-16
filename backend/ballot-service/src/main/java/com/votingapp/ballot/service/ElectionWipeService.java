package com.votingapp.ballot.service;

import com.votingapp.ballot.repository.VoteOutboxRepository;
import com.votingapp.ballot.repository.VoteRepository;
import com.votingapp.ballot.repository.VoterBallotStatusRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

/**
 * Removes everything ballot-service holds for a force-closed election cycle:
 * the encrypted votes, the per-voter "has voted" marks, and any vote.cast
 * events that were never published. Idempotent: running it twice is harmless.
 */
@Service
public class ElectionWipeService {

    private static final Logger log = LoggerFactory.getLogger(ElectionWipeService.class);

    private final VoteRepository votes;
    private final VoterBallotStatusRepository statuses;
    private final VoteOutboxRepository outbox;

    public ElectionWipeService(VoteRepository votes,
                               VoterBallotStatusRepository statuses,
                               VoteOutboxRepository outbox) {
        this.votes = votes;
        this.statuses = statuses;
        this.outbox = outbox;
    }

    @Transactional
    public void wipe(UUID electionCycleId) {
        int unsent = outbox.deleteUnsentForElectionCycle(electionCycleId.toString());
        int marks = statuses.deleteAllByElectionCycle(electionCycleId);
        int cast = votes.deleteAllByElectionCycle(electionCycleId);
        log.warn("Ballot data wiped for force-closed cycle {}: votes={} ballotStatuses={} unsentEvents={}",
                electionCycleId, cast, marks, unsent);
    }
}
