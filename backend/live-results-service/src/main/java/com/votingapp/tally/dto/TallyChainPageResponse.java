package com.votingapp.tally.dto;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

/**
 * One window of an office's hash-chained tally, for independent verification in small pieces.
 *
 * Verify like this: start with expectedPrevious = the genesis hash (64 zeros) and sequence 1, or with the
 * previousHash / sequence of the first entry if you start mid-chain. For each entry, check
 * sequenceNumber == expected, previousHash == expectedPrevious and
 * currentHash == SHA-256Hex( cycle|office|candidate|aggregateCount|previousHash ) (UTF-8, lower-case UUIDs),
 * then expectedPrevious = currentHash.
 *
 * {@code headSequence} / {@code headHash} describe the END of the whole chain, so a verifier can confirm the
 * last entry it reached is the real head, and compare headHash with the chainHash published by live-results.
 * No voter identity and no ballot token appears anywhere.
 */
public record TallyChainPageResponse(
        UUID electionCycleId,
        UUID officeId,
        long afterSequence,
        List<TallyChainExportResponse.ChainEntry> entries,
        boolean hasMore,
        long totalEntries,
        long headSequence,
        String headHash,
        Instant exportedAt
) {
}
