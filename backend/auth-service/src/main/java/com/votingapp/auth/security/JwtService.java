package com.votingapp.auth.security;

import com.votingapp.auth.config.JwtProperties;
import com.votingapp.common.enums.UserRole;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.ExpiredJwtException;
import io.jsonwebtoken.Jws;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.MalformedJwtException;
import io.jsonwebtoken.UnsupportedJwtException;
import io.jsonwebtoken.security.Keys;
import io.jsonwebtoken.security.SignatureException;
import org.springframework.core.env.Environment;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import javax.crypto.SecretKey;
import java.nio.charset.StandardCharsets;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;
import java.util.Date;
import java.util.Map;
import java.util.UUID;

/**
 * Issues and validates JWTs (HS256).
 *
 * HS256 (symmetric) was chosen because only auth-service issues tokens and
 * there are no independent verifiers yet. When the API Gateway is added in
 * Batch 9, we will migrate to RS256 and rotate keys; that migration also
 * invalidates all outstanding tokens (users log in again).
 *
 * Token structure:
 *   iss  — app.jwt.issuer (default: votingapp-auth)
 *   sub  — user account UUID
 *   jti  — random token UUID (used for revocation if needed)
 *   iat  — issuance time (as epoch seconds)
 *   exp  — expiry (as epoch seconds)
 *   role — UserRole name
 *   sid  — session UUID (the DeviceSession ID)
 *
 * The token does not carry personal data beyond identifiers. It carries no
 * email, no name, no selfie reference, no scope value.
 *
 * Validation:
 *   - Signature must verify.
 *   - Expiry must be in the future.
 *   - Issuer must match.
 *   - Claims must be present with expected types.
 *
 * Any failure is turned into a JwtValidationException — callers never see
 * JJWT-specific exceptions, which keeps the security surface narrow.
 */
@Service
public class JwtService {

    private static final Logger log = LoggerFactory.getLogger(JwtService.class);

    private static final String CLAIM_ROLE = "role";
    private static final String CLAIM_SESSION_ID = "sid";

    private final JwtProperties properties;
    private final SecretKey signingKey;
    private final Clock clock;

    public JwtService(JwtProperties properties, Clock clock, Environment environment) {
        this.properties = properties;
        this.clock = clock;
        boolean devProfile = java.util.Arrays.asList(environment.getActiveProfiles()).contains("dev");
        this.signingKey = resolveSigningKey(properties.secret(), devProfile);
    }

    public String issueAccessToken(UUID userId, UserRole role, UUID sessionId) {
        Instant now = Instant.now(clock);
        Instant expiry = now.plus(properties.accessTokenTtl());
        return Jwts.builder()
                .issuer(properties.issuer())
                .subject(userId.toString())
                .id(UUID.randomUUID().toString())
                .issuedAt(Date.from(now))
                .expiration(Date.from(expiry))
                .claims(Map.of(
                        CLAIM_ROLE, role.name(),
                        CLAIM_SESSION_ID, sessionId.toString()
                ))
                .signWith(signingKey)
                .compact();
    }

    /**
     * Parse and validate a token. Returns the claims if valid; throws
     * JwtValidationException with a specific reason otherwise.
     *
     * The thrown exception messages are deliberately coarse. Do not expose
     * "expired" vs "signature invalid" to clients — both are "401 Unauthorized"
     * at the API boundary, and telling attackers which is which is a small
     * but real information leak.
     */
    public ValidatedToken validate(String token) {
        if (token == null || token.isBlank()) {
            throw new JwtValidationException("Token is missing");
        }
        try {
            Jws<Claims> parsed = Jwts.parser()
                    .verifyWith(signingKey)
                    .requireIssuer(properties.issuer())
                    .clock(() -> Date.from(Instant.now(clock)))
                    .build()
                    .parseSignedClaims(token);
            Claims claims = parsed.getPayload();

            UUID userId = parseUuid(claims.getSubject());
            UUID sessionId = parseUuid(claims.get(CLAIM_SESSION_ID, String.class));
            UserRole role = parseRole(claims.get(CLAIM_ROLE, String.class));
            Instant expiry = claims.getExpiration().toInstant();

            return new ValidatedToken(userId, role, sessionId, expiry);

        } catch (ExpiredJwtException e) {
            throw new JwtValidationException("Token expired");
        } catch (SignatureException | MalformedJwtException | UnsupportedJwtException e) {
            throw new JwtValidationException("Invalid token");
        } catch (JwtException e) {
            throw new JwtValidationException("Invalid token");
        }
    }

    private static UUID parseUuid(String value) {
        if (value == null || value.isBlank()) {
            throw new JwtValidationException("Missing claim");
        }
        try {
            return UUID.fromString(value);
        } catch (IllegalArgumentException e) {
            throw new JwtValidationException("Malformed claim");
        }
    }

    private static UserRole parseRole(String value) {
        if (value == null || value.isBlank()) {
            throw new JwtValidationException("Missing role claim");
        }
        try {
            return UserRole.valueOf(value);
        } catch (IllegalArgumentException e) {
            throw new JwtValidationException("Unknown role claim");
        }
    }

    private static SecretKey resolveSigningKey(String configuredSecret, boolean devProfile) {
        if (configuredSecret != null && !configuredSecret.isBlank()) {
            byte[] bytes = configuredSecret.getBytes(StandardCharsets.UTF_8);
            if (bytes.length < 32) {
                throw new IllegalStateException(
                        "app.jwt.secret must be at least 32 bytes (got " + bytes.length + ")");
            }
            return Keys.hmacShaKeyFor(bytes);
        }
        if (!devProfile) {
            throw new IllegalStateException(
                    "JWT_SIGNING_KEY (or app.jwt.secret) must be configured outside the 'dev' profile. "
                            + "Generate one with `openssl rand -base64 32` and set it in the environment.");
        }
        byte[] random = new byte[32];
        new SecureRandom().nextBytes(random);
        log.warn("");
        log.warn("*** JWT SECRET NOT CONFIGURED — USING EPHEMERAL RANDOM KEY (dev profile only) ***");
        log.warn("    All issued tokens become invalid on restart.");
        log.warn("    Set JWT_SIGNING_KEY env var or app.jwt.secret property");
        log.warn("    for anything other than local development.");
        log.warn("");
        return Keys.hmacShaKeyFor(random);
    }

    /** Immutable, validated token claims. Never expose raw JJWT objects. */
    public record ValidatedToken(
            UUID userId,
            UserRole role,
            UUID sessionId,
            Instant expiresAt
    ) {}
}