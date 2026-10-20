package com.votingapp.election.dto;

import java.time.Instant;
import java.util.UUID;

public record PartyResponse(
        UUID id,
        String name,
        String abbreviation,
        String logoRef,
        Instant createdAt
) {}