package com.votingapp.election.scheduler;

import com.votingapp.election.entity.ElectionOutbox;
import com.votingapp.election.repository.ElectionOutboxRepository;
import org.apache.kafka.clients.producer.ProducerRecord;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.PageRequest;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.concurrent.TimeUnit;

/**
 * Publishes unsent election outbox rows to Kafka. Rows stay unsent (and are
 * retried every tick) while Kafka is down, so a force-close wipe is never lost.
 */
@Component
public class ElectionOutboxPublisher {

    private static final Logger log = LoggerFactory.getLogger(ElectionOutboxPublisher.class);

    private final ElectionOutboxRepository outbox;
    private final KafkaTemplate<String, String> kafkaTemplate;
    private final Clock clock;
    private final int batchSize;
    private final int maxAttempts;

    public ElectionOutboxPublisher(ElectionOutboxRepository outbox,
                                   KafkaTemplate<String, String> kafkaTemplate,
                                   Clock clock,
                                   @Value("${app.outbox.batch-size:50}") int batchSize,
                                   @Value("${app.outbox.max-attempts:50}") int maxAttempts) {
        this.outbox = outbox;
        this.kafkaTemplate = kafkaTemplate;
        this.clock = clock;
        this.batchSize = batchSize;
        this.maxAttempts = maxAttempts;
    }

    @Scheduled(fixedDelayString = "${app.outbox.poll-interval-ms:1000}")
    @Transactional
    public void publish() {
        List<ElectionOutbox> unsent = outbox.findUnsent(maxAttempts, PageRequest.of(0, batchSize));
        for (ElectionOutbox row : unsent) {
            try {
                ProducerRecord<String, String> record =
                        new ProducerRecord<>(row.getTopic(), null, row.getEventKey(), row.getEventPayload());
                // Lets spring-kafka's JsonDeserializer bind the payload to the event class.
                record.headers().add("__TypeId__", row.getTypeId().getBytes(StandardCharsets.UTF_8));
                kafkaTemplate.send(record).get(5, TimeUnit.SECONDS);
                row.markSent(Instant.now(clock));
            } catch (Exception e) {
                row.recordFailure(e.getMessage());
                log.warn("Election outbox publish failed for row {} (attempt {}): {}",
                        row.getId(), row.getAttempts(), e.getMessage());
                if (e instanceof InterruptedException) {
                    Thread.currentThread().interrupt();
                }
            }
            outbox.save(row);
        }
    }
}
