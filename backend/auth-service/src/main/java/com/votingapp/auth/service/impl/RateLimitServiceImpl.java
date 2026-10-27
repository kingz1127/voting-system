package com.votingapp.auth.service.impl;

import com.votingapp.auth.service.RateLimitService;
import io.github.bucket4j.Bandwidth;
import io.github.bucket4j.Bucket;
import io.github.bucket4j.Refill;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

@Service
public class RateLimitServiceImpl implements RateLimitService {

    private static final Logger log = LoggerFactory.getLogger(RateLimitServiceImpl.class);

    /**
     * Buckets per key. Never evicted — but the number of keys is bounded by
     * the number of distinct subjects seen during the process lifetime. For
     * a voting backend with, say, 10k simultaneous voters, this is 10k small
     * objects, which is fine. If that becomes a problem, we add a periodic
     * eviction sweep.
     */
    private final Map<String, Bucket> buckets = new ConcurrentHashMap<>();

    @Override
    public boolean tryAcquire(String bucketKey, long capacity, Duration refill) {
        if (bucketKey == null || bucketKey.isBlank()) {
            throw new IllegalArgumentException("bucketKey is required");
        }
        if (capacity <= 0) {
            throw new IllegalArgumentException("capacity must be positive");
        }
        if (refill.isNegative() || refill.isZero()) {
            throw new IllegalArgumentException("refill must be positive");
        }
        Bucket bucket = buckets.computeIfAbsent(bucketKey, k -> makeBucket(capacity, refill));
        boolean allowed = bucket.tryConsume(1);
        if (!allowed) {
            log.debug("Rate limit hit: bucketKey={}", bucketKey);
        }
        return allowed;
    }

    @Override
    public void tryAcquireOrThrow(String bucketKey, long capacity, Duration refill) {
        if (!tryAcquire(bucketKey, capacity, refill)) {
            throw new RateLimitExceededException(refill);
        }
    }

    private static Bucket makeBucket(long capacity, Duration refill) {
        Bandwidth limit = Bandwidth.builder()
                .capacity(capacity)
                .refillGreedy(capacity, refill)
                .build();
        return Bucket.builder()
                .addLimit(limit)
                .build();
    }

    /**
     * Clears all rate-limit buckets. Test-only utility. Do not call from
     * production code — it defeats the purpose of rate limiting.
     *
     * <p>Integration tests run sequentially in the same JVM. Without this,
     * the rate-limit buckets accumulate across test methods and cause
     * spurious 429s / 404s on flows that should succeed.
     */
    public void clearAllBuckets() {
        buckets.clear();
    }
}