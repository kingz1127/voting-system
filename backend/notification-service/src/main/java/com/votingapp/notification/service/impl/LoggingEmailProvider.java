package com.votingapp.notification.service.impl;

import com.votingapp.notification.service.EmailProvider;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

/**
 * Development-only email provider that logs the send attempt but does NOT
 * transmit the email and does NOT log the body.
 *
 * This is the only EmailProvider implementation in Batch 8.2. A real SMTP
 * provider (via spring-boot-starter-mail) is a future addition: create an
 * `SmtpEmailProvider` bean and select it via `app.email.provider=smtp`.
 *
 * The logging provider deliberately logs only the subject line and the
 * recipient — never the body. OTPs and reset links must not appear in logs.
 */
@Component
@ConditionalOnProperty(name = "app.email.provider", havingValue = "logging", matchIfMissing = true)
public class LoggingEmailProvider implements EmailProvider {

    private static final Logger log = LoggerFactory.getLogger(LoggingEmailProvider.class);

    @Override
    public void send(String to, String subject, String body) {
        // Log only recipient and subject. Never log `body`.
        log.info("[EMAIL-LOGGING] to={} subject={} bodyLength={}",
                maskEmail(to), subject, body == null ? 0 : body.length());
    }

    private static String maskEmail(String email) {
        if (email == null) return "null";
        int at = email.indexOf('@');
        if (at <= 1) return "***" + email.substring(Math.max(at, 0));
        return email.charAt(0) + "***" + email.substring(at);
    }
}