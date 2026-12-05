package com.votingapp.ballot.dto;

import jakarta.validation.constraints.NotNull;

import java.util.UUID;

/**
 * Request body for POST /votes.
 *
 * The voter identity is NOT in this request — it comes from X-User-Id set
 * by the gateway. A VOTER cannot vote on behalf of another voter.
 *
 * `clientIdempotencyKey` is optional. When provided, the server uses it
 * to detect duplicate submissions from the same client (e.g., network
 * retries). If two requests carry the same key, the second is rejected
 * with the same error as if it were the first — either "already voted"
 * or the same successful response. This is a hardening measure; the
 * database unique constraint provides the actual one-vote guarantee.
 *
 * `facialMatchToken` is REQUIRED when facial verification is enabled. It
 * is a short-lived, single-use token issued by the facial verification
 * service after the voter's live face has been cross-checked against the
 * selfie on file. Without a valid token, the vote is rejected.
 */
public record VoteCastRequest(
        @NotNull UUID electionCycleId,
        @NotNull UUID officeId,
        @NotNull UUID candidateId,
        UUID clientIdempotencyKey,
        String facialMatchToken
) {}