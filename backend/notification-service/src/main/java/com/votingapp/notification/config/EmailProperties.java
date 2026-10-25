package com.votingapp.notification.config;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Binds app.email.* (env: APP_EMAIL_FROMADDRESS, APP_EMAIL_FROMNAME, ...).
 * The from address must be a verified sender in Brevo.
 */
@ConfigurationProperties(prefix = "app.email")
public record EmailProperties(
        String fromAddress,
        String fromName,
        int maxAttempts) {

    public EmailProperties {
        if (fromName == null || fromName.isBlank()) {
            fromName = "Voting System Demo";
        }
        if (maxAttempts < 1) {
            maxAttempts = 3;
        }
    }

    public boolean hasFromAddress() {
        return fromAddress != null && !fromAddress.isBlank();
    }
}
