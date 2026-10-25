package com.votingapp.notification.event;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.NotificationRequestedEvent;
import com.votingapp.notification.service.NotificationDispatcher;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Consumes `notification.requested` events only.
 *
 * <p>THIS SERVICE MUST NEVER SUBSCRIBE TO vote.cast OR tally.updated.
 * A test (TopicSubscriptionTest) fails the build if such a subscription
 * is added.
 *
 * <p>Ack policy:
 * <ul>
 *   <li>Successful dispatch → ack.</li>
 *   <li>Permanent failure → ack (retry will never help; the log row is the
 *       record that delivery failed).</li>
 *   <li>Transient failure → do not ack; Kafka redelivers.</li>
 * </ul>
 *
 * <p>The dispatcher implements idempotency (see NotificationDispatcherImpl),
 * so a duplicate delivery is safe.
 */
@Component
public class NotificationEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventConsumer.class);

    private final NotificationDispatcher dispatcher;

    public NotificationEventConsumer(NotificationDispatcher dispatcher) {
        this.dispatcher = dispatcher;
    }

    @KafkaListener(
            topics = KafkaTopics.NOTIFICATION_REQUESTED,
            groupId = "notification-service"
    )
    public void onNotificationRequested(NotificationRequestedEvent event, Acknowledgment ack) {
        try {
            dispatcher.dispatch(event);
            ack.acknowledge();
        } catch (RuntimeException e) {
            // Dispatcher rethrew because failFast=true and the failure is
            // transient. Do NOT ack; let Kafka redeliver.
            //
            // The dispatcher has already persisted the attempt into
            // notification_log with status RETRY_SCHEDULED. On redelivery,
            // the idempotency check will skip if the retry scheduler has
            // already succeeded, or retry if it has not.
            log.error("Transient failure processing notification {}; not acking: {}",
                    event.requestId(), e.getMessage());
        }
    }
}