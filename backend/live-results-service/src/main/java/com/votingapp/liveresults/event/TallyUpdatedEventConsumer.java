package com.votingapp.liveresults.event;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.liveresults.service.ResultBroadcastService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Consumes tally.updated events from Kafka and delegates to the broadcast
 * service, which pushes the aggregate counts to subscribed WebSocket clients
 * and updates the Redis snapshot.
 *
 * Consumer group: "live-results-service" (set in application.yml).
 * Auto-offset-reset: "latest" — a restarted instance starts from the
 * current offset, not the beginning of time. That is the correct choice
 * for a live-results service: replaying the entire tally history on restart
 * is not useful. The REST snapshot endpoint provides the current state
 * from Redis, so clients that reconnect can catch up.
 */
@Component
public class TallyUpdatedEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TallyUpdatedEventConsumer.class);

    private final ResultBroadcastService broadcaster;

    public TallyUpdatedEventConsumer(ResultBroadcastService broadcaster) {
        this.broadcaster = broadcaster;
    }

    @KafkaListener(
            topics = KafkaTopics.TALLY_UPDATED,
            groupId = "live-results-service"
    )
    public void onTallyUpdated(TallyUpdatedEvent event, Acknowledgment ack) {
        try {
            broadcaster.broadcast(event);
            ack.acknowledge();
        } catch (RuntimeException e) {
            log.error("Failed to broadcast tally update for office {}: {}",
                    event.officeId(), e.getMessage(), e);
            // Do not ack — retry on next poll
        }
    }
}