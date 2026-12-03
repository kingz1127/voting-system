package com.votingapp.tally.event;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.ElectionStatusChangedEvent;
import com.votingapp.tally.service.ElectionLifecycleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * FORCED close  -> wipe the tally for the cycle.
 * SCHEDULED close -> publish the final counts as publicly visible.
 * Not acknowledged on failure, so Kafka redelivers (both actions are idempotent).
 */
@Component
public class ElectionStatusEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ElectionStatusEventConsumer.class);

    private final ElectionLifecycleService lifecycle;

    public ElectionStatusEventConsumer(ElectionLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @KafkaListener(
            topics = KafkaTopics.ELECTION_STATUS_CHANGED,
            groupId = "tally-service-election",
            properties = {
                    "spring.json.use.type.headers=false",
                    "spring.json.value.default.type=com.votingapp.common.events.ElectionStatusChangedEvent"
            }
    )
    public void onStatusChanged(ElectionStatusChangedEvent event, Acknowledgment ack) {
        try {
            if (ElectionStatusChangedEvent.STATUS_CLOSED.equals(event.status())) {
                if (ElectionStatusChangedEvent.KIND_FORCED.equals(event.closureKind())) {
                    lifecycle.onForcedClose(event.electionCycleId());
                } else if (ElectionStatusChangedEvent.KIND_SCHEDULED.equals(event.closureKind())) {
                    lifecycle.onScheduledClose(event.electionCycleId());
                }
            }
            ack.acknowledge();
        } catch (RuntimeException e) {
            log.error("Tally lifecycle handling failed for cycle {}: {}", event.electionCycleId(), e.getMessage(), e);
        }
    }
}
