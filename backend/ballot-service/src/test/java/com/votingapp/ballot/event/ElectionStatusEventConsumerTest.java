package com.votingapp.ballot.event;

import com.votingapp.ballot.service.ElectionWipeService;
import com.votingapp.common.events.ElectionStatusChangedEvent;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.kafka.support.Acknowledgment;

import java.time.Instant;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;

class ElectionStatusEventConsumerTest {

    private final ElectionWipeService wipe = Mockito.mock(ElectionWipeService.class);
    private final Acknowledgment ack = Mockito.mock(Acknowledgment.class);
    private final ElectionStatusEventConsumer consumer = new ElectionStatusEventConsumer(wipe);

    private static ElectionStatusChangedEvent closed(UUID id, String kind) {
        return new ElectionStatusChangedEvent(id, "CLOSED", kind, Instant.now(), null, "reason", Instant.now());
    }

    @Test
    void forcedCloseWipesTheCycleAndAcknowledges() {
        UUID id = UUID.randomUUID();
        consumer.onStatusChanged(closed(id, "FORCED"), ack);
        verify(wipe).wipe(id);
        verify(ack).acknowledge();
    }

    @Test
    void scheduledCloseKeepsTheVotes() {
        consumer.onStatusChanged(closed(UUID.randomUUID(), "SCHEDULED"), ack);
        verify(wipe, never()).wipe(any());
        verify(ack).acknowledge();
    }

    @Test
    void failedWipeIsNotAcknowledgedSoKafkaRedelivers() {
        UUID id = UUID.randomUUID();
        doThrow(new IllegalStateException("db down")).when(wipe).wipe(id);
        consumer.onStatusChanged(closed(id, "FORCED"), ack);
        verify(ack, never()).acknowledge();
    }
}
