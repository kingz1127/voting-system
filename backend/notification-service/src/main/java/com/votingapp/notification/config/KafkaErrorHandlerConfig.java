package com.votingapp.notification.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Kafka consumer error handling for `notification.requested`.
 *
 * <p>The default Spring Kafka behaviour on a listener exception is to
 * re-poll the same record immediately — which, with {@code failFast=true},
 * produces a tight loop retrying against an unreachable SMTP server. That
 * is not acceptable.
 *
 * <p>This configuration installs an {@link DefaultErrorHandler} that:
 * <ul>
 *   <li>Retries up to {@code app.kafka.retry.max-attempts} times
 *       (default 5) with exponential backoff starting at 30 seconds.</li>
 *   <li>After the last retry, routes the record to
 *       {@code <original-topic>.DLT} via a DeadLetterPublishingRecoverer.</li>
 *   <li>The DLT is a monitoring surface, not an active retry trigger.
 *       Replaying from the DLT is a manual operation.</li>
 * </ul>
 *
 * <p>Non-retryable exceptions (e.g. serialization errors) skip the backoff
 * and go straight to the DLT.
 */
@Configuration
public class KafkaErrorHandlerConfig {

    private static final Logger log = LoggerFactory.getLogger(KafkaErrorHandlerConfig.class);

    @Bean
    public DefaultErrorHandler notificationErrorHandler(
            KafkaTemplate<String, Object> kafkaTemplate,
            @Value("${app.kafka.retry.max-attempts:5}") int maxAttempts,
            @Value("${app.kafka.retry.initial-interval-ms:30000}") long initialIntervalMs,
            @Value("${app.kafka.retry.multiplier:2.0}") double multiplier,
            @Value("${app.kafka.retry.max-interval-ms:1800000}") long maxIntervalMs
    ) {
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(kafkaTemplate,
                (record, ex) -> {
                    log.error("Routing to DLT after retries exhausted: topic={} partition={} offset={} error={}",
                            record.topic(), record.partition(), record.offset(),
                            ex.getClass().getSimpleName());
                    return new org.apache.kafka.common.TopicPartition(
                            record.topic() + ".DLT", record.partition());
                });

        ExponentialBackOff backOff = new ExponentialBackOff(initialIntervalMs, multiplier);
        backOff.setMaxInterval(maxIntervalMs);
        backOff.setMaxElapsedTime(
                // 5 attempts × 30s×2^n, capped at maxIntervalMs per attempt,
                // plus slack. 6_000_000 ms ≈ 100 min upper bound.
                6_000_000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        // Add specific non-retryable exception types if needed. For now,
        // everything from the dispatcher is retryable because the dispatcher
        // rethrows only for TRANSIENT errors.
        handler.setMaxConsecutiveFailures(maxAttempts);
        log.info("Kafka error handler: maxAttempts={} initialIntervalMs={} multiplier={}",
                maxAttempts, initialIntervalMs, multiplier);
        return handler;
    }
}