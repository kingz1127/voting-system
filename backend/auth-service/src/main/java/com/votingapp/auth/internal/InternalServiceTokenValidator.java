package com.votingapp.auth.internal;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.stereotype.Component;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * Validates the {@code X-Service-Token} header against the configured
 * shared secret using a constant-time comparison.
 *
 * <p>Extracted from the {@code has-scope} controller so the same pattern
 * can be reused by other internal endpoints added in future PRs. Currently
 * only {@link com.votingapp.auth.controller.AdminAssignmentController#hasScope}
 * uses it.
 */
@Component
public class InternalServiceTokenValidator {

    static final String HEADER = "X-Service-Token";

    private final InternalServiceTokenProperties properties;

    public InternalServiceTokenValidator(InternalServiceTokenProperties properties) {
        this.properties = properties;
    }

    /**
     * @return true if the header is present, the property is configured,
     *         and the values match in constant time. false otherwise.
     *         Never throws — callers must decide how to respond to false.
     */
    public boolean isValid(HttpServletRequest request) {
        if (!properties.isConfigured()) {
            return false;
        }
        String presented = request.getHeader(HEADER);
        if (presented == null || presented.isBlank()) {
            return false;
        }
        return constantTimeEquals(presented, properties.serviceToken());
    }

    public boolean isConfigured() {
        return properties.isConfigured();
    }

    private static boolean constantTimeEquals(String a, String b) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] ha = md.digest(a.getBytes(StandardCharsets.UTF_8));
            byte[] hb = md.digest(b.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(ha, hb);
        } catch (Exception e) {
            return false;
        }
    }
}