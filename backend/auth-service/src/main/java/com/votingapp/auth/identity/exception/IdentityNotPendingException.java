package com.votingapp.auth.identity.exception;

public class IdentityNotPendingException extends RuntimeException {
    public IdentityNotPendingException(String message) {
        super(message);
    }
}
