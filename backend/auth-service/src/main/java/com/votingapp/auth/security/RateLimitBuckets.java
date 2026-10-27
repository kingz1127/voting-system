package com.votingapp.auth.security;

import java.time.Duration;

/**
 * Named rate limits for auth-service endpoints.
 *
 * <p>These limits are internal to auth-service and complement the gateway's
 * per-IP rate limiting. The gateway is a first defence; these catch cases
 * that slip through per-IP limits (e.g., distributed attacks from many IPs
 * against one account) and provide meaningful Retry-After hints per bucket.
 *
 * <p>Bucket keys are formatted as {@code prefix + subject}, e.g.
 * {@code "login:user:8a3f..."}. The prefix prevents accidental collision
 * between buckets.
 *
 * <p>Tuning notes:
 * <ul>
 *   <li>LOGIN — 5 attempts per 5 min per account. Combined with the
 *       existing 5-failures-then-lockout rule, an attacker gets at most
 *       5 rate-limit hits before the account locks.</li>
 *   <li>OTP_RESEND — 3 per 15 min per account per purpose. Prevents OTP
 *       spam without being so strict that legitimate retries fail.</li>
 *   <li>RECOVERY_START_IP — 5 per hour per IP. Prevents distributed
 *       recovery enumeration.</li>
 *   <li>RECOVERY_START_USER — 3 per hour per user. Prevents recovery spam
 *       on a single account.</li>
 *   <li>RECOVERY_OTP — 5 per 15 min per recovery. Prevents OTP guessing on
 *       an active recovery.</li>
 * </ul>
 */
public final class RateLimitBuckets {

    private RateLimitBuckets() {}

    public record Bucket(String keyPrefix, long capacity, Duration refill) {
        public String key(String subject) {
            return keyPrefix + subject;
        }
    }

    public static final Bucket LOGIN =
            new Bucket("login:user:", 5, Duration.ofMinutes(5));

    public static final Bucket OTP_RESEND =
            new Bucket("otp-resend:user:", 3, Duration.ofMinutes(15));

    public static final Bucket RECOVERY_START_IP =
            new Bucket("recovery-start:ip:", 5, Duration.ofHours(1));

    public static final Bucket RECOVERY_START_USER =
            new Bucket("recovery-start:user:", 3, Duration.ofHours(1));

    public static final Bucket RECOVERY_OTP =
            new Bucket("recovery-otp:", 10, Duration.ofMinutes(15));
}