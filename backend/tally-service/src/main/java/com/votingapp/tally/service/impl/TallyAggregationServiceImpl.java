package com.votingapp.tally.service.impl;

import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.common.events.VoteCastEvent;
import com.votingapp.tally.entity.ProcessedBallot;
import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.event.TallyUpdatedEventPublisher;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import com.votingapp.tally.service.ElectionStatusCache;
import com.votingapp.tally.service.HashChainService;
import com.votingapp.tally.service.TallyAggregationService;
import com.votingapp.tally.service.VoteDecryptionService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

@Service
public class TallyAggregationServiceImpl implements TallyAggregationService {

    private static final Logger log = LoggerFactory.getLogger(TallyAggregationServiceImpl.class);

    private final TallyEntryRepository tallyRepo;
    private final ProcessedBallotRepository processedRepo;
    private final VoteDecryptionService decryption;
    private final HashChainService hashChain;
    private final TallyUpdatedEventPublisher publisher;
    private final ElectionStatusCache statusCache;
    private final Clock clock;

    public TallyAggregationServiceImpl(TallyEntryRepository tallyRepo,
                                       ProcessedBallotRepository processedRepo,
                                       VoteDecryptionService decryption,
                                       HashChainService hashChain,
                                       TallyUpdatedEventPublisher publisher,
                                       ElectionStatusCache statusCache,
                                       Clock clock) {
        this.tallyRepo = tallyRepo;
        this.processedRepo = processedRepo;
        this.decryption = decryption;
        this.hashChain = hashChain;
        this.publisher = publisher;
        this.statusCache = statusCache;
        this.clock = clock;
    }

    @Override
    @Transactional
    public boolean processVote(VoteCastEvent event) {
        UUID ballotToken = event.ballotToken();

        if (processedRepo.existsByBallotToken(ballotToken)) {
            log.debug("Duplicate ballot_token ignored: {}", ballotToken);
            return false;
        }

        UUID candidateId = decryption.decryptChoice(event.encryptedChoice());

        Instant now = Instant.now(clock);

        // Atomic idempotency check: INSERT ... ON CONFLICT DO NOTHING.
        // Returns 1 if we inserted the row (we "won" the race), 0 if the
        // row already existed (someone else won). This is the only safe
        // way to enforce at-most-once processing when multiple threads or
        // multiple service instances consume the same Kafka event.
        int inserted = processedRepo.insertIfNotExists(ballotToken, now);
        if (inserted == 0) {
            log.debug("Concurrent duplicate: {}", ballotToken);
            return false;
        }

        Optional<TallyEntry> previous = tallyRepo
                .findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(
                        event.electionCycleId(), event.officeId());

        String previousHash;
        long nextSequence;
        long newCount;

        if (previous.isPresent()) {
            previousHash = previous.get().getCurrentHash();
            nextSequence = previous.get().getSequenceNumber() + 1;
            newCount = computeCandidateCount(event.electionCycleId(), event.officeId(),
                    candidateId) + 1;
        } else {
            previousHash = HashChainService.GENESIS_HASH;
            nextSequence = 1;
            newCount = 1;
        }

        String currentHash = hashChain.computeHash(
                event.electionCycleId(), event.officeId(), candidateId,
                newCount, previousHash);

        TallyEntry entry = new TallyEntry(
                event.electionCycleId(), event.officeId(), candidateId,
                newCount, previousHash, currentHash, nextSequence, now);
        tallyRepo.saveAndFlush(entry);

        log.debug("Vote counted: ballotToken={} candidate={} newCount={}",
                ballotToken, candidateId, newCount);

        // Publish tally.updated event. If this fails, the vote is still
        // counted; the event is lost. A future improvement is to use an
        // outbox pattern for tally.updated. For now, failures are logged
        // and the vote count remains correct.
        try {
            var snapshot = getTally(event.electionCycleId(), event.officeId());
            boolean closed = statusCache.isClosed(event.electionCycleId());
            var counts = snapshot.candidates().stream()
                    .map(c -> new TallyUpdatedEvent.CandidateCount(c.candidateId(), c.count()))
                    .toList();
            var evt = new TallyUpdatedEvent(
                    event.electionCycleId(), event.officeId(), counts,
                    currentHash, Instant.now(clock), closed);
            publisher.publish(evt);
        } catch (RuntimeException e) {
            log.warn("Failed to publish tally.updated event: {}", e.getMessage());
        }

        return true;
    }

    @Override
    @Transactional(readOnly = true)
    public TallySnapshot getTally(UUID electionCycleId, UUID officeId) {
        List<TallyEntry> entries = tallyRepo.findByElectionCycleIdAndOfficeId(
                electionCycleId, officeId);

        Map<UUID, TallyEntry> latestByCandidate = new HashMap<>();
        for (TallyEntry entry : entries) {
            TallyEntry current = latestByCandidate.get(entry.getCandidateId());
            if (current == null || entry.getSequenceNumber() > current.getSequenceNumber()) {
                latestByCandidate.put(entry.getCandidateId(), entry);
            }
        }

        List<CandidateTally> candidates = latestByCandidate.values().stream()
                .map(e -> new CandidateTally(e.getCandidateId(), e.getAggregateCount()))
                .sorted((a, b) -> Long.compare(b.count(), a.count()))
                .toList();

        return new TallySnapshot(electionCycleId, officeId, candidates);
    }

    private long computeCandidateCount(UUID electionCycleId, UUID officeId, UUID candidateId) {
        return tallyRepo.findByElectionCycleIdAndOfficeId(electionCycleId, officeId)
                .stream()
                .filter(e -> e.getCandidateId().equals(candidateId))
                .mapToLong(TallyEntry::getAggregateCount)
                .max()
                .orElse(0L);
    }
}