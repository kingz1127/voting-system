package com.votingapp.auth.security;

/**
 * Signals that a JWT failed validation. The message is coarse and safe to
 * map to a 401 at the API boundary. Never include the raw token, raw
 * signature, or internal claim values in this message.
 */
public class JwtValidationException extends RuntimeException {

    public JwtValidationException(String message) {
        super(message);
    }
}