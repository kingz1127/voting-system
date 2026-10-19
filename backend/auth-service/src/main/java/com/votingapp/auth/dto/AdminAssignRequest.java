package com.votingapp.auth.dto;

import com.votingapp.auth.enums.AdminScopeType;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminAssignRequest(
        @NotBlank @Size(max = 320) String adminLoginId,
        @NotNull AdminScopeType scopeType,
        @NotBlank @Size(max = 200) String scopeValue,
        @Size(max = 500) String notes
) {}