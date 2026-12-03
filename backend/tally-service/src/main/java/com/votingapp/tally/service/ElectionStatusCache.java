package com.votingapp.tally.service;

import com.votingapp.tally.client.ElectionServiceClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.UUID;

/**
 * Caches the "is this election closed" answer in Redis for a short TTL.
 *
 * The first request for a given election cycle calls election-service and
 * stores the result. Subsequent requests within the TTL read from Redis.
 *
 * If election-service is unavailable, the cache returns false (fail-closed —
 * treat results as not-publicly-visible rather than risk showing them
 * before the election is closed).
 */
@Service
public class ElectionStatusCache {

    private static final Logger log = LoggerFactory.getLogger(ElectionStatusCache.class);
    private static final String KEY_PREFIX = "election:closed:";

    private final ElectionServiceClient client;
    private final StringRedisTemplate redis;
    private final Duration ttl;

    public ElectionStatusCache(ElectionServiceClient client,
                               StringRedisTemplate redis,
                               @Value("${app.election-status-cache.ttl:PT30S}") Duration ttl) {
        this.client = client;
        this.redis = redis;
        this.ttl = ttl;
    }

    public boolean isClosed(UUID electionCycleId) {
        String key = KEY_PREFIX + electionCycleId;
        String cached = redis.opsForValue().get(key);
        if (cached != null) {
            return "1".equals(cached);
        }
        try {
            boolean closed = client.isElectionClosed(electionCycleId);
            redis.opsForValue().set(key, closed ? "1" : "0", ttl);
            return closed;
        } catch (ElectionServiceClient.ElectionServiceUnavailableException e) {
            log.warn("election-service unavailable for status check (cycle {}): {} — " +
                    "treating as NOT closed (fail-closed)", electionCycleId, e.getMessage());
            return false;
        }
    }
}
