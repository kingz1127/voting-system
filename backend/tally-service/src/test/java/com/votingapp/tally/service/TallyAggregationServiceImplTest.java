package com.votingapp.tally.service;

import com.votingapp.common.events.VoteCastEvent;
import com.votingapp.tally.entity.ProcessedBallot;
import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import com.votingapp.tally.service.impl.HashChainServiceImpl;
import com.votingapp.tally.service.impl.TallyAggregationServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class TallyAggregationServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-06-01T10:00:00Z"), ZoneOffset.UTC);

    private TallyEntryRepository tallyRepo;
    private ProcessedBallotRepository processedRepo;
    private VoteDecryptionService decryption;
    private TallyAggregationServiceImpl service;

    private final UUID cycleId = UUID.randomUUID();
    private final UUID officeId = UUID.randomUUID();
    private final UUID candidateId = UUID.randomUUID();
    private final UUID candidateId2 = UUID.randomUUID();

    @BeforeEach
    void setUp() {
        tallyRepo = Mockito.mock(TallyEntryRepository.class);
        processedRepo = Mockito.mock(ProcessedBallotRepository.class);
        decryption = Mockito.mock(VoteDecryptionService.class);
        service = new TallyAggregationServiceImpl(
                tallyRepo, processedRepo, decryption,
                new HashChainServiceImpl(), CLOCK);
    }

    private VoteCastEvent event(UUID token) {
        return new VoteCastEvent(token, cycleId, officeId, "encrypted-x", Instant.now());
    }

    @Test
    void rejectsDuplicateBallot() {
        UUID token = UUID.randomUUID();
        when(processedRepo.existsByBallotToken(token)).thenReturn(true);

        boolean counted = service.processVote(event(token));

        assertFalse(counted);
        verify(decryption, never()).decryptChoice(any());
        verify(tallyRepo, never()).saveAndFlush(any(TallyEntry.class));
    }

    @Test
    void countsFirstVoteInChain() {
        UUID token = UUID.randomUUID();
        when(processedRepo.existsByBallotToken(token)).thenReturn(false);
        when(decryption.decryptChoice("encrypted-x")).thenReturn(candidateId);
        when(tallyRepo.findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(cycleId, officeId))
                .thenReturn(Optional.empty());
        when(processedRepo.saveAndFlush(any(ProcessedBallot.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(tallyRepo.saveAndFlush(any(TallyEntry.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        boolean counted = service.processVote(event(token));

        assertTrue(counted);
        verify(tallyRepo, times(1)).saveAndFlush(any(TallyEntry.class));
    }

    @Test
    void countsSubsequentVoteForSameCandidate() {
        UUID token = UUID.randomUUID();
        when(processedRepo.existsByBallotToken(token)).thenReturn(false);
        when(decryption.decryptChoice("encrypted-x")).thenReturn(candidateId);

        // Previous chain entry exists (from a prior vote for the same candidate)
        TallyEntry previous = makeEntry(1, candidateId, 1);
        when(tallyRepo.findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(cycleId, officeId))
                .thenReturn(Optional.of(previous));
        when(tallyRepo.findByElectionCycleIdAndOfficeId(cycleId, officeId))
                .thenReturn(List.of(previous));
        when(processedRepo.saveAndFlush(any(ProcessedBallot.class)))
                .thenAnswer(inv -> inv.getArgument(0));
        when(tallyRepo.saveAndFlush(any(TallyEntry.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        boolean counted = service.processVote(event(token));

        assertTrue(counted);
    }

    @Test
    void decryptionFailurePropagates() {
        UUID token = UUID.randomUUID();
        when(processedRepo.existsByBallotToken(token)).thenReturn(false);
        when(decryption.decryptChoice(any()))
                .thenThrow(new VoteDecryptionService.VoteDecryptionException("bad key", null));

        org.junit.jupiter.api.Assertions.assertThrows(
                VoteDecryptionService.VoteDecryptionException.class,
                () -> service.processVote(event(token)));

        verify(tallyRepo, never()).saveAndFlush(any(TallyEntry.class));
    }

    private TallyEntry makeEntry(long seq, UUID candidate, long count) {
        return new TallyEntry(
                cycleId, officeId, candidate, count,
                HashChainService.GENESIS_HASH, "hash-" + seq, seq, Instant.now(CLOCK));
    }
}