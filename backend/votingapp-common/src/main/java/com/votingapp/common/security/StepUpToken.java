package com.votingapp.common.security;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Proof that a user JUST re-entered their password for ONE specific action on ONE specific resource.
 *
 * auth-service verifies the password and issues the token; the service that performs the dangerous action
 * (e.g. election-service for a force-close) verifies it. The password itself never reaches the second service.
 * Both share one secret (STEPUP_SECRET). The token is short-lived and bound to
 * (user, action, resource), so it cannot be reused for another election or by another account.
 *
 * Format: su1.&lt;base64url payload&gt;.&lt;base64url mac&gt;, payload = user|action|resource|iat|exp.
 */
public final class StepUpToken {

    public static final String ACTION_ELECTION_FORCE_CLOSE = "ELECTION_FORCE_CLOSE";

    public record Claims(UUID userId, String action, UUID resourceId, Instant issuedAt, Instant expiresAt) {
    }

    public enum Reason { MALFORMED, BAD_SIGNATURE, EXPIRED }

    public static final class InvalidTokenException extends Exception {
        private static final long serialVersionUID = 1L;
        private final Reason reason;

        public InvalidTokenException(Reason reason) {
            super(reason.name());
            this.reason = reason;
        }

        public Reason reason() {
            return reason;
        }
    }

    public static final int MIN_SECRET_LENGTH = 32;
    private static final String VERSION = "su1";
    private static final Pattern ACTION = Pattern.compile("^[A-Z][A-Z0-9_]{1,63}$");
    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();

    private final byte[] secret;

    public StepUpToken(String secret) {
        if (secret == null || secret.length() < MIN_SECRET_LENGTH) {
            throw new IllegalArgumentException("step-up secret must be at least " + MIN_SECRET_LENGTH + " characters");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issue(UUID userId, String action, UUID resourceId, Instant now, Duration ttl) {
        if (action == null || !ACTION.matcher(action).matches()) {
            throw new IllegalArgumentException("invalid action");
        }
        if (ttl == null || ttl.isZero() || ttl.isNegative()) {
            throw new IllegalArgumentException("ttl must be positive");
        }
        String payload = userId + "|" + action + "|" + resourceId + "|"
                + now.getEpochSecond() + "|" + now.plus(ttl).getEpochSecond();
        String body = B64.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return VERSION + "." + body + "." + B64.encodeToString(mac(VERSION + "." + body));
    }

    public Claims verify(String token, Instant now) throws InvalidTokenException {
        if (token == null) {
            throw new InvalidTokenException(Reason.MALFORMED);
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3 || !VERSION.equals(parts[0])) {
            throw new InvalidTokenException(Reason.MALFORMED);
        }
        byte[] given;
        try {
            given = B64D.decode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new InvalidTokenException(Reason.MALFORMED);
        }
        if (!MessageDigest.isEqual(given, mac(VERSION + "." + parts[1]))) {
            throw new InvalidTokenException(Reason.BAD_SIGNATURE);
        }
        Claims c;
        try {
            String[] f = new String(B64D.decode(parts[1]), StandardCharsets.UTF_8).split("\\|", -1);
            if (f.length != 5) {
                throw new InvalidTokenException(Reason.MALFORMED);
            }
            c = new Claims(UUID.fromString(f[0]), f[1], UUID.fromString(f[2]),
                    Instant.ofEpochSecond(Long.parseLong(f[3])), Instant.ofEpochSecond(Long.parseLong(f[4])));
        } catch (IllegalArgumentException e) {
            throw new InvalidTokenException(Reason.MALFORMED);
        }
        if (!now.isBefore(c.expiresAt())) {
            throw new InvalidTokenException(Reason.EXPIRED);
        }
        return c;
    }

    /** True only when the token was issued to this user, for this action, on this resource. */
    public static boolean matches(Claims c, UUID userId, String action, UUID resourceId) {
        return c.userId().equals(userId) && c.action().equals(action) && c.resourceId().equals(resourceId);
    }

    private byte[] mac(String data) {
        try {
            Mac m = Mac.getInstance("HmacSHA256");
            m.init(new SecretKeySpec(secret, "HmacSHA256"));
            return m.doFinal(data.getBytes(StandardCharsets.UTF_8));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("HmacSHA256 unavailable", e);
        }
    }
}
