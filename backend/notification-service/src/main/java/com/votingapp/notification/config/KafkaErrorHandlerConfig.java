package com.votingapp.notification.config;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.listener.DeadLetterPublishingRecoverer;
import org.springframework.kafka.listener.DefaultErrorHandler;
import org.springframework.util.backoff.ExponentialBackOff;

/**
 * Kafka consumer error handling for {@code notification.requested}.
 *
 * <p>Installs a {@link DefaultErrorHandler} that retries up to N times with
 * exponential backoff, then routes the record to {@code <topic>.DLT} via
 * a {@link DeadLetterPublishingRecoverer}.
 *
 * <p>The retry budget is set via the {@link ExponentialBackOff} passed to
 * the handler's constructor — NOT via a setter on the handler.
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
        DeadLetterPublishingRecoverer recoverer = new DeadLetterPublishingRecoverer(
                kafkaTemplate,
                (record, ex) -> {
                    log.error("Routing to DLT after retries exhausted: topic={} partition={} offset={} error={}",
                            record.topic(), record.partition(), record.offset(),
                            ex.getClass().getSimpleName());
                    return new org.apache.kafka.common.TopicPartition(
                            record.topic() + ".DLT", record.partition());
                });

        ExponentialBackOff backOff = new ExponentialBackOff(initialIntervalMs, multiplier);
        backOff.setMaxInterval(maxIntervalMs);
        // maxAttempts via max elapsed time: sum of intervals ≈ maxAttempts.
        // Alternatively, use FixedBackOff if you want strict attempt count.
        backOff.setMaxElapsedTime(
                initialIntervalMs * (1L << (maxAttempts - 1)) > 0
                        ? Math.min(Long.MAX_VALUE,
                        initialIntervalMs * (1L << Math.min(maxAttempts - 1, 20)))
                        : 6_000_000L);

        DefaultErrorHandler handler = new DefaultErrorHandler(recoverer, backOff);
        log.info("Kafka error handler: maxAttempts={} initialIntervalMs={} multiplier={}",
                maxAttempts, initialIntervalMs, multiplier);
        return handler;
    }
}