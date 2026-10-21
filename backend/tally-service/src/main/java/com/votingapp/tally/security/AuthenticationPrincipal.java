package com.votingapp.tally.security;

import com.votingapp.common.enums.UserRole;

import java.util.UUID;

public record AuthenticationPrincipal(
        UUID userId,
        UserRole role
) {
}