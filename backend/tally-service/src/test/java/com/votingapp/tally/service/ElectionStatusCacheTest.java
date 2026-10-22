package com.votingapp.tally.service;

import com.votingapp.tally.client.ElectionServiceClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.data.redis.connection.RedisStandaloneConfiguration;
import org.springframework.data.redis.connection.lettuce.LettuceConnectionFactory;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.testcontainers.containers.GenericContainer;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.utility.DockerImageName;

import java.time.Duration;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@Testcontainers
class ElectionStatusCacheTest {

    @Container
    static final GenericContainer<?> redis =
            new GenericContainer<>(DockerImageName.parse("redis:7.2-alpine"))
                    .withExposedPorts(6379);

    private ElectionServiceClient client;
    private StringRedisTemplate template;
    private ElectionStatusCache cache;

    @BeforeEach
    void setUp() {
        RedisStandaloneConfiguration cfg = new RedisStandaloneConfiguration(
                redis.getHost(), redis.getMappedPort(6379));
        LettuceConnectionFactory cf = new LettuceConnectionFactory(cfg);
        cf.afterPropertiesSet();
        template = new StringRedisTemplate(cf);
        template.afterPropertiesSet();
        template.getConnectionFactory().getConnection().serverCommands().flushAll();

        client = Mockito.mock(ElectionServiceClient.class);
        cache = new ElectionStatusCache(client, template, Duration.ofSeconds(30));
    }

    @Test
    void firstCallFetchesFromService() {
        UUID cycleId = UUID.randomUUID();
        when(client.isElectionClosed(cycleId)).thenReturn(true);

        assertTrue(cache.isClosed(cycleId));
        verify(client, times(1)).isElectionClosed(cycleId);
    }

    @Test
    void subsequentCallUsesCache() {
        UUID cycleId = UUID.randomUUID();
        when(client.isElectionClosed(cycleId)).thenReturn(true);

        cache.isClosed(cycleId);
        cache.isClosed(cycleId);
        cache.isClosed(cycleId);

        verify(client, times(1)).isElectionClosed(cycleId);
    }

    @Test
    void failsClosedWhenServiceUnavailable() {
        UUID cycleId = UUID.randomUUID();
        when(client.isElectionClosed(cycleId))
                .thenThrow(new ElectionServiceClient.ElectionServiceUnavailableException("down", null));

        assertFalse(cache.isClosed(cycleId));
    }
}