package com.votingapp.ballot.config;

import com.votingapp.common.constants.KafkaTopics;
import org.apache.kafka.clients.admin.NewTopic;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.kafka.config.TopicBuilder;

/**
 * Declares the Kafka topics ballot-service produces to.
 *
 * `vote.cast` — the vote event. Consumed by tally-service (Batch 7).
 * The payload is a VoteCastEvent from votingapp-common: ballot_token,
 * election_cycle_id, office_id, encrypted_choice, cast_at. No voter identity.
 */
@Configuration
public class KafkaTopicConfig {

    @Bean
    public NewTopic voteCastTopic() {
        return TopicBuilder.name(KafkaTopics.VOTE_CAST)
                .partitions(3)
                .replicas(1)
                .build();
    }
}