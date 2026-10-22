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
 * THIS SERVICE MUST NEVER SUBSCRIBE TO vote.cast OR tally.updated.
 * A test (TopicSubscriptionTest) fails the build if such a subscription
 * is added.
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
            log.error("Unexpected failure processing notification {}: {}",
                    event.requestId(), e.getMessage(), e);
            // Do not ack — retry
        }
    }
}