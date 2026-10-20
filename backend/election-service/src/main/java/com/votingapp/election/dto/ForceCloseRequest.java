package com.votingapp.election.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ForceCloseRequest(
        @NotBlank @Size(max = 500)
        String reason
) {}