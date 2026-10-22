package com.votingapp.tally.event.impl;

import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.tally.event.TallyUpdatedEventPublisher;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

/**
 * Publishes `tally.updated` events to Kafka.
 *
 * The KafkaTemplate is injected as `KafkaTemplate<?, ?>` because Spring Boot's
 * auto-configured KafkaTemplate bean is not declared with a specific generic
 * type. Injecting `KafkaTemplate<String, Object>` or `KafkaTemplate<Object, Object>`
 * fails at startup with NoSuchBeanDefinitionException because Spring's generic
 * type matching is strict.
 *
 * The value serializer (JsonSerializer, set in application.yml) handles any
 * object passed to send(). The generic type of the injected template does not
 * restrict what can be sent.
 */
@Component
public class TallyUpdatedEventPublisherImpl implements TallyUpdatedEventPublisher {

    private final KafkaTemplate<?, ?> kafkaTemplate;

    public TallyUpdatedEventPublisherImpl(KafkaTemplate<?, ?> kafkaTemplate) {
        this.kafkaTemplate = kafkaTemplate;
    }

    @Override
    @SuppressWarnings("unchecked")
    public void publish(TallyUpdatedEvent event) {
        String key = event.electionCycleId() + ":" + event.officeId();
        ((KafkaTemplate<Object, Object>) kafkaTemplate)
                .send(KafkaTopics.TALLY_UPDATED, key, event);
    }
}