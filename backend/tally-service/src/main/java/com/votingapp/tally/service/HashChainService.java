package com.votingapp.tally.service;

import com.votingapp.tally.entity.TallyEntry;

import java.util.UUID;

/**
 * Computes and verifies the SHA-256 hash that chains tally entries together.
 *
 * The hash of each entry is SHA-256 of the canonical serialization:
 *
 *   election_cycle_id || "|" ||
 *   office_id         || "|" ||
 *   candidate_id      || "|" ||
 *   aggregate_count   || "|" ||
 *   previous_hash
 *
 * The `|` separator prevents ambiguity (e.g., two UUIDs that happen to
 * concatenate to the same string as a different pair).
 *
 * The genesis hash for a new chain is 64 zeros ("0" * 64). It has no
 * previous entry to link to.
 *
 * Any modification to any earlier row breaks the chain: recomputing the
 * hash of a later row will not match the stored `previous_hash`. The
 * verification utility (Batch 7.3) walks the chain and reports the first
 * broken link.
 */
public interface HashChainService {

    String GENESIS_HASH = "0".repeat(64);

    /**
     * Compute the hash of a single entry.
     */
    String computeHash(UUID electionCycleId, UUID officeId, UUID candidateId,
                       long aggregateCount, String previousHash);

    /**
     * Walk the chain for a given (election_cycle, office) and return the
     * first entry that fails hash verification, or null if the chain is
     * intact. An entry is verified if:
     *   - Its sequence number is 1 + previous entry's sequence.
     *   - Its previous_hash equals the previous entry's current_hash.
     *   - Its current_hash equals computeHash(...).
     *
     * The first entry (sequence 1) must have previous_hash = GENESIS_HASH.
     */
    ChainVerificationResult verifyChain(java.util.List<TallyEntry> chain);

    record ChainVerificationResult(boolean intact, UUID brokenEntryId, String reason) {
        public static ChainVerificationResult ok() {
            return new ChainVerificationResult(true, null, null);
        }
        public static ChainVerificationResult broken(UUID entryId, String reason) {
            return new ChainVerificationResult(false, entryId, reason);
        }
    }
}