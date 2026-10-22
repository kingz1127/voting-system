package com.votingapp.liveresults.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.TallyUpdatedEvent;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.messaging.converter.MappingJackson2MessageConverter;
import org.springframework.messaging.simp.stomp.StompFrameHandler;
import org.springframework.messaging.simp.stomp.StompHeaders;
import org.springframework.messaging.simp.stomp.StompSession;
import org.springframework.messaging.simp.stomp.StompSessionHandlerAdapter;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.web.socket.client.standard.StandardWebSocketClient;
import org.springframework.web.socket.messaging.WebSocketStompClient;
import org.springframework.web.socket.sockjs.client.SockJsClient;
import org.springframework.web.socket.sockjs.client.WebSocketTransport;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.utility.DockerImageName;

import java.lang.reflect.Type;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * End-to-end test of the live-results pipeline:
 *   1. A test client connects to the WebSocket endpoint (STOMP over SockJS).
 *   2. Subscribes to /topic/live-results/{cycleId}/{officeId}.
 *   3. A TallyUpdatedEvent is published to Kafka.
 *   4. live-results-service's consumer processes it and broadcasts.
 *   5. The client receives the aggregate counts.
 *
 * This test starts a real Kafka container and a real Redis container.
 * It is slow (30-60s for Kafka startup) but proves the whole chain.
 */
@Testcontainers
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
class LiveResultsWebSocketTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    @Container
    static final KafkaContainer kafka =
            new KafkaContainer(DockerImageName.parse("apache/kafka:3.8.0"));

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.data.redis.host", redis::getHost);
        r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
        r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
    }

    @LocalServerPort int port;
    @Autowired
    @SuppressWarnings("rawtypes")
    KafkaTemplate kafkaTemplate;
    @Autowired ObjectMapper objectMapper;

    private WebSocketStompClient stompClient;

    @BeforeEach
    void setUp() {
        // SockJS over plain WebSocket
        SockJsClient sockJs = new SockJsClient(
                List.of(new WebSocketTransport(new StandardWebSocketClient())));
        this.stompClient = new WebSocketStompClient(sockJs);
        this.stompClient.setMessageConverter(new MappingJackson2MessageConverter());
    }

    @Test
    void tallyUpdatedBroadcastsToWebSocketSubscribers() throws Exception {
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateA = UUID.randomUUID();
        UUID candidateB = UUID.randomUUID();

        String topic = "/topic/live-results/" + cycleId + "/" + officeId;

        // Set up a queue to capture messages from the WebSocket
        LinkedBlockingQueue<Map<String, Object>> received = new LinkedBlockingQueue<>();

        StompSession session = stompClient
                .connectAsync("ws://localhost:" + port + "/ws", new StompSessionHandlerAdapter() {})
                .get(10, TimeUnit.SECONDS);

        session.subscribe(topic, new StompFrameHandler() {
            @Override
            public Type getPayloadType(StompHeaders headers) {
                return Map.class;
            }

            @Override
            @SuppressWarnings("unchecked")
            public void handleFrame(StompHeaders headers, Object payload) {
                received.offer((Map<String, Object>) payload);
            }
        });

        // Give the WebSocket subscription time to register
        Thread.sleep(1000);

        // Publish a TallyUpdatedEvent
        TallyUpdatedEvent event = new TallyUpdatedEvent(
                cycleId, officeId,
                List.of(
                        new TallyUpdatedEvent.CandidateCount(candidateA, 5L),
                        new TallyUpdatedEvent.CandidateCount(candidateB, 3L)),
                "hash-chain-hash",
                Instant.now(),
                true  // resultsPubliclyVisible = true
        );
        kafkaTemplate.send(KafkaTopics.TALLY_UPDATED, cycleId + ":" + officeId, event);

        // Wait for the WebSocket message
        Map<String, Object> payload = received.poll(20, TimeUnit.SECONDS);
        assertNotNull(payload, "Expected to receive a WebSocket message within 20s");
        assertEquals(cycleId.toString(), payload.get("electionCycleId"));
        assertEquals(officeId.toString(), payload.get("officeId"));
        assertEquals(true, payload.get("resultsVisible"));

        @SuppressWarnings("unchecked")
        List<Map<String, Object>> candidates =
                (List<Map<String, Object>>) payload.get("candidates");
        assertNotNull(candidates);
        assertEquals(2, candidates.size());

        session.disconnect();
    }
}