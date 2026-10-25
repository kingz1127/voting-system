package com.votingapp.identity.exception;

public class ResendRateLimitExceededException extends RuntimeException {
    public ResendRateLimitExceededException(String message) { super(message); }
}
