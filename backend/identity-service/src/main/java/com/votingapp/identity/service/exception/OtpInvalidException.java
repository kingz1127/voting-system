package com.votingapp.identity.service.exception;

/**
 * Thrown when the submitted OTP does not match the stored hash for this
 * identity, and the attempt count is still below the per-token maximum.
 * Maps to HTTP 400 in GlobalExceptionHandler.
 */
public class OtpInvalidException extends RuntimeException {

    public OtpInvalidException(String message) {
        super(message);
    }
}