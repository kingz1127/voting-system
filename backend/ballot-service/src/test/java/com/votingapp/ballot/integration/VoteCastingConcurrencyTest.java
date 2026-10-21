package com.votingapp.ballot.integration;

import com.votingapp.ballot.entity.VoterBallotStatus;
import com.votingapp.ballot.repository.VoteRepository;
import com.votingapp.ballot.repository.VoterBallotStatusRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.dao.DataIntegrityViolationException;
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
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=localhost:9092",
        "app.outbox.poll-interval-ms=999999999"
})
class VoteCastingConcurrencyTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("ballot")
                    .withUsername("voting")
                    .withPassword("voting");

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
    }

    @Autowired VoterBallotStatusRepository statusRepo;
    @Autowired VoteRepository voteRepo;

    @BeforeEach
    void setUp() {
        statusRepo.deleteAll();
        voteRepo.deleteAll();
    }

    @Test
    void concurrentVoteAttemptsAllowExactlyOne() throws Exception {
        UUID voterId = UUID.randomUUID();
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        Instant now = Instant.now();

        int threads = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        AtomicInteger successes = new AtomicInteger();
        AtomicInteger constraintViolations = new AtomicInteger();
        AtomicInteger otherErrors = new AtomicInteger();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                try {
                    start.await();
                    statusRepo.saveAndFlush(new VoterBallotStatus(
                            voterId, cycleId, officeId, now, now));
                    successes.incrementAndGet();
                } catch (DataIntegrityViolationException e) {
                    constraintViolations.incrementAndGet();
                } catch (Exception e) {
                    otherErrors.incrementAndGet();
                } finally {
                    done.countDown();
                }
            });
        }

        start.countDown();
        done.await();
        pool.shutdown();

        assertEquals(1, successes.get(),
                "Exactly one vote must succeed. Successes: " + successes.get());
        assertEquals(99, constraintViolations.get(),
                "Exactly 99 must fail with DataIntegrityViolationException. Got: "
                        + constraintViolations.get());
        assertEquals(0, otherErrors.get(),
                "No unexpected errors allowed. Got: " + otherErrors.get());
        assertTrue(statusRepo.count() == 1,
                "Exactly one row in voter_ballot_status");
    }
}