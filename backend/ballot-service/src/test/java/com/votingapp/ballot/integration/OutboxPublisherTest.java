package com.votingapp.ballot.integration;

import com.votingapp.ballot.entity.VoteOutbox;
import com.votingapp.ballot.repository.VoteOutboxRepository;
import com.votingapp.ballot.scheduler.OutboxPublisher;
import com.votingapp.common.constants.KafkaTopics;
import org.apache.kafka.clients.consumer.ConsumerConfig;
import org.apache.kafka.clients.consumer.ConsumerRecord;
import org.apache.kafka.clients.consumer.ConsumerRecords;
import org.apache.kafka.clients.consumer.KafkaConsumer;
import org.apache.kafka.common.serialization.StringDeserializer;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.containers.KafkaContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
@SpringBootTest(properties = {
        "app.outbox.poll-interval-ms=999999999"
})
class OutboxPublisherTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("ballot")
                    .withUsername("voting")
                    .withPassword("voting");

    @Container
    static final KafkaContainer kafka =
            new KafkaContainer(DockerImageName.parse("confluentinc/cp-kafka:7.6.1"));

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @Autowired VoteOutboxRepository outboxRepo;
    @Autowired OutboxPublisher publisher;

    @BeforeEach
    void setUp() {
        outboxRepo.deleteAll();
    }

    @Test
    void unsentOutboxRowIsPublishedAndMarkedSent() throws Exception {
        VoteOutbox row = outboxRepo.saveAndFlush(new VoteOutbox(
                "VoteCast", "{\"ballotToken\":\"test\"}", Instant.now()));
        assertNull(row.getSentAt());

        publisher.publish();

        VoteOutbox after = outboxRepo.findById(row.getId()).orElseThrow();
        assertNotNull(after.getSentAt(),
                "Outbox row should be marked sent after publish");
    }

    @Test
    void publishedMessageAppearsOnKafkaTopic() throws Exception {
        String payload = "{\"test\":\"" + System.nanoTime() + "\"}";
        outboxRepo.saveAndFlush(new VoteOutbox("VoteCast", payload, Instant.now()));

        publisher.publish();

        // Give Kafka a moment to receive the message
        Thread.sleep(2000);

        Properties consumerProps = new Properties();
        consumerProps.put(ConsumerConfig.BOOTSTRAP_SERVERS_CONFIG, kafka.getBootstrapServers());
        consumerProps.put(ConsumerConfig.GROUP_ID_CONFIG, "test-consumer-" + System.nanoTime());
        consumerProps.put(ConsumerConfig.AUTO_OFFSET_RESET_CONFIG, "earliest");
        consumerProps.put(ConsumerConfig.KEY_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());
        consumerProps.put(ConsumerConfig.VALUE_DESERIALIZER_CLASS_CONFIG, StringDeserializer.class.getName());

        try (KafkaConsumer<String, String> consumer = new KafkaConsumer<>(consumerProps)) {
            consumer.subscribe(Collections.singletonList(KafkaTopics.VOTE_CAST));
            boolean found = false;
            long deadline = System.currentTimeMillis() + 15_000;
            while (System.currentTimeMillis() < deadline && !found) {
                ConsumerRecords<String, String> records = consumer.poll(Duration.ofSeconds(2));
                for (ConsumerRecord<String, String> r : records) {
                    if (payload.equals(r.value())) {
                        found = true;
                        break;
                    }
                }
            }
            assertTrue(found, "Expected payload to be published to Kafka");
        }
    }
}