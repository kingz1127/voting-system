package com.votingapp.election.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record CreatePartyRequest(
        @NotBlank @Size(max = 200) String name,
        @NotBlank @Size(max = 20) String abbreviation,
        @Size(max = 500) String logoRef
) {}