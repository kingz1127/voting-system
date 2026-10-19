package com.votingapp.auth.service;

import com.votingapp.auth.service.impl.RateLimitServiceImpl;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RateLimitServiceImplTest {

    private RateLimitServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new RateLimitServiceImpl();
    }

    @Test
    void allowsUpToCapacity() {
        String key = "test:1";
        long capacity = 3;
        Duration refill = Duration.ofMinutes(1);

        assertTrue(service.tryAcquire(key, capacity, refill));
        assertTrue(service.tryAcquire(key, capacity, refill));
        assertTrue(service.tryAcquire(key, capacity, refill));
    }

    @Test
    void rejectsAfterCapacityExhausted() {
        String key = "test:2";
        long capacity = 2;
        Duration refill = Duration.ofMinutes(1);

        assertTrue(service.tryAcquire(key, capacity, refill));
        assertTrue(service.tryAcquire(key, capacity, refill));
        assertFalse(service.tryAcquire(key, capacity, refill));
    }

    @Test
    void separateKeysHaveIndependentBuckets() {
        long capacity = 1;
        Duration refill = Duration.ofMinutes(1);

        assertTrue(service.tryAcquire("login:ip:1.2.3.4", capacity, refill));
        assertTrue(service.tryAcquire("login:ip:5.6.7.8", capacity, refill));
        assertFalse(service.tryAcquire("login:ip:1.2.3.4", capacity, refill));
        assertFalse(service.tryAcquire("login:ip:5.6.7.8", capacity, refill));
    }

    @Test
    void tryAcquireOrThrowThrowsWhenExhausted() {
        String key = "test:3";
        long capacity = 1;
        Duration refill = Duration.ofMinutes(1);

        assertDoesNotThrow(() -> service.tryAcquireOrThrow(key, capacity, refill));
        assertThrows(RateLimitService.RateLimitExceededException.class,
                () -> service.tryAcquireOrThrow(key, capacity, refill));
    }

    @Test
    void rejectsBlankKey() {
        assertThrows(IllegalArgumentException.class,
                () -> service.tryAcquire("", 5, Duration.ofMinutes(1)));
    }

    @Test
    void rejectsZeroCapacity() {
        assertThrows(IllegalArgumentException.class,
                () -> service.tryAcquire("x", 0, Duration.ofMinutes(1)));
    }

    @Test
    void rejectsZeroOrNegativeRefill() {
        assertThrows(IllegalArgumentException.class,
                () -> service.tryAcquire("x", 5, Duration.ZERO));
        assertThrows(IllegalArgumentException.class,
                () -> service.tryAcquire("x", 5, Duration.ofSeconds(-1)));
    }

    @Test
    void rateLimitExceptionCarriesRetryAfter() {
        String key = "test:4";
        service.tryAcquireOrThrow(key, 1, Duration.ofSeconds(30));
        try {
            service.tryAcquireOrThrow(key, 1, Duration.ofSeconds(30));
            throw new AssertionError("expected RateLimitExceededException");
        } catch (RateLimitService.RateLimitExceededException e) {
            // Just verifying the class and accessor exist and do not throw.
            assertTrue(e.getRetryAfter().toSeconds() >= 0);
        }
    }
}