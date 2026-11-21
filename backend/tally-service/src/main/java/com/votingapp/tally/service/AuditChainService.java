package com.votingapp.tally.service;

import com.votingapp.tally.dto.TallyChainExportResponse;
import com.votingapp.tally.dto.TallyChainPageResponse;
import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * Read-only audit views over the tally hash chain.
 *
 * The chain is only served once the election has closed: each entry carries a candidate's running count, so
 * serving it earlier would publish interim results (live-results hides them until close for the same reason).
 * A force-closed election was wiped, so it answers 410.
 */
@Service
public class AuditChainService {

    public static final int MAX_PAGE = 5000;

    private final TallyEntryRepository entries;
    private final ProcessedBallotRepository processed;
    private final ElectionStatusCache statusCache;
    private final ElectionWipeGuard wipeGuard;
    private final Clock clock;

    public AuditChainService(TallyEntryRepository entries,
                             ProcessedBallotRepository processed,
                             ElectionStatusCache statusCache,
                             ElectionWipeGuard wipeGuard,
                             Clock clock) {
        this.entries = entries;
        this.processed = processed;
        this.statusCache = statusCache;
        this.wipeGuard = wipeGuard;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public TallyChainPageResponse page(UUID electionCycleId, UUID officeId, long afterSequence, int limit) {
        requirePublished(electionCycleId);
        long after = Math.max(0L, afterSequence);
        int size = Math.min(Math.max(limit, 1), MAX_PAGE);

        // Read one extra row to learn whether there is another page without a second query.
        List<TallyEntry> rows = entries.findChainSlice(electionCycleId, officeId, after, PageRequest.of(0, size + 1));
        boolean hasMore = rows.size() > size;
        List<TallyEntry> window = hasMore ? rows.subList(0, size) : rows;

        List<TallyChainExportResponse.ChainEntry> out = window.stream()
                .map(e -> new TallyChainExportResponse.ChainEntry(
                        e.getSequenceNumber(), e.getCandidateId(), e.getAggregateCount(),
                        e.getPreviousHash(), e.getCurrentHash(), e.getUpdatedAt()))
                .toList();

        long total = entries.countByElectionCycleIdAndOfficeId(electionCycleId, officeId);
        var head = entries.findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(electionCycleId, officeId);
        long headSequence = head.map(TallyEntry::getSequenceNumber).orElse(0L);
        String headHash = head.map(TallyEntry::getCurrentHash).orElse(HashChainService.GENESIS_HASH);

        return new TallyChainPageResponse(electionCycleId, officeId, after, out, hasMore, total,
                headSequence, headHash, Instant.now(clock));
    }

    /**
     * Was this ballot receipt counted? Available at any time (it reveals no counts and no choice). The token is a
     * random 122-bit UUID, so it cannot be guessed. A wiped election answers 410.
     */
    @Transactional(readOnly = true)
    public boolean receiptCounted(UUID electionCycleId, UUID ballotToken) {
        if (wipeGuard.isWiped(electionCycleId)) {
            throw new ResponseStatusException(HttpStatus.GONE,
                    "This election was force-closed; its votes and tally were withdrawn.");
        }
        return processed.existsByBallotToken(ballotToken);
    }

    private void requirePublished(UUID electionCycleId) {
        if (wipeGuard.isWiped(electionCycleId)) {
            throw new ResponseStatusException(HttpStatus.GONE,
                    "This election was force-closed; its votes and tally were withdrawn.");
        }
        if (!statusCache.isClosed(electionCycleId)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "The audit chain is published when the election closes.");
        }
    }
}
