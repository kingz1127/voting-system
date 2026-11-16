package com.votingapp.election.candidate.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectCandidateRequest(
        @NotBlank @Size(max = 500)
        String reason
) {}