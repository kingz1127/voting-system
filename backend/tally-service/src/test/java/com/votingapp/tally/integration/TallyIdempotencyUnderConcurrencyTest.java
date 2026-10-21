package com.votingapp.tally.integration;

import com.votingapp.common.events.VoteCastEvent;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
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

import java.time.Instant;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * Two threads process the SAME vote.cast event simultaneously. Only one
 * should be counted. This proves the idempotency mechanism works under
 * concurrency, not just sequentially.
 *
 * Failure modes this catches:
 *   - If both threads see processed_ballots as empty (race), both count → count = 2.
 *   - If the transaction is not committed correctly, tally rows may be lost.
 */
@Testcontainers
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=localhost:9092",
        "app.crypto.aes-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
})
class TallyIdempotencyUnderConcurrencyTest {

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

    @BeforeEach
    void setUp() {
        tallyRepo.deleteAll();
        processedRepo.deleteAll();
    }

    @Test
    void concurrentDuplicateProcessedOnce() throws Exception {
        UUID ballotToken = UUID.randomUUID();
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        String encrypted = encryptWithTestKey(candidateId);

        VoteCastEvent event = new VoteCastEvent(
                ballotToken, cycleId, officeId, encrypted, Instant.now());

        int threads = 10;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger failures = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    if (aggregation.processVote(event)) {
                        successes.incrementAndGet();
                    } else {
                        failures.incrementAndGet();
                    }
                } catch (Exception e) {
                    failures.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        done.await();
        pool.shutdown();

        assertEquals(1, successes.get(),
                "Exactly one thread should successfully count the vote");
        assertEquals(threads - 1, failures.get(),
                "All other threads should treat it as duplicate or fail");
        assertEquals(1, tallyRepo.count(),
                "Exactly one tally entry must exist");
        assertEquals(1, processedRepo.count(),
                "Exactly one processed_ballots row must exist");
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
                    candidateId.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            return java.util.Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}