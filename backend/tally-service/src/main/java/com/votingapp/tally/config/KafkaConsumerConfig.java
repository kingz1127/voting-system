package com.votingapp.tally.config;

import com.votingapp.common.constants.KafkaTopics;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.ConcurrentKafkaListenerContainerFactory;
import org.springframework.kafka.config.KafkaListenerContainerFactory;
import org.springframework.kafka.core.ConsumerFactory;
import org.springframework.kafka.listener.ConcurrentMessageListenerContainer;

/**
 * Kafka listener configuration.
 *
 * The container factory is auto-configured by Spring Boot based on the
 * `spring.kafka.consumer.*` and `spring.kafka.listener.*` properties. This
 * config bean adds a per-topic container factory only if we need custom
 * behavior. For Batch 7.1, we do not — the default factory works.
 *
 * The listener itself (VoteCastEventConsumer) arrives in Batch 7.2.
 */
@Configuration
public class KafkaConsumerConfig {

    // The default ConcurrentKafkaListenerContainerFactory is auto-configured
    // by Spring Boot. This bean is a placeholder for any future per-topic
    // customization. No listener is registered yet.
}