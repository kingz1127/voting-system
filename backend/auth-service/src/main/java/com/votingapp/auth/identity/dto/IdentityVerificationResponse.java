package com.votingapp.auth.identity.dto;

import com.votingapp.auth.identity.enums.IdentityVerificationDecision;

public record IdentityVerificationResponse(
        IdentityVerificationDecision decision,
        boolean nameMatch,
        String message
) {}