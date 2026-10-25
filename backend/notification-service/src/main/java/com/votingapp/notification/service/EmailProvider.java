package com.votingapp.notification.service;

/**
 * Sends an email. Implementations must not persist or log the body content.
 *
 * <p>Implementations throw {@link EmailDeliveryException} on failure. The
 * exception's {@code failureCategory} tells the dispatcher whether the
 * failure is transient (retry) or permanent (give up).
 */
public interface EmailProvider {

    /**
     * Send a text-only email (or HTML if body looks like HTML).
     * Retained for backward compatibility with existing test code.
     */
    void send(String to, String subject, String body);

    /**
     * Send an email with both HTML and plaintext parts. If textBody is null,
     * behaves like send().
     */
    default void sendHtml(String to, String subject, String htmlBody, String textBody) {
        // Default implementation falls back to the text-only path. Real
        // implementations override this to send multipart.
        send(to, subject, htmlBody);
    }

    enum FailureCategory {
        TRANSIENT,
        PERMANENT
    }

    class EmailDeliveryException extends RuntimeException {
        private final FailureCategory failureCategory;

        public EmailDeliveryException(String message, Throwable cause) {
            this(message, cause, FailureCategory.TRANSIENT);
        }

        public EmailDeliveryException(String message, Throwable cause, FailureCategory category) {
            super(message, cause);
            this.failureCategory = category;
        }

        public FailureCategory getFailureCategory() {
            return failureCategory;
        }
    }
}