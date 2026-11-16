package com.votingapp.ballot.event;

import com.votingapp.ballot.service.ElectionWipeService;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.ElectionStatusChangedEvent;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

/**
 * Wipes ballot data when an election is FORCE-closed. A normally closed
 * (timed-out) election keeps its votes. Not acknowledged on failure, so Kafka
 * redelivers until the wipe succeeds.
 */
@Component
public class ElectionStatusEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ElectionStatusEventConsumer.class);

    private final ElectionWipeService wipe;

    public ElectionStatusEventConsumer(ElectionWipeService wipe) {
        this.wipe = wipe;
    }

    @KafkaListener(topics = KafkaTopics.ELECTION_STATUS_CHANGED, groupId = "ballot-service-election")
    public void onStatusChanged(ElectionStatusChangedEvent event, Acknowledgment ack) {
        try {
            if (ElectionStatusChangedEvent.STATUS_CLOSED.equals(event.status())
                    && ElectionStatusChangedEvent.KIND_FORCED.equals(event.closureKind())) {
                wipe.wipe(event.electionCycleId());
            }
            ack.acknowledge();
        } catch (RuntimeException e) {
            log.error("Ballot wipe failed for cycle {}: {}", event.electionCycleId(), e.getMessage(), e);
            // Do not ack: redelivered and retried.
        }
    }
}
