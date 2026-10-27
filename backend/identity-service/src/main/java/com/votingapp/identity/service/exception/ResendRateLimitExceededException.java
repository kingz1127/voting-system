package com.votingapp.identity.service.exception;

/**
 * Thrown when a user has requested more email verification OTPs than the
 * rate limit allows in the current window. Maps to HTTP 429 in
 * GlobalExceptionHandler.
 */
public class ResendRateLimitExceededException extends RuntimeException {

    public ResendRateLimitExceededException(String message) {
        super(message);
    }
}