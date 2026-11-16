package com.votingapp.election.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateCandidateRequest(
        @NotBlank @Size(max = 200)
        String name,

        @NotNull
        UUID partyId,

        @NotNull
        UUID officeId,

        @NotNull
        UUID electionCycleId,

        @NotBlank @Size(max = 200)
        String jurisdictionValue,

        @Size(max = 500)
        String photoRef,

        String manifesto
) {}