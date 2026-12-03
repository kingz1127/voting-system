package com.votingapp.tally.event;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.tally.service.ResultBroadcastService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
public class TallyUpdatedEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(TallyUpdatedEventConsumer.class);
    private final ResultBroadcastService broadcaster;

    public TallyUpdatedEventConsumer(ResultBroadcastService broadcaster) {
        this.broadcaster = broadcaster;
    }

    @KafkaListener(
            topics = KafkaTopics.TALLY_UPDATED,
            groupId = "tally-live-results",
            properties = {
                    "spring.json.use.type.headers=false",
                    "spring.json.value.default.type=com.votingapp.common.events.TallyUpdatedEvent"
            }
    )
    public void onTallyUpdated(TallyUpdatedEvent event, Acknowledgment ack) {
        try {
            broadcaster.broadcast(event);
            ack.acknowledge();
        } catch (RuntimeException e) {
            log.error("Failed to broadcast tally update for office {}: {}", event.officeId(), e.getMessage());
        }
    }
}
