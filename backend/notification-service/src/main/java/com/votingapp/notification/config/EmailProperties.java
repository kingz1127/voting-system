package com.votingapp.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Email delivery configuration. Bound from {@code app.email.*}.
 *
 * <p>The provider selector chooses between {@code smtp} (real delivery)
 * and {@code logging} (dev/test fallback).
 *
 * <p>The sender address MUST be a Brevo-verified address, or Brevo will
 * reject every send with {@code 553 Sender not verified}. See
 * docs/brevo-setup.md.
 *
 * <p>The {@code frontendBaseUrl} is used ONLY for trusted link
 * construction in templates. It must NOT be derived from an inbound
 * Host header (prompt §6).
 */
@ConfigurationProperties(prefix = "app.email")
public record EmailProperties(
        Provider provider,
        String fromAddress,
        String fromName,
        String replyTo,
        String frontendBaseUrl,
        String supportAddress,
        String applicationPublicName
) {

    public enum Provider {
        SMTP,
        LOGGING
    }

    public EmailProperties {
        if (provider == null) {
            provider = Provider.SMTP;
        }
        if (fromAddress == null || fromAddress.isBlank()) {
            throw new IllegalArgumentException("app.email.from-address is required");
        }
        if (fromName == null || fromName.isBlank()) {
            fromName = "Nigerian Voting System (Demo)";
        }
        if (replyTo == null || replyTo.isBlank()) {
            replyTo = fromAddress;
        }
        if (frontendBaseUrl == null || frontendBaseUrl.isBlank()) {
            frontendBaseUrl = "http://localhost:3000";
        }
        if (!frontendBaseUrl.startsWith("http://") && !frontendBaseUrl.startsWith("https://")) {
            throw new IllegalArgumentException(
                    "app.email.frontend-base-url must be an absolute http(s) URL");
        }
        if (supportAddress == null || supportAddress.isBlank()) {
            supportAddress = fromAddress;
        }
        if (applicationPublicName == null || applicationPublicName.isBlank()) {
            applicationPublicName = "Nigerian Voting System (Demo)";
        }
    }

    public String toSafeString() {
        return "provider=" + provider +
                " from=" + fromAddress +
                " name=" + fromName +
                " frontend=" + frontendBaseUrl;
    }
}