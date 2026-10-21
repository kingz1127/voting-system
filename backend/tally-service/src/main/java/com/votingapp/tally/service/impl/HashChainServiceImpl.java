package com.votingapp.tally.service.impl;

import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.service.HashChainService;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.List;
import java.util.UUID;

@Service
public class HashChainServiceImpl implements HashChainService {

    @Override
    public String computeHash(UUID electionCycleId, UUID officeId, UUID candidateId,
                              long aggregateCount, String previousHash) {
        String canonical = electionCycleId + "|"
                + officeId + "|"
                + candidateId + "|"
                + aggregateCount + "|"
                + previousHash;
        return sha256Hex(canonical);
    }

    @Override
    public ChainVerificationResult verifyChain(List<TallyEntry> chain) {
        if (chain == null || chain.isEmpty()) {
            return ChainVerificationResult.ok();
        }

        String expectedPrevious = GENESIS_HASH;
        long expectedSequence = 1;
        UUID previousId = null;

        for (TallyEntry entry : chain) {
            if (entry.getSequenceNumber() != expectedSequence) {
                return ChainVerificationResult.broken(entry.getId(),
                        "Sequence out of order: expected " + expectedSequence
                                + ", got " + entry.getSequenceNumber());
            }
            if (!expectedPrevious.equals(entry.getPreviousHash())) {
                return ChainVerificationResult.broken(entry.getId(),
                        "previous_hash mismatch: expected " + expectedPrevious
                                + ", got " + entry.getPreviousHash()
                                + (previousId != null ? " (previous entry id: " + previousId + ")" : ""));
            }
            String computed = computeHash(entry.getElectionCycleId(),
                    entry.getOfficeId(),
                    entry.getCandidateId(),
                    entry.getAggregateCount(),
                    entry.getPreviousHash());
            if (!computed.equals(entry.getCurrentHash())) {
                return ChainVerificationResult.broken(entry.getId(),
                        "current_hash mismatch: stored " + entry.getCurrentHash()
                                + ", computed " + computed);
            }
            expectedPrevious = entry.getCurrentHash();
            expectedSequence++;
            previousId = entry.getId();
        }
        return ChainVerificationResult.ok();
    }

    private static String sha256Hex(String input) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}