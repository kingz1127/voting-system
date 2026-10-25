package com.votingapp.gateway.ratelimit;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.context.annotation.Configuration;

/**
 * Rate limiting configuration. Bound from `app.rate-limit.*` in application.yml.
 *
 * Three dimensions:
 *   - anonymousPerIp: requests per minute per IP for unauthenticated paths.
 *   - authenticatedPerUser: requests per minute per user ID for authenticated
 *     paths (after JWT validation).
 *   - loginPerIp: stricter limit for login/OTP/register endpoints that are
 *     more attractive to brute-force attackers.
 */
@Configuration
@ConfigurationProperties(prefix = "app.rate-limit")
public class RateLimitConfig {

    private int anonymousPerIpPerMinute = 60;
    private int authenticatedPerUserPerMinute = 120;
    private int loginPerIpPerMinute = 10;

    public int getAnonymousPerIpPerMinute() { return anonymousPerIpPerMinute; }
    public void setAnonymousPerIpPerMinute(int v) { this.anonymousPerIpPerMinute = v; }

    public int getAuthenticatedPerUserPerMinute() { return authenticatedPerUserPerMinute; }
    public void setAuthenticatedPerUserPerMinute(int v) { this.authenticatedPerUserPerMinute = v; }

    public int getLoginPerIpPerMinute() { return loginPerIpPerMinute; }
    public void setLoginPerIpPerMinute(int v) { this.loginPerIpPerMinute = v; }
}