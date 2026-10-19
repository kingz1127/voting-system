package com.votingapp.auth.service;

import java.time.Duration;

/**
 * Token-bucket rate limiting, in-memory per instance.
 *
 * Bucket4j's in-memory implementation is correct for a single-instance
 * deployment. When auth-service scales horizontally (Batch 9/10), swap to
 * Bucket4j-Redis (or another distributed mechanism). The public API of this
 * interface does not change when that happens.
 *
 * Callers should use "named" buckets to keep unrelated limits separate.
 * Convention: "<flow>:<dimension>:<value>", e.g. "login:ip:1.2.3.4".
 */
public interface RateLimitService {

    /**
     * Try to consume a token from the bucket with the given key.
     *
     * @param bucketKey  unique key identifying this rate-limit subject
     * @param capacity   max tokens in the bucket
     * @param refill     how long it takes to refill the bucket to capacity
     * @return true if a token was consumed; false if the bucket is empty
     */
    boolean tryAcquire(String bucketKey, long capacity, Duration refill);

    /**
     * Like tryAcquire, but throws if the bucket is empty. The exception
     * carries a retry-after hint that the controller can translate to an
     * HTTP Retry-After header.
     */
    void tryAcquireOrThrow(String bucketKey, long capacity, Duration refill);

    class RateLimitExceededException extends RuntimeException {
        private final Duration retryAfter;
        public RateLimitExceededException(Duration retryAfter) {
            super("Rate limit exceeded");
            this.retryAfter = retryAfter;
        }
        public Duration getRetryAfter() { return retryAfter; }
    }
}