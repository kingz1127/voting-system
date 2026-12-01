package com.votingapp.tally.service;

import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Component;

import java.time.Duration;
import java.util.UUID;

/**
 * Remembers which election cycles were force-closed and wiped, so a vote.cast
 * event that is still in flight (already in Kafka when the wipe ran) cannot
 * re-create counts for that cycle. The marker has no expiry on purpose.
 */
@Component
public class ElectionWipeGuard {

    private static final String WIPED_PREFIX = "tally:wiped:";
    /** Same key ElectionStatusCache reads. */
    private static final String CLOSED_CACHE_PREFIX = "election:closed:";

    private final StringRedisTemplate redis;

    public ElectionWipeGuard(StringRedisTemplate redis) {
        this.redis = redis;
    }

    public void markWiped(UUID electionCycleId) {
        redis.opsForValue().set(WIPED_PREFIX + electionCycleId, "1");
    }

    public boolean isWiped(UUID electionCycleId) {
        return Boolean.TRUE.equals(redis.hasKey(WIPED_PREFIX + electionCycleId));
    }

    /** Make ElectionStatusCache report "closed" immediately instead of after its TTL. */
    public void markClosedInCache(UUID electionCycleId) {
        redis.opsForValue().set(CLOSED_CACHE_PREFIX + electionCycleId, "1", Duration.ofMinutes(10));
    }
}
