package com.votingapp.ballot.geo.core;

import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.Base64;
import java.util.UUID;

/**
 * Short-lived proof that a voter passed the location check, signed with
 * HMAC-SHA256. Issued and verified by the same service, so the secret never
 * leaves ballot-service. Bound to the voter and the election; it deliberately
 * carries NO coordinates, only the verification level.
 *
 * Format: v1.&lt;base64url payload&gt;.&lt;base64url mac&gt;, payload = user|cycle|level|iat|exp.
 */
public final class GeoPass {

    public record Claims(UUID userId, UUID cycleId, String level, Instant issuedAt, Instant expiresAt) {
    }

    public enum Reason { MALFORMED, BAD_SIGNATURE, EXPIRED }

    public static final class InvalidPassException extends Exception {
        private static final long serialVersionUID = 1L;
        private final Reason reason;

        public InvalidPassException(Reason reason) {
            super(reason.name());
            this.reason = reason;
        }

        public Reason reason() {
            return reason;
        }
    }

    private static final Base64.Encoder B64 = Base64.getUrlEncoder().withoutPadding();
    private static final Base64.Decoder B64D = Base64.getUrlDecoder();
    private static final String VERSION = "v1";

    private final byte[] secret;

    public GeoPass(String secret) {
        if (secret == null || secret.length() < 32) {
            throw new IllegalArgumentException("app.geo.pass-secret must be at least 32 characters");
        }
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
    }

    public String issue(Claims c) {
        String payload = c.userId() + "|" + c.cycleId() + "|" + c.level() + "|"
                + c.issuedAt().getEpochSecond() + "|" + c.expiresAt().getEpochSecond();
        String body = B64.encodeToString(payload.getBytes(StandardCharsets.UTF_8));
        return VERSION + "." + body + "." + B64.encodeToString(mac(VERSION + "." + body));
    }

    public Claims verify(String token, Instant now) throws InvalidPassException {
        if (token == null) {
            throw new InvalidPassException(Reason.MALFORMED);
        }
        String[] parts = token.split("\\.");
        if (parts.length != 3 || !VERSION.equals(parts[0])) {
            throw new InvalidPassException(Reason.MALFORMED);
        }
        byte[] given;
        try {
            given = B64D.decode(parts[2]);
        } catch (IllegalArgumentException e) {
            throw new InvalidPassException(Reason.MALFORMED);
        }
        if (!MessageDigest.isEqual(given, mac(VERSION + "." + parts[1]))) {
            throw new InvalidPassException(Reason.BAD_SIGNATURE);
        }
        Claims claims;
        try {
            String[] f = new String(B64D.decode(parts[1]), StandardCharsets.UTF_8).split("\\|", -1);
            if (f.length != 5) {
                throw new InvalidPassException(Reason.MALFORMED);
            }
            claims = new Claims(UUID.fromString(f[0]), UUID.fromString(f[1]), f[2],
                    Instant.ofEpochSecond(Long.parseLong(f[3])), Instant.ofEpochSecond(Long.parseLong(f[4])));
        } catch (IllegalArgumentException e) {
            throw new InvalidPassException(Reason.MALFORMED);
        }
        if (!now.isBefore(claims.expiresAt())) {
            throw new InvalidPassException(Reason.EXPIRED);
        }
        return claims;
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
