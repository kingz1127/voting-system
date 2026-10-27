package com.votingapp.auth.internal;

import org.springframework.boot.context.properties.ConfigurationProperties;

/**
 * Configuration for the internal service-to-service authentication token.
 *
 * <p>Bound from {@code app.internal.service-token}. The token is a shared
 * secret between auth-service and the internal services that call it
 * (currently only candidate-service, for the has-scope check). It must be
 * at least 32 bytes of high-entropy data, generated with
 * {@code openssl rand -base64 32}.
 *
 * <p>If the token is unset, calls that carry {@code X-Service-Token} are
 * refused (fail-closed). Interactive SUPER_ADMIN calls still work — they
 * don't need the token.
 *
 * <p>This is a stop-gap until mTLS. It provides "anyone with the shared
 * secret" access, not "only service X". Every service currently uses the
 * same token. A future ADR will introduce per-service tokens or mTLS.
 */
@ConfigurationProperties(prefix = "app.internal")
public record InternalServiceTokenProperties(String serviceToken) {

    public InternalServiceTokenProperties {
        if (serviceToken != null && !serviceToken.isBlank() && serviceToken.length() < 32) {
            throw new IllegalArgumentException(
                    "app.internal.service-token must be at least 32 characters when set");
        }
    }

    public boolean isConfigured() {
        return serviceToken != null && !serviceToken.isBlank();
    }
}