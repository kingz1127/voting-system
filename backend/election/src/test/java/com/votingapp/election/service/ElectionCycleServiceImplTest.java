package com.votingapp.election.service;

import com.votingapp.election.candidate.entity.Candidate;
import com.votingapp.election.candidate.repository.CandidateRepository;
import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.enums.ClosureKind;
import com.votingapp.election.enums.ElectionStatus;
import com.votingapp.election.event.ElectionEventRecorder;
import com.votingapp.election.repository.ElectionCycleRepository;
import com.votingapp.election.service.impl.ElectionCycleServiceImpl;
import com.votingapp.election.storage.UploadStorage;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;

import java.lang.reflect.Field;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ElectionCycleServiceImplTest {

    private static final Clock CLOCK =
            Clock.fixed(Instant.parse("2027-01-01T00:00:00Z"), ZoneOffset.UTC);

    private ElectionCycleRepository repository;
    private CandidateRepository candidates;
    private UploadStorage uploads;
    private ElectionEventRecorder events;
    private ElectionCycleServiceImpl service;

    @BeforeEach
    void setUp() {
        repository = Mockito.mock(ElectionCycleRepository.class);
        candidates = Mockito.mock(CandidateRepository.class);
        uploads = Mockito.mock(UploadStorage.class);
        events = Mockito.mock(ElectionEventRecorder.class);
        service = new ElectionCycleServiceImpl(repository, CLOCK, candidates, uploads, events);
    }

    @Test
    void createRejectsEndBeforeStart() {
        Instant start = Instant.parse("2027-06-01T00:00:00Z");
        Instant end = Instant.parse("2027-05-01T00:00:00Z");

        assertThrows(IllegalArgumentException.class,
                () -> service.createCycle(2027, start, end));
    }

    @Test
    void createRejectsInvalidYear() {
        assertThrows(IllegalArgumentException.class,
                () -> service.createCycle(1999,
                        Instant.parse("2027-01-01T00:00:00Z"),
                        Instant.parse("2027-02-01T00:00:00Z")));
    }

    @Test
    void createPersists() {
        when(repository.saveAndFlush(any(ElectionCycle.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ElectionCycle saved = service.createCycle(2027,
                Instant.parse("2027-06-01T00:00:00Z"),
                Instant.parse("2027-06-15T00:00:00Z"));

        assertNotNull(saved);
        assertEquals(ElectionStatus.SCHEDULED, saved.getStatus());
    }

    @Test
    void findByIdRejectsUnknown() {
        UUID id = UUID.randomUUID();
        when(repository.findById(id)).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class, () -> service.findById(id));
    }

    @Test
    void forceCloseSetsFields() {
        UUID cycleId = UUID.randomUUID();
        UUID closerId = UUID.randomUUID();
        ElectionCycle cycle = new ElectionCycle(
                2027,
                Instant.parse("2027-06-01T00:00:00Z"),
                Instant.parse("2027-06-15T00:00:00Z"),
                Instant.now(CLOCK));
        setId(cycle, cycleId);

        when(repository.findById(cycleId)).thenReturn(Optional.of(cycle));
        when(repository.saveAndFlush(any(ElectionCycle.class)))
                .thenAnswer(inv -> inv.getArgument(0));

        ElectionCycle closed = service.forceClose(cycleId, closerId, "Security incident");

        assertEquals(ElectionStatus.CLOSED, closed.getStatus());
        assertEquals(closerId, closed.getClosedBy());
        assertEquals("Security incident", closed.getCloseReason());
        assertEquals(ClosureKind.FORCED, closed.getClosureKind());
        assertNotNull(closed.getClosedAt());
    }

    @Test
    void forceCloseRejectsAlreadyClosed() {
        UUID cycleId = UUID.randomUUID();
        ElectionCycle cycle = new ElectionCycle(
                2027,
                Instant.parse("2027-06-01T00:00:00Z"),
                Instant.parse("2027-06-15T00:00:00Z"),
                Instant.now(CLOCK));
        cycle.forceClose(UUID.randomUUID(), "first close", Instant.now(CLOCK));
        setId(cycle, cycleId);

        when(repository.findById(cycleId)).thenReturn(Optional.of(cycle));

        assertThrows(IllegalStateException.class,
                () -> service.forceClose(cycleId, UUID.randomUUID(), "second close"));
    }

    @Test
    void forceCloseRejectsBlankReason() {
        UUID cycleId = UUID.randomUUID();
        ElectionCycle cycle = new ElectionCycle(
                2027,
                Instant.parse("2027-06-01T00:00:00Z"),
                Instant.parse("2027-06-15T00:00:00Z"),
                Instant.now(CLOCK));
        setId(cycle, cycleId);

        when(repository.findById(cycleId)).thenReturn(Optional.of(cycle));

        assertThrows(IllegalArgumentException.class,
                () -> service.forceClose(cycleId, UUID.randomUUID(), "   "));
    }

    @Test
    void runScheduledTransitionsDelegatesToRepository() {
        when(repository.activateScheduledElections(any(Instant.class))).thenReturn(1);
        when(repository.closeDueActiveElections(any(Instant.class))).thenReturn(2);

        ElectionCycleService.ClosureSummary summary = service.runScheduledTransitions();

        assertEquals(1, summary.activated());
        assertEquals(2, summary.closed());
    }

    @Test
    void forceCloseWipesCandidatesDeletesUploadsAndQueuesEvents() {
        UUID cycleId = UUID.randomUUID();
        UUID closerId = UUID.randomUUID();
        ElectionCycle cycle = new ElectionCycle(
                2027,
                Instant.parse("2027-06-01T00:00:00Z"),
                Instant.parse("2027-06-15T00:00:00Z"),
                Instant.now(CLOCK));
        setId(cycle, cycleId);
        when(repository.findById(cycleId)).thenReturn(Optional.of(cycle));
        when(repository.saveAndFlush(any(ElectionCycle.class))).thenAnswer(inv -> inv.getArgument(0));

        Candidate withPhoto = Mockito.mock(Candidate.class);
        when(withPhoto.getPhotoRef()).thenReturn("http://host/uploads/candidate-photos/a.png");
        Candidate withoutPhoto = Mockito.mock(Candidate.class);
        when(withoutPhoto.getPhotoRef()).thenReturn(null);
        when(candidates.findByElectionCycleId(cycleId)).thenReturn(List.of(withPhoto, withoutPhoto));
        when(candidates.deleteAllByElectionCycle(cycleId)).thenReturn(2);

        service.forceClose(cycleId, closerId, "Security incident");

        verify(candidates).deleteAllByElectionCycle(cycleId);
        verify(uploads).deleteByRef("http://host/uploads/candidate-photos/a.png");
        verify(events).recordClosed(eq(cycleId), eq("FORCED"), any(Instant.class), eq(closerId), eq("Security incident"));
        verify(events).recordForceCloseAudit(cycleId, closerId, "Security incident");
    }

    @Test
    void forceCloseOfAlreadyClosedCycleWipesNothing() {
        UUID cycleId = UUID.randomUUID();
        ElectionCycle cycle = new ElectionCycle(
                2027,
                Instant.parse("2027-06-01T00:00:00Z"),
                Instant.parse("2027-06-15T00:00:00Z"),
                Instant.now(CLOCK));
        setId(cycle, cycleId);
        cycle.forceClose(UUID.randomUUID(), "first close", Instant.now(CLOCK));
        when(repository.findById(cycleId)).thenReturn(Optional.of(cycle));

        assertThrows(IllegalStateException.class,
                () -> service.forceClose(cycleId, UUID.randomUUID(), "second close"));

        verify(candidates, never()).deleteAllByElectionCycle(any());
        verify(events, never()).recordClosed(any(), any(), any(), any(), any());
    }

    @Test
    void scheduledCloseQueuesEventOnlyForCyclesClosedByThisRun() {
        UUID closedHere = UUID.randomUUID();
        UUID closedElsewhere = UUID.randomUUID();
        Instant now = Instant.now(CLOCK);

        ElectionCycle a = Mockito.mock(ElectionCycle.class);
        when(a.getId()).thenReturn(closedHere);
        when(a.getStatus()).thenReturn(ElectionStatus.CLOSED);
        when(a.getClosureKind()).thenReturn(ClosureKind.SCHEDULED);
        when(a.getClosedAt()).thenReturn(now);

        // Force-closed between the id lookup and the bulk update: must NOT get a SCHEDULED event.
        ElectionCycle b = Mockito.mock(ElectionCycle.class);
        when(b.getId()).thenReturn(closedElsewhere);
        when(b.getStatus()).thenReturn(ElectionStatus.CLOSED);
        when(b.getClosureKind()).thenReturn(ClosureKind.FORCED);
        when(b.getClosedAt()).thenReturn(now.minusSeconds(5));

        when(repository.activateScheduledElections(any(Instant.class))).thenReturn(0);
        when(repository.findDueActiveIds(any(Instant.class))).thenReturn(List.of(closedHere, closedElsewhere));
        when(repository.closeDueActiveElections(any(Instant.class))).thenReturn(1);
        when(repository.findAllById(List.of(closedHere, closedElsewhere))).thenReturn(List.of(a, b));

        service.runScheduledTransitions();

        verify(events).recordClosed(eq(closedHere), eq("SCHEDULED"), eq(now), eq(null), eq(null));
        verify(events, never()).recordClosed(eq(closedElsewhere), any(), any(), any(), any());
    }

    private static void setId(ElectionCycle cycle, UUID id) {
        try {
            Field f = ElectionCycle.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(cycle, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}