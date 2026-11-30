package com.votingapp.tally.integration;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.constants.KafkaTopics;
import com.votingapp.common.events.VoteCastEvent;
import com.votingapp.tally.dto.TallyResponse;
import com.votingapp.tally.repository.ProcessedBallotRepository;
import com.votingapp.tally.repository.TallyEntryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.server.LocalServerPort;
import org.springframework.kafka.core.DefaultKafkaProducerFactory;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.kafka.core.ProducerFactory;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.kafka.KafkaContainer;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.containers.PostgreSQLContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

@Testcontainers
@SpringBootTest(
        webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT,
        properties = {
                "app.crypto.aes-key=AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA="
        })
class EndToEndVotePipelineTest {

    @Container
    static final PostgreSQLContainer<?> postgres =
            new PostgreSQLContainer<>("postgres:16.3-alpine")
                    .withDatabaseName("tally")
                    .withUsername("voting")
                    .withPassword("voting");

    @Container
    static final KafkaContainer kafka =
            new KafkaContainer(DockerImageName.parse("apache/kafka:3.8.0"))
                    .withStartupTimeout(Duration.ofMinutes(3));

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    @DynamicPropertySource
    static void props(DynamicPropertyRegistry r) {
        r.add("spring.datasource.url", postgres::getJdbcUrl);
        r.add("spring.datasource.username", postgres::getUsername);
        r.add("spring.datasource.password", postgres::getPassword);
        r.add("spring.kafka.bootstrap-servers", kafka::getBootstrapServers);
        r.add("spring.data.redis.host", redis::getHost);
        r.add("spring.data.redis.port", () -> redis.getMappedPort(6379));
    }

    @Autowired TallyEntryRepository tallyRepo;
    @Autowired ProcessedBallotRepository processedRepo;
    @Autowired ObjectMapper objectMapper;
    @LocalServerPort int serverPort;

    private KafkaTemplate<String, VoteCastEvent> kafkaTemplate;
    private HttpClient httpClient;

    @BeforeEach
    void setUp() {
        tallyRepo.deleteAll();
        processedRepo.deleteAll();

        Map<String, Object> producerConfig = new HashMap<>();
        producerConfig.put("bootstrap.servers", kafka.getBootstrapServers());
        producerConfig.put("key.serializer",
                "org.apache.kafka.common.serialization.StringSerializer");
        producerConfig.put("value.serializer",
                "org.springframework.kafka.support.serializer.JsonSerializer");
        producerConfig.put("spring.json.type.mapping",
                VoteCastEvent.class.getName() + ":" + VoteCastEvent.class.getName());

        ProducerFactory<String, VoteCastEvent> pf =
                new DefaultKafkaProducerFactory<>(producerConfig);
        this.kafkaTemplate = new KafkaTemplate<>(pf);
        this.httpClient = HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(5))
                .build();
    }

    @Test
    void votePublishedToKafkaIsCountedByTally() throws Exception {
        UUID ballotToken = UUID.randomUUID();
        UUID cycleId = UUID.randomUUID();
        UUID officeId = UUID.randomUUID();
        UUID candidateId = UUID.randomUUID();
        String encrypted = encryptWithTestKey(candidateId);

        VoteCastEvent event = new VoteCastEvent(
                ballotToken, cycleId, officeId, encrypted, Instant.now());

        kafkaTemplate.send(KafkaTopics.VOTE_CAST, ballotToken.toString(), event).get();

        TallyResponse tally = null;
        long deadline = System.currentTimeMillis() + 20_000;
        while (System.currentTimeMillis() < deadline) {
            try {
                HttpRequest req = HttpRequest.newBuilder()
                        .uri(URI.create("http://localhost:" + serverPort
                                + "/tally/" + officeId
                                + "?electionCycleId=" + cycleId))
                        .header("X-User-Id", UUID.randomUUID().toString())
                        .header("X-User-Role", "VOTER")
                        .timeout(Duration.ofSeconds(3))
                        .GET()
                        .build();
                HttpResponse<String> resp = httpClient.send(req,
                        HttpResponse.BodyHandlers.ofString());
                if (resp.statusCode() == 200) {
                    tally = objectMapper.readValue(resp.body(), TallyResponse.class);
                    if (tally != null && !tally.candidates().isEmpty()) {
                        break;
                    }
                }
            } catch (Exception e) {
                // Retry
            }
            Thread.sleep(500);
        }

        assertNotNull(tally, "Tally must be reachable after vote is processed");
        assertTrue(!tally.candidates().isEmpty(),
                "Tally should have at least one candidate after the vote is processed");
        assertEquals(1, tally.candidates().size(),
                "Exactly one candidate should have votes");
        assertEquals(candidateId, tally.candidates().get(0).candidateId());
        assertEquals(1, tally.candidates().get(0).count(),
                "Candidate should have exactly 1 vote");
    }

    private String encryptWithTestKey(UUID candidateId) {
        try {
            var key = new javax.crypto.spec.SecretKeySpec(new byte[32], "AES");
            byte[] iv = new byte[12];
            new java.security.SecureRandom().nextBytes(iv);
            var cipher = javax.crypto.Cipher.getInstance("AES/GCM/NoPadding");
            cipher.init(javax.crypto.Cipher.ENCRYPT_MODE, key,
                    new javax.crypto.spec.GCMParameterSpec(128, iv));
            byte[] ct = cipher.doFinal(
                    candidateId.toString().getBytes(java.nio.charset.StandardCharsets.UTF_8));
            byte[] combined = new byte[iv.length + ct.length];
            System.arraycopy(iv, 0, combined, 0, iv.length);
            System.arraycopy(ct, 0, combined, iv.length, ct.length);
            return java.util.Base64.getEncoder().encodeToString(combined);
        } catch (Exception e) {
            throw new RuntimeException(e);
        }
    }
}