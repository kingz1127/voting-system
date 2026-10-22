package com.votingapp.tally.event;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.tally.event.impl.TallyUpdatedEventPublisherImpl;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.Mockito;
import org.springframework.kafka.core.KafkaTemplate;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;

class TallyUpdatedEventPublisherImplTest {

    @SuppressWarnings({"unchecked", "rawtypes"})
    @Test
    void publishesToCorrectTopic() {
        // Mock as raw KafkaTemplate — the implementation receives a wildcard
        // KafkaTemplate<?, ?> but casts to KafkaTemplate<Object, Object>
        // internally. Verifying on the raw type avoids the wildcard capture
        // issue at compile time.
        KafkaTemplate template = Mockito.mock(KafkaTemplate.class);
        TallyUpdatedEventPublisherImpl publisher = new TallyUpdatedEventPublisherImpl(template);

        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        TallyUpdatedEvent event = new TallyUpdatedEvent(
                cycleId, officeId,
                List.of(new TallyUpdatedEvent.CandidateCount(candidateId, 5L)),
                "hash", Instant.now(), false);

        publisher.publish(event);

        ArgumentCaptor<Object> payloadCaptor = ArgumentCaptor.forClass(Object.class);
        verify(template).send(
                eq(KafkaTopics.TALLY_UPDATED),
                eq(cycleId + ":" + officeId),
                payloadCaptor.capture());

        assertEquals(event, payloadCaptor.getValue());
    }
}