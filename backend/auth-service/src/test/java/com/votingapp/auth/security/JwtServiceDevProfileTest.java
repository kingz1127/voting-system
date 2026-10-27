package com.votingapp.auth.security;

import com.votingapp.auth.config.JwtProperties;
import org.junit.jupiter.api.Test;
import org.springframework.mock.env.MockEnvironment;

import java.time.Duration;

import static org.junit.jupiter.api.Assertions.*;

/**
 * Verifies that JwtService refuses to start without a signing key outside
 * the `dev` profile, and falls back to an ephemeral key inside `dev`.
 */
class JwtServiceDevProfileTest {

    private static JwtProperties propsWithoutSecret() {
        return new JwtProperties(
                null,                    // secret unset
                "votingapp-auth",
                Duration.ofMinutes(15),
                Duration.ofDays(7));
    }

    private static JwtProperties propsWithSecret() {
        return new JwtProperties(
                "a".repeat(64),          // 64-char secret, well above 32-byte minimum
                "votingapp-auth",
                Duration.ofMinutes(15),
                Duration.ofDays(7));
    }

    @Test
    void refusesToStartWithoutSecretOutsideDev() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("docker");   // not "dev"

        assertThrows(IllegalStateException.class,
                () -> new JwtService(propsWithoutSecret(), java.time.Clock.systemUTC(), env));
    }

    @Test
    void startsWithEphemeralKeyInDev() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("dev");

        // Should not throw — ephemeral key is generated with a loud warning.
        JwtService svc = new JwtService(
                propsWithoutSecret(), java.time.Clock.systemUTC(), env);
        assertNotNull(svc);
    }

    @Test
    void startsWithConfiguredSecretInAnyProfile() {
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("docker");

        // With a secret set, startup succeeds in any profile.
        JwtService svc = new JwtService(
                propsWithSecret(), java.time.Clock.systemUTC(), env);
        assertNotNull(svc);
    }

    @Test
    void rejectsShortConfiguredSecret() {
        JwtProperties shortProps = new JwtProperties(
                "too-short",              // < 32 bytes
                "votingapp-auth",
                Duration.ofMinutes(15),
                Duration.ofDays(7));
        MockEnvironment env = new MockEnvironment();
        env.setActiveProfiles("docker");

        assertThrows(IllegalStateException.class,
                () -> new JwtService(shortProps, java.time.Clock.systemUTC(), env));
    }
}