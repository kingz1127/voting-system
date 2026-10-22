package com.votingapp.notification.service;

public interface EmailProvider {
    /**
     * Send an email. Returns true on success, throws on failure.
     *
     * Implementations must not persist or log the body content.
     */
    void send(String to, String subject, String body);

    class EmailDeliveryException extends RuntimeException {
        public EmailDeliveryException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}