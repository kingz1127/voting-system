package com.votingapp.notification.service;

public interface SmsProvider {
    void send(String to, String message);

    class SmsDeliveryException extends RuntimeException {
        public SmsDeliveryException(String message, Throwable cause) {
            super(message, cause);
        }
    }
}