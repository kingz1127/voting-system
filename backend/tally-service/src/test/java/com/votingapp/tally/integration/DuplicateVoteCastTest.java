package com.votingapp.tally.integration;

import com.votingapp.common.events.VoteCastEvent;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import com.votingapp.tally.service.TallyAggregationService;
import com.votingapp.tally.service.VoteDecryptionService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;

import java.time.Instant;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Proves D12 (idempotency): processing the same vote.cast event twice
 * counts it only once.
 *
 * Does not need Kafka. Calls TallyAggregationService directly.
 */
@Testcontainers
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=localhost:9092",
        "app.crypto.aes-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class DuplicateVoteCastTest {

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
    @Autowired TallyEntryRepository tallyRepo;
    @Autowired ProcessedBallotRepository processedRepo;
    @Autowired VoteDecryptionService decryption;

    @BeforeEach
    void setUp() {
        tallyRepo.deleteAll();
        processedRepo.deleteAll();
    }

    @Test
    void secondEventForSameBallotIsIgnored() {
        UUID ballotToken = UUID.randomUUID();
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();

        // Encrypt the candidate ID using the ballot key (32 zeros in this test)
        String encrypted = encryptWithTestKey(candidateId);

        VoteCastEvent event = new VoteCastEvent(
                ballotToken, cycleId, officeId, encrypted, Instant.now());

        boolean first = aggregation.processVote(event);
        boolean second = aggregation.processVote(event);

        assertTrue(first, "First vote should be counted");
        assertFalse(second, "Second vote should be rejected as duplicate");

        assertEquals(1, tallyRepo.count(),
                "Exactly one tally entry must exist for the (cycle, office)");
        assertEquals(1, processedRepo.count(),
                "Exactly one processed_ballots row must exist");
    }

    @Test
    void differentBallotTokensCountSeparately() {
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        String encrypted = encryptWithTestKey(candidateId);

        VoteCastEvent event1 = new VoteCastEvent(
                UUID.randomUUID(), cycleId, officeId, encrypted, Instant.now());
        VoteCastEvent event2 = new VoteCastEvent(
                UUID.randomUUID(), cycleId, officeId, encrypted, Instant.now());

        assertTrue(aggregation.processVote(event1));
        assertTrue(aggregation.processVote(event2));

        assertEquals(2, tallyRepo.count(),
                "Two distinct ballots must produce two tally entries");
    }

    private String encryptWithTestKey(UUID candidateId) {
        // Use the same AES-256-GCM logic as ballot-service, with the test key.
        // This duplicates the encryption logic locally to avoid a cross-service
        // dependency in the test setup.
        try {
            javax.crypto.SecretKey key = new javax.crypto.spec.SecretKeySpec(
                    new byte[32], "AES");
            byte[] iv = new byte[12];
            new java.security.SecureRandom().nextBytes(iv);
            javax.crypto.Cipher cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key,
                    new javax.crypto.spec.GCMParameterSpec(128, iv));
            byte[] ciphertext = cipher.doFinal(
                    candidateId.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ciphertext.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ciphertext, 0, combined, iv.length, ciphertext.length);
            return java.util.Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}