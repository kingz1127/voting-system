package com.votingapp.tally.service;

import com.votingapp.tally.dto.TallyChainExportResponse;

import java.util.UUID;

/**
 * Exports the hash-chained tally for external verification.
 *
 * The exported JSON is designed to be self-contained: an external verifier
 * does NOT need access to the database, the AES key, or any internal state.
 * They only need to know the hash function and canonical serialization
 * documented in HashChainService.
 */
public interface HashChainExportService {

    TallyChainExportResponse exportChain(UUID electionCycleId, UUID officeId);
}