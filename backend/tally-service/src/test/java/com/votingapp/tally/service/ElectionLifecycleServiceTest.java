package com.votingapp.tally.service;

import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.event.TallyUpdatedEventPublisher;
import com.votingapp.tally.repository.TallyEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;
import org.mockito.Mockito;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ElectionLifecycleServiceTest {

    private TallyEntryRepository repo;
    private TallyAggregationService aggregation;
    private TallyUpdatedEventPublisher publisher;
    private ElectionWipeGuard guard;
    private ElectionLifecycleService service;

    @BeforeEach
    void setUp() {
        repo = Mockito.mock(TallyEntryRepository.class);
        aggregation = Mockito.mock(TallyAggregationService.class);
        publisher = Mockito.mock(TallyUpdatedEventPublisher.class);
        guard = Mockito.mock(ElectionWipeGuard.class);
        Clock clock = Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);
        service = new ElectionLifecycleService(repo, aggregation, publisher, guard, clock);
    }

    @Test
    void forcedCloseMarksTheGuardBeforeDeleting() {
        UUID cycle = UUID.randomUUID();
        service.onForcedClose(cycle);

        InOrder order = inOrder(guard, repo);
        order.verify(guard).markWiped(cycle);
        order.verify(repo).deleteAllByElectionCycle(cycle);
    }

    @Test
    void scheduledCloseOfAWipedCyclePublishesNothing() {
        UUID cycle = UUID.randomUUID();
        when(guard.isWiped(cycle)).thenReturn(true);

        assertEquals(0, service.onScheduledClose(cycle));
        verify(publisher, never()).publish(any());
    }

    @Test
    void scheduledClosePublishesFinalCountsAsPubliclyVisible() {
        UUID cycle = UUID.randomUUID();
        UUID office = UUID.randomUUID();
        UUID candidate = UUID.randomUUID();
        TallyEntry last = Mockito.mock(TallyEntry.class);
        when(last.getCurrentHash()).thenReturn("hash-abc");

        when(guard.isWiped(cycle)).thenReturn(false);
        when(repo.findDistinctOfficeIds(cycle)).thenReturn(List.of(office));
        when(repo.findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(cycle, office))
                .thenReturn(Optional.of(last));
        when(aggregation.getTally(cycle, office)).thenReturn(new TallyAggregationService.TallySnapshot(
                cycle, office, List.of(new TallyAggregationService.CandidateTally(candidate, 42L))));

        assertEquals(1, service.onScheduledClose(cycle));

        ArgumentCaptor<TallyUpdatedEvent> captor = ArgumentCaptor.forClass(TallyUpdatedEvent.class);
        verify(publisher).publish(captor.capture());
        TallyUpdatedEvent e = captor.getValue();
        assertTrue(e.resultsPubliclyVisible());
        assertEquals("hash-abc", e.chainHash());
        assertEquals(42L, e.candidates().get(0).count());
    }
}
