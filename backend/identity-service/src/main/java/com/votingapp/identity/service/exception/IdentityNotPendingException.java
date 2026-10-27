package com.votingapp.identity.service.exception;

/**
 * Thrown when an operation requires the identity to be in
 * PENDING_EMAIL_VERIFICATION state, but it is in some other state
 * (already verified, revoked, flagged, etc.). Maps to HTTP 409 in
 * GlobalExceptionHandler.
 */
public class IdentityNotPendingException extends RuntimeException {

    public IdentityNotPendingException(String message) {
        super(message);
    }
}