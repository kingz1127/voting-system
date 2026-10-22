package com.votingapp.tally.config;

import com.votingapp.common.events.TallyUpdatedEvent;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

@Configuration
public class KafkaConfig {

    @Bean
    public KafkaTemplate<String, TallyUpdatedEvent> tallyUpdatedTemplate(
            ProducerFactory<String, TallyUpdatedEvent> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }
}