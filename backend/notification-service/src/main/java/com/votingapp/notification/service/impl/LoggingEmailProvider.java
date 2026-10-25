package com.votingapp.notification.service.impl;

import com.votingapp.notification.service.EmailProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development-only email provider that logs a redacted summary and does NOT
 * send the email. Never logs the body.
 *
 * <p>Selected when {@code app.email.provider=logging}. Use this in the
 * {@code dev} profile, in unit tests, and any environment where Brevo is
 * not configured.
 */
@Component
@ConditionalOnProperty(name = "app.email.provider", havingValue = "logging")
public class LoggingEmailProvider implements EmailProvider {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailProvider.class);

    @Override
    public void send(String to, String subject, String body) {
        log.info("[EMAIL-LOGGING] to={} subject={} bodyLength={}",
                maskEmail(to), subject, body == null ? 0 : body.length());
    }

    @Override
    public void sendHtml(String to, String subject, String htmlBody, String textBody) {
        log.info("[EMAIL-LOGGING] to={} subject={} htmlLength={} textLength={}",
                maskEmail(to), subject,
                htmlBody == null ? 0 : htmlBody.length(),
                textBody == null ? 0 : textBody.length());
    }

    /**
     * Masks an email address for logging.
     *   "ada@example.com"  -> "a***@example.com"
     *   "a@example.com"    -> "***" (domain not exposed for 1-char locals)
     *   "@example.com"     -> "***" (malformed; do not leak)
     *   null               -> "null"
     */
    private static String maskEmail(String email) {
        if (email == null) return "null";
        int at = email.indexOf('@');
        if (at <= 1) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }
}