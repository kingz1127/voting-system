package com.votingapp.liveresults.event;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.ElectionStatusChangedEvent;
import com.votingapp.liveresults.service.ElectionLifecycleService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.kafka.support.Acknowledgment;
import org.springframework.stereotype.Component;

@Component
public class ElectionStatusEventConsumer {

    private static final Logger log = LoggerFactory.getLogger(ElectionStatusEventConsumer.class);

    private final ElectionLifecycleService lifecycle;

    public ElectionStatusEventConsumer(ElectionLifecycleService lifecycle) {
        this.lifecycle = lifecycle;
    }

    @KafkaListener(topics = KafkaTopics.ELECTION_STATUS_CHANGED, groupId = "live-results-election")
    public void onStatusChanged(ElectionStatusChangedEvent event, Acknowledgment ack) {
        try {
            if (ElectionStatusChangedEvent.STATUS_CLOSED.equals(event.status())) {
                if (ElectionStatusChangedEvent.KIND_FORCED.equals(event.closureKind())) {
                    lifecycle.wipe(event.electionCycleId(), event.reason());
                } else if (ElectionStatusChangedEvent.KIND_SCHEDULED.equals(event.closureKind())) {
                    lifecycle.retain(event.electionCycleId(), event.closedAt());
                }
            }
            ack.acknowledge();
        } catch (RuntimeException e) {
            log.error("Live-results lifecycle handling failed for cycle {}: {}",
                    event.electionCycleId(), e.getMessage(), e);
        }
    }
}
