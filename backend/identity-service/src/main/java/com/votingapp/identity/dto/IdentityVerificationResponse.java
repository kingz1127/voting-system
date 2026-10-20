package com.votingapp.identity.dto;

import com.votingapp.identity.enums.IdentityVerificationDecision;

public record IdentityVerificationResponse(
        IdentityVerificationDecision decision,
        boolean nameMatch,
        String message
) {}