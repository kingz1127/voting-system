package com.votingapp.election.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;

import java.time.Instant;

public record CreateElectionCycleRequest(
        @Min(2000) @Max(2200)
        int year,

        @NotNull
        Instant startDateTime,

        @NotNull
        Instant endDateTime
) {}