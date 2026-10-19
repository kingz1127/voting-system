package com.votingapp.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record LoginRequest(
        @NotBlank @Size(max = 320)
        String loginId,

        @NotBlank @Size(max = 200)
        String password,

        @NotBlank @Size(max = 200)
        String deviceId,

        boolean forceLogout
) {}