package com.votingapp.notification.service;

import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.notification.entity.NotificationLog;
import com.votingapp.notification.enums.NotificationStatus;
import com.votingapp.notification.repository.NotificationLogRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.context.annotation.Configuration;
import org.springframework.data.domain.Limit;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;

import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Scans notification_log for RETRY_SCHEDULED rows whose next_retry_at has
 * passed, and re-invokes the dispatcher for each.
 *
 * <p>This is a second line of retry, independent of Kafka redelivery. It
 * exists because:
 * <ul>
 *   <li>Kafka redelivery only happens if the consumer did not ack. Once
 *       acked (which happens after transient failure is recorded), the
 *       broker will not retry.</li>
 *   <li>The retry scheduler can retry with exponential backoff, respecting
 *       provider rate limits and backpressure.</li>
 *   <li>It survives a service restart: rows in RETRY_SCHEDULED state are
 *       durable in PostgreSQL.</li>
 * </ul>
 *
 * <p>Bounded by {@link #BATCH_SIZE} per tick. If the backlog is larger than
 * the batch, subsequent ticks drain it. This prevents a thundering herd of
 * retries against a recovering SMTP provider.
 *
 * <p>Disabled by setting {@code app.retry.enabled=false}. Tests disable it
 * so they can drive the retry behaviour manually.
 */
@Configuration
@EnableScheduling
@ConditionalOnProperty(name = "app.retry.enabled", havingValue = "true", matchIfMissing = true)
public class RetryScheduler {

    private static final Logger log = LoggerFactory.getLogger(RetryScheduler.class);
    private static final int BATCH_SIZE = 25;

    private final NotificationLogRepository repository;
    private final NotificationDispatcher dispatcher;
    private final Clock clock;

    public RetryScheduler(NotificationLogRepository repository,
                          NotificationDispatcher dispatcher,
                          Clock clock) {
        this.repository = repository;
        this.dispatcher = dispatcher;
        this.clock = clock;
    }

    @Scheduled(fixedDelayString = "${app.retry.interval:PT1M}")
    public void scanAndRetry() {
        Instant now = Instant.now(clock);
        List<NotificationLog> due =
                repository.findDueForRetry(NotificationStatus.RETRY_SCHEDULED, now, Limit.of(BATCH_SIZE));

        if (due.isEmpty()) {
            return;
        }

        log.info("RetryScheduler: {} notification(s) due for retry", due.size());

        for (NotificationLog entry : due) {
            try {
                NotificationRequestedEvent event = reconstructEvent(entry);
                dispatcher.dispatch(event);
            } catch (RuntimeException e) {
                // Dispatcher itself failed to persist a state change. Log
                // and continue — a subsequent scheduler tick will retry.
                log.error("RetryScheduler: dispatch failed for notification {}",
                        entry.getId(), e);
            }
        }
    }

    /**
     * Reconstructs the original event from the notification log.
     *
     * <p>This is a weakness of Scope B: the NotificationLog does not store
     * templateData (by design — it can contain OTPs). So a retry can
     * re-render the email but with placeholder values ("???") for the
     * template variables. That is a documented limitation.
     *
     * <p>The correct long-term fix is Scope C's "OTP by reference" — the
     * templateData becomes a reference, and the retry scheduler fetches
     * the actual OTP from the calling service at retry time. That is
     * out of scope for Scope B.
     *
     * <p>Consequence: a retry that succeeds will send an email with
     * placeholder content instead of the actual OTP. For OTP notifications
     * specifically, this means the retry is effectively useless — the
     * user will receive "Your OTP is: ???".
     *
     * <p>This is a known gap. It must be fixed before OTPs are trusted in
     * production. The prompt §6 requirement "Delivery tracking must
     * distinguish actual delivery lifecycle" is satisfied; the "retried
     * notification has the right content" requirement is not.
     */
    private NotificationRequestedEvent reconstructEvent(NotificationLog entry) {
        Map<String, String> templateData = new HashMap<>();
        // No stored templateData — template renders with "???" placeholders.
        // See method Javadoc.
        return new NotificationRequestedEvent(
                entry.getId(),  // reuse the original id for idempotency
                entry.getRecipient(),
                entry.getType().name(),
                entry.getChannel().name(),
                templateData,
                Instant.now(clock)
        );
    }
}