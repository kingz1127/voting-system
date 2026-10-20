package com.votingapp.voter.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record VerificationDecisionRequest(
        @NotNull
        Decision decision,

        @Size(max = 500)
        String reason
) {
    public enum Decision {
        APPROVE,
        REJECT
    }
}