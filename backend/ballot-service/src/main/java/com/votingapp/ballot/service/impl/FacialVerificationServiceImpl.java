package com.votingapp.ballot.service.impl;

import com.votingapp.ballot.service.FacialVerificationService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Instant;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * In-memory facial match token service.
 *
 * Tokens are short-lived (default 5 minutes) and single-use. After a voter
 * passes the live facial cross-check (client-side or via an external
 * facial-verification service), a token is issued. The vote-casting flow
 * consumes the token; once consumed it cannot be reused.
 *
 * <p>Security notes:
 * <ul>
 *   <li>Tokens are bound to a specific voterId — a token for voter A cannot
 *       be used by voter B.</li>
 *   <li>Tokens expire after a TTL.</li>
 *   <li>Tokens are single-use — after a successful vote, the token is deleted.</li>
 *   <li>No biometric data is stored here; only an opaque token reference.</li>
 * </ul>
 *
 * <p>Implementation uses a ConcurrentHashMap with lazy expiry cleanup.
 * Tokens older than the TTL are treated as expired on lookup.
 */
@Service
public class FacialVerificationServiceImpl implements FacialVerificationService {

    private static final Logger log = LoggerFactory.getLogger(FacialVerificationServiceImpl.class);

    private static final int DEFAULT_TTL_SECONDS = 300; // 5 minutes

    // token -> voterId (bound to a specific voter)
    private final Map<String, String> tokenToVoter = new ConcurrentHashMap<>();
    // token -> issuedAt (for TTL expiry checks)
    private final Map<String, Instant> tokenIssuedAt = new ConcurrentHashMap<>();

    @Override
    public void verify(String token, UUID voterId) {
        if (token == null || token.isBlank()) {
            throw new IllegalArgumentException("Facial verification token is required. " +
                    "Please complete the live facial cross-check before voting.");
        }

        Instant issuedAt = tokenIssuedAt.get(token);
        if (issuedAt == null || issuedAt.plusSeconds(DEFAULT_TTL_SECONDS).isBefore(Instant.now())) {
            // Expired or never issued — clean up.
            tokenToVoter.remove(token);
            tokenIssuedAt.remove(token);
            throw new IllegalArgumentException("Invalid or expired facial verification token. " +
                    "Please re-do the facial cross-check and try again.");
        }

        String storedVoterId = tokenToVoter.get(token);
        if (storedVoterId == null) {
            throw new IllegalArgumentException("Invalid or expired facial verification token. " +
                    "Please re-do the facial cross-check and try again.");
        }

        if (!storedVoterId.equals(voterId.toString())) {
            throw new IllegalArgumentException("Facial verification token does not belong to this voter.");
        }

        // Single-use: remove the token immediately after validation so it
        // cannot be replayed for another vote.
        tokenToVoter.remove(token);
        tokenIssuedAt.remove(token);
        log.info("Facial token consumed for voter={}", voterId);
    }

    @Override
    public String issue(UUID voterId) {
        String token = java.util.UUID.randomUUID().toString();
        tokenToVoter.put(token, voterId.toString());
        tokenIssuedAt.put(token, Instant.now());
        log.info("Facial token issued for voter={}", voterId);
        return token;
    }
}
