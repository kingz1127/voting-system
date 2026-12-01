package com.votingapp.auth.dto;

import java.time.Instant;

/** stepUpToken goes in the X-Step-Up-Token header of the dangerous request. Valid for a couple of minutes. */
public record StepUpResponse(String stepUpToken, Instant expiresAt) {
}
