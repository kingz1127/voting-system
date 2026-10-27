package com.votingapp.notification.health;

import com.votingapp.notification.config.EmailProperties;
import jakarta.mail.Session;
import jakarta.mail.Transport;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.actuate.health.Health;
import org.springframework.boot.actuate.health.HealthIndicator;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.stereotype.Component;

import java.util.Properties;

/**
 * Health indicator that verifies the SMTP configuration is *reachable and
 * authenticated* — not just that the app started.
 *
 * <p>This closes the gap left by Spring Boot's default `/actuator/health`,
 * which reports UP whenever the context started, even if Brevo credentials
 * are wrong. Prompt §17 requires "readiness and liveness information" that
 * reflects actual service health.
 *
 * <p>The check opens a TCP connection to the SMTP host, authenticates, and
 * closes. It does NOT send an email. It runs on every `/actuator/health`
 * call, so it's throttled internally to once per 30 seconds — repeated
 * actuator scrapes from Prometheus/K8s don't hammer Brevo.
 *
 * <p>Only registered when {@code app.email.provider=smtp}. For the
 * {@code logging} provider, no SMTP check applies and the health indicator
 * is a no-op (health reports UP by default).
 */
@Component("emailProvider")
@ConditionalOnProperty(name = "app.email.provider", havingValue = "smtp", matchIfMissing = true)
public class EmailProviderHealthIndicator implements HealthIndicator {

    private static final Logger log = LoggerFactory.getLogger(EmailProviderHealthIndicator.class);
    private static final long CACHE_TTL_MS = 30_000;

    private final EmailProperties properties;
    private final String smtpHost;
    private final int smtpPort;
    private final String smtpUser;
    private final String smtpPass;

    private volatile Health cached;
    private volatile long lastCheckedAt;

    public EmailProviderHealthIndicator(
            EmailProperties properties,
            @Value("${spring.mail.host}") String smtpHost,
            @Value("${spring.mail.port:2525}") int smtpPort,
            @Value("${spring.mail.username:}") String smtpUser,
            @Value("${spring.mail.password:}") String smtpPass) {
        this.properties = properties;
        this.smtpHost = smtpHost;
        this.smtpPort = smtpPort;
        this.smtpUser = smtpUser;
        this.smtpPass = smtpPass;
    }

    @Override
    public Health health() {
        long now = System.currentTimeMillis();
        if (cached != null && now - lastCheckedAt < CACHE_TTL_MS) {
            return cached;
        }

        Health fresh = check();
        cached = fresh;
        lastCheckedAt = now;
        return fresh;
    }

    private Health check() {
        try {
            Properties props = new Properties();
            props.put("mail.smtp.auth", "true");
            props.put("mail.smtp.starttls.enable", "true");
            props.put("mail.smtp.starttls.required", "true");
            props.put("mail.smtp.connectiontimeout", "5000");
            props.put("mail.smtp.timeout", "5000");

            Session session = Session.getInstance(props);
            try (Transport transport = session.getTransport("smtp")) {
                transport.connect(smtpHost, smtpPort, smtpUser, smtpPass);
                // Close without sending.
            }
            return Health.up()
                    .withDetail("provider", "smtp")
                    .withDetail("host", smtpHost)
                    .withDetail("port", smtpPort)
                    .withDetail("sender", properties.fromAddress())
                    .build();
        } catch (Exception e) {
            log.warn("Email health check failed: {}", e.getMessage());
            // Do not expose the exception message to the client — it may
            // include credentials or hostnames.
            return Health.down()
                    .withDetail("provider", "smtp")
                    .withDetail("host", smtpHost)
                    .withDetail("port", smtpPort)
                    .withDetail("reason", "SMTP connection or authentication failed")
                    .build();
        }
    }
}