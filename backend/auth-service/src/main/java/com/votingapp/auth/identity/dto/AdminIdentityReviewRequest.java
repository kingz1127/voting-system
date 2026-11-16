package com.votingapp.auth.identity.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record AdminIdentityReviewRequest(
        @NotNull Action action,
        @Size(max = 500) String note
) {
    public enum Action { FLAG_DUPLICATE, REVOKE, RESTORE }
}
