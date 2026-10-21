package com.votingapp.tally.service;

import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.service.impl.HashChainServiceImpl;
import org.junit.jupiter.api.Test;

import java.lang.reflect.Field;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class HashChainServiceImplTest {

    private final HashChainServiceImpl service = new HashChainServiceImpl();

    @Test
    void genesisHashIsAllZeros() {
        assertEquals(64, HashChainService.GENESIS_HASH.length());
        assertEquals("0".repeat(64), HashChainService.GENESIS_HASH);
    }

    @Test
    void computeHashIsDeterministic() {
        UUID cycle = UUID.randomUUID();
        UUID office = UUID.randomUUID();
        UUID candidate = UUID.randomUUID();
        String prev = HashChainService.GENESIS_HASH;

        String h1 = service.computeHash(cycle, office, candidate, 1L, prev);
        String h2 = service.computeHash(cycle, office, candidate, 1L, prev);
        assertEquals(h1, h2);
        assertEquals(64, h1.length());
    }

    @Test
    void computeHashChangesWithEveryInput() {
        UUID cycle = UUID.randomUUID();
        UUID office = UUID.randomUUID();
        UUID candidate = UUID.randomUUID();
        String prev = HashChainService.GENESIS_HASH;

        String base = service.computeHash(cycle, office, candidate, 1L, prev);

        assertNotEquals(base, service.computeHash(UUID.randomUUID(), office, candidate, 1L, prev));
        assertNotEquals(base, service.computeHash(cycle, UUID.randomUUID(), candidate, 1L, prev));
        assertNotEquals(base, service.computeHash(cycle, office, UUID.randomUUID(), 1L, prev));
        assertNotEquals(base, service.computeHash(cycle, office, candidate, 2L, prev));
        assertNotEquals(base, service.computeHash(cycle, office, candidate, 1L, "a".repeat(64)));
    }

    @Test
    void emptyChainIsIntact() {
        HashChainService.ChainVerificationResult result =
                service.verifyChain(List.of());
        assertTrue(result.intact());
        assertNull(result.brokenEntryId());
    }

    @Test
    void validChainIsIntact() {
        List<TallyEntry> chain = buildChain(5, 1);
        HashChainService.ChainVerificationResult result = service.verifyChain(chain);
        assertTrue(result.intact(),
                "Expected chain to be intact, got: " + result.reason());
    }

    @Test
    void tamperedAggregateCountIsDetected() {
        List<TallyEntry> chain = buildChain(5, 1);
        TallyEntry target = chain.get(2);
        // Tamper with count
        try {
            Field f = TallyEntry.class.getDeclaredField("aggregateCount");
            f.setAccessible(true);
            f.set(target, 999L);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }

        HashChainService.ChainVerificationResult result = service.verifyChain(chain);
        assertFalse(result.intact());
        assertEquals(target.getId(), result.brokenEntryId());
    }

    @Test
    void tamperedCandidateIsDetected() {
        List<TallyEntry> chain = buildChain(5, 1);
        TallyEntry target = chain.get(3);
        try {
            Field f = TallyEntry.class.getDeclaredField("candidateId");
            f.setAccessible(true);
            f.set(target, UUID.randomUUID());
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException(e);
        }

        HashChainService.ChainVerificationResult result = service.verifyChain(chain);
        assertFalse(result.intact());
        assertEquals(target.getId(), result.brokenEntryId());
    }

    @Test
    void missingMiddleEntryIsDetected() {
        List<TallyEntry> chain = buildChain(5, 1);
        chain.remove(2);

        HashChainService.ChainVerificationResult result = service.verifyChain(chain);
        assertFalse(result.intact());
    }

    /**
     * Build a valid chain of N entries.
     */
    private List<TallyEntry> buildChain(int n, long cycleSeed) {
        List<TallyEntry> chain = new ArrayList<>();
        UUID election = UUID.randomUUID();
        UUID office = UUID.randomUUID();
        String prev = HashChainService.GENESIS_HASH;
        for (long i = 1; i <= n; i++) {
            UUID candidate = UUID.randomUUID();
            long count = i;
            String current = service.computeHash(election, office, candidate, count, prev);
            TallyEntry entry = new TallyEntry(
                    election, office, candidate, count, prev, current, i, Instant.now());
            setId(entry, UUID.randomUUID());
            chain.add(entry);
            prev = current;
        }
        return chain;
    }

    private static void setId(TallyEntry entry, UUID id) {
        try {
            Field f = TallyEntry.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(entry, id);
        } catch (ReflectiveOperationException e) {
            throw new IllegalStateException("test reflection failed", e);
        }
    }
}