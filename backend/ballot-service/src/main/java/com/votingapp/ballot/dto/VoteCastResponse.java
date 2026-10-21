package com.votingapp.ballot.dto;

import java.time.Instant;
import java.util.UUID;

/**
 * Response for POST /votes.
 *
 * `ballotToken` is the voter's receipt. It is an opaque UUID that is NOT
 * linked to their identity in the database. The voter can keep it as
 * proof-of-voting but it cannot be used to retrieve which candidate they
 * voted for.
 */
public record VoteCastResponse(
        UUID ballotToken,
        Instant castAt,
        String message
) {}