package com.votingapp.notification.service.impl;

import com.votingapp.notification.config.EmailProperties;
import com.votingapp.notification.service.EmailProvider;
import jakarta.mail.MessagingException;
import jakarta.mail.internet.MimeMessage;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.mail.MailException;
import org.springframework.mail.javamail.JavaMailSender;
import org.springframework.mail.javamail.MimeMessageHelper;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;

/**
 * Real SMTP delivery via Brevo (or any STARTTLS SMTP relay).
 *
 * <p>Failure classification:
 * <ul>
 *   <li>{@code TRANSIENT} — network errors, SMTP 4xx, connection reset.
 *       The retry scheduler will re-attempt with exponential backoff.</li>
 *   <li>{@code PERMANENT} — SMTP 5xx (bad sender, invalid recipient,
 *       authentication failure). No retry; the caller must fix the config
 *       or the recipient address.</li>
 * </ul>
 *
 * <p>This provider does not know about Message-ID retrieval from the SMTP
 * response. JavaMailSender does not expose it in a portable way. The
 * {@code providerMessageId} on NotificationLog is left null in Scope B.
 * A future HTTP-API integration (Brevo's REST endpoint) would populate it.
 *
 * <p>This provider is only instantiated when {@code app.email.provider=smtp}.
 */
@Component
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp", matchIfMissing = true)
public class SmtpEmailProvider implements EmailProvider {

    private static final Logger log = LoggerFactory.getLogger(SmtpEmailProvider.class);

    private final JavaMailSender mailSender;
    private final EmailProperties properties;

    public SmtpEmailProvider(JavaMailSender mailSender, EmailProperties properties) {
        this.mailSender = mailSender;
        this.properties = properties;
    }

    @Override
    public void send(String to, String subject, String body) {
        // The EmailProvider interface is retained for backward compatibility
        // with the current dispatcher and tests. In practice, the new
        // dispatcher calls sendHtml(...) so it can send both HTML and text.
        sendHtml(to, subject, body, null);
    }

    /**
     * Send an email with an optional plain-text alternative. If textBody is
     * null, the message is sent as text-only (or HTML-only if body looks
     * like HTML — see MimeMessageHelper behaviour).
     */
    public void sendHtml(String to, String subject, String htmlBody, String textBody) {
        try {
            MimeMessage message = mailSender.createMimeMessage();
            MimeMessageHelper helper = new MimeMessageHelper(message, true, String.valueOf(StandardCharsets.UTF_8));

            helper.setFrom(properties.fromAddress(), properties.fromName());
            helper.setTo(to);
            helper.setSubject(subject);
            helper.setReplyTo(properties.replyTo());

            if (textBody != null && htmlBody != null) {
                helper.setText(textBody, htmlBody);
            } else if (htmlBody != null) {
                helper.setText(htmlBody, looksLikeHtml(htmlBody));
            } else {
                helper.setText("", false);
            }

            mailSender.send(message);

            // Mask the recipient before logging. The prompt §6 forbids
            // logging PII. The subject is logged because it is derived from
            // NotificationType, not from user input, and contains no PII.
            log.info("SMTP send accepted: to={} subject={}",
                    maskEmail(to), subject);

        } catch (MailException e) {
            throw classifyAndWrap(to, e);
        } catch (MessagingException | java.io.UnsupportedEncodingException e) {
            throw classifyAndWrap(to, e);
        }
    }

    /**
     * Classify an SMTP failure as TRANSIENT or PERMANENT based on the SMTP
     * reply code if available, or the exception class otherwise.
     *
     * SMTP reply codes:
     *   4xx — transient (try again later)
     *   5xx — permanent (do not retry)
     *
     * JavaMail wraps SMTP errors in MessagingException whose message begins
     * with the code and is followed by the SMTP server's reply text. We
     * parse that to classify.
     */
    private EmailDeliveryException classifyAndWrap(String to, Exception e) {
        String message = e.getMessage() == null ? "" : e.getMessage();
        FailureCategory category = classify(message);
        log.warn("SMTP send failed: to={} category={} message={}",
                maskEmail(to), category, sanitize(message));
        return new EmailDeliveryException(
                category == FailureCategory.PERMANENT ? "Permanent SMTP failure" : "Transient SMTP failure",
                e,
                category
        );
    }

    private static FailureCategory classify(String message) {
        // Match "5xx" at start of message (5xx = permanent).
        if (message.matches("(?s)^5\\d\\d\\s.*")) {
            return FailureCategory.PERMANENT;
        }
        // 4xx and everything else = transient (retry with backoff).
        if (message.matches("(?s)^4\\d\\d\\s.*")) {
            return FailureCategory.TRANSIENT;
        }
        // No code: default to transient so we don't discard mail on
        // unexpected errors. The retry budget bounds the damage.
        return FailureCategory.TRANSIENT;
    }

    /**
     * Strips the SMTP reply (which may contain the sender address, server
     * hostname, or other sensitive detail) so the error is safe to persist
     * in NotificationLog.error_message.
     */
    private static String sanitize(String message) {
        if (message == null) return "";
        // Trim to first line only (SMTP errors are often multi-line).
        int newline = message.indexOf('\n');
        String firstLine = newline > 0 ? message.substring(0, newline) : message;
        return firstLine.length() > 200 ? firstLine.substring(0, 200) : firstLine;
    }

    private static boolean looksLikeHtml(String body) {
        if (body == null) return false;
        String trimmed = body.trim();
        return trimmed.startsWith("<") && (trimmed.contains("</") || trimmed.endsWith(">"));
    }

    private static String maskEmail(String email) {
        if (email == null) return "null";
        int at = email.indexOf('@');
        if (at <= 1) return "***";
        return email.charAt(0) + "***" + email.substring(at);
    }
}