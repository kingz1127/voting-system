package com.votingapp.election.config;

import com.votingapp.common.constants.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;

/** Same explicit String/String template as ballot-service (generic injection from auto-config is unreliable). */
@Configuration
public class KafkaConfig {

    @Bean
    public KafkaTemplate<String, String> kafkaTemplate(ProducerFactory<String, String> producerFactory) {
        return new KafkaTemplate<>(producerFactory);
    }

    /** Keyed by election cycle id, so all events of one cycle stay ordered on one partition. */
    @Bean
    public NewTopic electionStatusChangedTopic() {
        return TopicBuilder.name(KafkaTopics.ELECTION_STATUS_CHANGED)
                .partitions(3)
                .replicas(1)
                .build();
    }
}
