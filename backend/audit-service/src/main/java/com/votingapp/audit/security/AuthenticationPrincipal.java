package com.votingapp.audit.security;

import com.votingapp.common.enums.UserRole;

import java.util.UUID;

public record AuthenticationPrincipal(
        UUID userId,
        UserRole role
) {
}