package com.votingapp.identity.service.exception;

/**
 * Thrown when the OTP for email verification has expired or no OTP
 * exists. Maps to HTTP 400 in GlobalExceptionHandler.
 */
public class OtpExpiredException extends RuntimeException {

    public OtpExpiredException(String message) {
        super(message);
    }
}