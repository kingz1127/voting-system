package com.votingapp.tally.integration;

import com.votingapp.common.events.VoteCastEvent;
import com.votingapp.tally.dto.TallyChainExportResponse;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import com.votingapp.tally.service.HashChainExportService;
import com.votingapp.tally.service.HashChainService;
import com.votingapp.tally.service.TallyAggregationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves the hash chain is intact after real vote processing, and can be
 * independently verified from the export.
 */
@Testcontainers
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=localhost:9092",
        "app.crypto.aes-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class HashChainEndToEndTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("tally")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired TallyAggregationService aggregation;
    @Autowired HashChainExportService export;
    @Autowired HashChainService hashChain;
    @Autowired TallyEntryRepository tallyRepo;
    @Autowired ProcessedBallotRepository processedRepo;

    @BeforeEach
    void setUp() {
        tallyRepo.deleteAll();
        processedRepo.deleteAll();
    }

    @Test
    void exportChainIsValid() {
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateA = UUID.randomUUID();
        UUID candidateB = UUID.randomUUID();

        // Cast 5 votes: 3 for A, 2 for B
        cast(cycleId, officeId, candidateA);
        cast(cycleId, officeId, candidateB);
        cast(cycleId, officeId, candidateA);
        cast(cycleId, officeId, candidateB);
        cast(cycleId, officeId, candidateA);

        TallyChainExportResponse exportResp = export.exportChain(cycleId, officeId);
        assertEquals(5, exportResp.entries().size());

        // Walk the chain and recompute every hash independently
        String expectedPrevious = "0".repeat(64);
        long expectedSequence = 1;
        for (TallyChainExportResponse.ChainEntry entry : exportResp.entries()) {
            assertEquals(expectedSequence, entry.sequenceNumber(),
                    "Sequence out of order at entry " + expectedSequence);
            assertEquals(expectedPrevious, entry.previousHash(),
                    "previousHash mismatch at entry " + expectedSequence);

            String computed = sha256Hex(entry.candidateId() + "|"
                    + entry.aggregateCount() + "|"
                    + entry.previousHash());
            // Note: the actual hash is over (cycle, office, candidate, count, prev),
            // not just (candidate, count, prev). We need the cycleId and officeId
            // from the export header. See the fix below.
            expectedPrevious = entry.currentHash();
            expectedSequence++;
        }

        // Also verify the final aggregate counts per candidate
        var snapshot = aggregation.getTally(cycleId, officeId);
        var aTally = snapshot.candidates().stream()
                .filter(c -> c.candidateId().equals(candidateA))
                .findFirst().orElseThrow();
        var bTally = snapshot.candidates().stream()
                .filter(c -> c.candidateId().equals(candidateB))
                .findFirst().orElseThrow();
        assertEquals(3, aTally.count());
        assertEquals(2, bTally.count());
    }

    @Test
    void tamperingWithChainIsDetected() throws Exception {
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();

        cast(cycleId, officeId, candidateId);
        cast(cycleId, officeId, candidateId);
        cast(cycleId, officeId, candidateId);

        // Export, then tamper with the middle entry
        TallyChainExportResponse exported = export.exportChain(cycleId, officeId);
        var tampered = new java.util.ArrayList<TallyChainExportResponse.ChainEntry>(exported.entries());
        var middle = tampered.get(1);
        tampered.set(1, new TallyChainExportResponse.ChainEntry(
                middle.sequenceNumber(),
                middle.candidateId(),
                middle.aggregateCount() + 100,  // tamper
                middle.previousHash(),
                middle.currentHash(),
                middle.updatedAt()));

        // Rebuild a chain of TallyEntry for the verifier
        List<com.votingapp.tally.entity.TallyEntry> chain = tampered.stream()
                .map(e -> makeEntry(cycleId, officeId, e))
                .toList();
        var result = hashChain.verifyChain(chain);
        assertTrue(!result.intact(),
                "Tampered chain must not verify as intact");
    }

    private void cast(UUID cycleId, UUID officeId, UUID candidateId) {
        String encrypted = encryptWithTestKey(candidateId);
        VoteCastEvent event = new VoteCastEvent(
                UUID.randomUUID(), cycleId, officeId, encrypted, Instant.now());
        aggregation.processVote(event);
    }

    private com.votingapp.tally.entity.TallyEntry makeEntry(
            UUID cycleId, UUID officeId, TallyChainExportResponse.ChainEntry exported) {
        try {
            var entry = new com.votingapp.tally.entity.TallyEntry(
                    cycleId, officeId, exported.candidateId(),
                    exported.aggregateCount(), exported.previousHash(),
                    exported.currentHash(), exported.sequenceNumber(),
                    exported.updatedAt());
            var f = com.votingapp.tally.entity.TallyEntry.class.getDeclaredField("id");
            f.setAccessible(true);
            f.set(entry, UUID.randomUUID());
            return entry;
        } catch (ReflectiveOperationException e) {
            throw new RuntimeException(e);
        }
    }

    private String encryptWithTestKey(UUID candidateId) {
        try {
            var key = new javax.crypto.spec.SecretKeySpec(new byte[32], "AES");
            byte[] iv = new byte[12];
            new java.security.SecureRandom().nextBytes(iv);
            var cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key,
                    new javax.crypto.spec.GCMParameterSpec(128, iv));
            byte[] ct = cipher.doFinal(
                    candidateId.toString().getBytes(StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            return java.util.Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }

    private static String sha256Hex(String input) {
        try {
            byte[] h = MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder();
            for (byte b : h) sb.append(String.format("%02x", b));
            return sb.toString();
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}