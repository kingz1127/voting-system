package com.votingapp.identity.service.exception;

/**
 * Thrown when an App Identity Number does not correspond to any identity
 * registration. Maps to HTTP 404 in GlobalExceptionHandler.
 */
public class IdentityNotFoundException extends RuntimeException {

    public IdentityNotFoundException(String message) {
        super(message);
    }
}