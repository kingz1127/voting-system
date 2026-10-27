package com.votingapp.auth.util;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;

/**
 * SHA-256 hashing helpers. Extracted to avoid duplicating the same
 * boilerplate in {@code AuthServiceImpl}, {@code OtpServiceImpl}, and
 * {@code RecoveryServiceImpl}.
 *
 * <p>This is NOT a password hash. Passwords must use BCrypt (see
 * {@code PasswordEncoderConfig}). SHA-256 is used here for:
 * <ul>
 *   <li>Hashing refresh tokens before storage (deterministic compare).</li>
 *   <li>Hashing OTPs before storage (deterministic compare).</li>
 *   <li>Hashing IP addresses for rate-limit bucket keys (privacy).</li>
 * </ul>
 * These uses are safe with SHA-256 because the input is either
 * high-entropy (refresh tokens) or short-lived (OTPs, per-request IPs).
 * Do not use this method for password storage.
 */
public final class Sha256 {

    private Sha256() {}

    public static String hex(String input) {
        if (input == null) {
            throw new IllegalArgumentException("input is required");
        }
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] hash = md.digest(input.getBytes(StandardCharsets.UTF_8));
            StringBuilder sb = new StringBuilder(hash.length * 2);
            for (byte b : hash) {
                sb.append(String.format("%02x", b));
            }
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 not available", e);
        }
    }
}