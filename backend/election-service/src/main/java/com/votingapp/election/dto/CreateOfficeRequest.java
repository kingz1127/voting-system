package com.votingapp.election.dto;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.UUID;

public record CreateOfficeRequest(
        @NotNull UUID electionCycleId,
        @NotNull OfficeType type,
        @NotNull JurisdictionLevel jurisdictionLevel,
        @NotBlank @Size(max = 200) String jurisdictionValue
) {}