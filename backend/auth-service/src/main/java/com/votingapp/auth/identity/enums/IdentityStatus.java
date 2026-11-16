package com.votingapp.auth.identity.enums;

public enum IdentityStatus {
    PENDING_EMAIL_VERIFICATION,
    EMAIL_VERIFIED,
    ACTIVE,
    FLAGGED_DUPLICATE,
    REVOKED
}