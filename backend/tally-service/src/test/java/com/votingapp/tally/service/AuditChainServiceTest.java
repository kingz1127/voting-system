package com.votingapp.tally.service;

import com.votingapp.tally.dto.TallyChainPageResponse;
import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class AuditChainServiceTest {

    private final UUID cycle = UUID.randomUUID();
    private final UUID office = UUID.randomUUID();

    private TallyEntryRepository entries;
    private ProcessedBallotRepository processed;
    private ElectionStatusCache status;
    private ElectionWipeGuard wipe;
    private AuditChainService service;

    @BeforeEach
    void setUp() {
        entries = Mockito.mock(TallyEntryRepository.class);
        processed = Mockito.mock(ProcessedBallotRepository.class);
        status = Mockito.mock(ElectionStatusCache.class);
        wipe = Mockito.mock(ElectionWipeGuard.class);
        Clock clock = Clock.fixed(Instant.parse("2027-02-20T10:00:00Z"), ZoneOffset.UTC);
        service = new AuditChainService(entries, processed, status, wipe, clock);
    }

    private static TallyEntry entry(long seq, String hash) {
        TallyEntry e = Mockito.mock(TallyEntry.class);
        when(e.getSequenceNumber()).thenReturn(seq);
        when(e.getCandidateId()).thenReturn(UUID.randomUUID());
        when(e.getAggregateCount()).thenReturn(seq);
        when(e.getPreviousHash()).thenReturn("prev" + seq);
        when(e.getCurrentHash()).thenReturn(hash);
        when(e.getUpdatedAt()).thenReturn(Instant.parse("2027-02-20T09:00:00Z"));
        return e;
    }

    @Test
    void refusesWhileTheElectionIsStillOpen() {
        when(status.isClosed(cycle)).thenReturn(false);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.page(cycle, office, 0, 100));
        assertEquals(HttpStatus.FORBIDDEN.value(), ex.getStatusCode().value());
        verify(entries, never()).findChainSlice(any(), any(), anyLong(), any());
    }

    @Test
    void aWipedElectionAnswersGoneEvenIfClosed() {
        when(wipe.isWiped(cycle)).thenReturn(true);
        when(status.isClosed(cycle)).thenReturn(true);
        ResponseStatusException ex = assertThrows(ResponseStatusException.class, () -> service.page(cycle, office, 0, 100));
        assertEquals(HttpStatus.GONE.value(), ex.getStatusCode().value());
        assertThrows(ResponseStatusException.class, () -> service.receiptCounted(cycle, UUID.randomUUID()));
    }

    @Test
    void returnsAWindowAndSaysWhetherThereIsMore() {
        when(status.isClosed(cycle)).thenReturn(true);
        // Build the mock rows BEFORE the outer when(...): entry() stubs its own mocks, and Mockito
        // does not allow stubbing inside another stubbing call (UnfinishedStubbingException).
        List<TallyEntry> rows = new ArrayList<>(List.of(entry(1, "h1"), entry(2, "h2"), entry(3, "h3")));
        TallyEntry head = entry(10, "head-hash");
        // limit 2 -> the service asks for 3 rows; getting 3 back means "has more"
        when(entries.findChainSlice(eq(cycle), eq(office), eq(0L), any(Pageable.class)))
                .thenReturn(rows);
        when(entries.countByElectionCycleIdAndOfficeId(cycle, office)).thenReturn(10L);
        when(entries.findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(cycle, office))
                .thenReturn(Optional.of(head));

        TallyChainPageResponse page = service.page(cycle, office, 0, 2);

        assertEquals(2, page.entries().size());
        assertTrue(page.hasMore());
        assertEquals(10L, page.totalEntries());
        assertEquals(10L, page.headSequence());
        assertEquals("head-hash", page.headHash());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(entries).findChainSlice(eq(cycle), eq(office), eq(0L), pageable.capture());
        assertEquals(3, pageable.getValue().getPageSize());
    }

    @Test
    void lastPageHasNoMoreAndClampsBadInput() {
        when(status.isClosed(cycle)).thenReturn(true);
        List<TallyEntry> rows = new ArrayList<>(List.of(entry(9, "h9"), entry(10, "h10")));
        when(entries.findChainSlice(eq(cycle), eq(office), eq(0L), any(Pageable.class)))
                .thenReturn(rows);
        TallyChainPageResponse page = service.page(cycle, office, -5, 99_999); // negative "after" -> 0, huge limit -> 5000
        assertFalse(page.hasMore());
        assertEquals(0L, page.afterSequence());
        ArgumentCaptor<Pageable> pageable = ArgumentCaptor.forClass(Pageable.class);
        verify(entries).findChainSlice(eq(cycle), eq(office), eq(0L), pageable.capture());
        assertEquals(AuditChainService.MAX_PAGE + 1, pageable.getValue().getPageSize());
    }

    @Test
    void anEmptyChainReportsTheGenesisHashAsItsHead() {
        when(status.isClosed(cycle)).thenReturn(true);
        when(entries.findChainSlice(eq(cycle), eq(office), anyLong(), any(Pageable.class))).thenReturn(List.of());
        when(entries.findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(cycle, office)).thenReturn(Optional.empty());

        TallyChainPageResponse page = service.page(cycle, office, 0, 100);
        assertEquals(0L, page.headSequence());
        assertEquals(HashChainService.GENESIS_HASH, page.headHash());
        assertEquals(0L, page.totalEntries());
    }

    @Test
    void receiptCheckSaysCountedOrNot() {
        UUID token = UUID.randomUUID();
        when(processed.existsByBallotToken(token)).thenReturn(true);
        assertTrue(service.receiptCounted(cycle, token));
        assertFalse(service.receiptCounted(cycle, UUID.randomUUID()));
    }
}