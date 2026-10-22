package com.votingapp.liveresults.integration;

import com.votingapp.liveresults.service.ResultBroadcastService;
import com.votingapp.common.events.TallyUpdatedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.SpyBean;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Verifies the results visibility policy:
 *   - If resultsPubliclyVisible=true in the event, the payload contains
 *     candidate counts.
 *   - If resultsPubliclyVisible=false, the payload contains only a "not yet
 *     visible" message and no candidate counts.
 *
 * This test does NOT need a Kafka container — it tests the broadcast service
 * directly. That keeps it fast.
 */
@Testcontainers
@SpringBootTest(properties = {
        "spring.kafka.bootstrap-servers=localhost:9092",
        "app.outbox.poll-interval-ms=999999999"
})
class LiveResultsVisibilityTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.data.redis.host", redis::getHost);
        r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @SpyBean
    ResultBroadcastService broadcaster;

    @Autowired
    StringRedisTemplate redisTemplate;

    @org.junit.jupiter.api.BeforeEach
    void setUp() {
        redisTemplate.getConnectionFactory().getConnection().serverCommands().flushAll();
    }

    @Test
    void visibleEventBroadcastsCounts() {
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();

        TallyUpdatedEvent event = new TallyUpdatedEvent(
                cycleId, officeId,
                List.of(new TallyUpdatedEvent.CandidateCount(candidateId, 5L)),
                "hash", Instant.now(), true);

        broadcaster.broadcast(event);

        // Verify Redis snapshot has candidates
        String snapshot = redisTemplate.opsForValue()
                .get("live-results:snapshot:" + cycleId + ":" + officeId);
        assertTrue(snapshot != null && snapshot.contains("candidates"),
                "Snapshot should contain candidate counts when visible");
    }

    @Test
    void invisibleEventBroadcastsOnlyMessage() {
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();

        TallyUpdatedEvent event = new TallyUpdatedEvent(
                cycleId, officeId,
                List.of(new TallyUpdatedEvent.CandidateCount(candidateId, 5L)),
                "hash", Instant.now(), false);

        broadcaster.broadcast(event);

        String snapshot = redisTemplate.opsForValue()
                .get("live-results:snapshot:" + cycleId + ":" + officeId);
        assertTrue(snapshot != null, "Snapshot must exist");
        assertTrue(!snapshot.contains("candidates"),
                "Snapshot must NOT contain candidate counts when invisible");
        assertTrue(snapshot.contains("Results will be published"),
                "Snapshot must contain the visibility notice");
    }
}