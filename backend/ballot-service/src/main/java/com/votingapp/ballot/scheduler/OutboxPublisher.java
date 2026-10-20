package com.votingapp.ballot.scheduler;

import com.votingapp.ballot.entity.VoteOutbox;
import com.votingapp.ballot.repository.VoteOutboxRepository;
import com.votingapp.common.constants.KafkaTopics;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.List;

/**
 * Scheduled job that reads unsent outbox rows and publishes them to Kafka.
 * Runs every second. If Kafka is unavailable, rows remain unsent and are
 * retried on the next tick.
 *
 * If a row fails to publish more than `maxAttempts` times, it is skipped
 * and logged loudly. That requires manual intervention — a vote that
 * cannot be published to tally-service is effectively lost from the tally,
 * even though it is durably recorded in the `votes` table. The
 * `attempts` count and `last_error` field make this visible.
 */
@Component
public class OutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(OutboxPublisher.class);

    private final VoteOutboxRepository outboxRepo;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;
    private final int batchSize;
    private final int maxAttempts;

    public OutboxPublisher(VoteOutboxRepository outboxRepo,
                           KafkaTemplate<String, String> kafkaTemplate,
                           Clock clock,
                           @Value("${app.outbox.batch-size:100}") int batchSize,
                           @Value("${app.outbox.max-attempts:10}") int maxAttempts) {
        this.outboxRepo = outboxRepo;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publish() {
        List<VoteOutbox> unsent = outboxRepo.findUnsent(maxAttempts, PageRequest.of(0, batchSize));
        for (VoteOutbox row : unsent) {
            try {
                kafkaTemplate.send(KafkaTopics.VOTE_CAST, row.getId().toString(), row.getEventPayload())
                        .get(5, java.util.concurrent.TimeUnit.SECONDS);
                row.markSent(Instant.now(clock));
            } catch (Exception e) {
                row.recordFailure(e.getMessage(), Instant.now(clock));
                log.warn("Outbox publish failed for row {}: {}",
                        row.getId(), e.getMessage());
            }
            outboxRepo.save(row);
        }
    }
}