package com.votingapp.identity.service.exception;

/**
 * Thrown when the maximum number of wrong OTP attempts has been reached
 * for a given token. The token is consumed; the user must request a new
 * OTP. Maps to HTTP 429 in GlobalExceptionHandler.
 */
public class OtpAttemptsExceededException extends RuntimeException {

    public OtpAttemptsExceededException(String message) {
        super(message);
    }
}