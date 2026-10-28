package com.votingapp.auth.service;

import org.springframework.stereotype.Component;

import java.security.SecureRandom;

/**
 * Generates temporary passwords for invited admin accounts.
 *
 * <p>Format: {@code Temp-} + 14 chars from a 62-char alphabet (upper, lower,
 * digits). That's about 83 bits of entropy — enough that a random guess will
 * not succeed against an account locked at 5 attempts. The prefix
 * {@code Temp-} makes it obvious in an email that this is not a permanent
 * password, and helps the frontend/backend distinguish temporary passwords
 * in logs (though we never log them).
 *
 * <p>Temporary passwords are single-use: they must be replaced on first
 * login (enforced by {@code first_login_completed = false} in {@link
 * com.votingapp.auth.entity.UserAccount}).
 */
@Component
public class TempPasswordGenerator {

    private static final String PREFIX = "Temp-";
    private static final String ALPHABET =
            "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789";
    private static final int SUFFIX_LENGTH = 14;

    private final SecureRandom random;

    public TempPasswordGenerator(SecureRandom random) {
        this.random = random;
    }

    public String generate() {
        StringBuilder sb = new StringBuilder(PREFIX.length() + SUFFIX_LENGTH);
        sb.append(PREFIX);
        for (int i = 0; i < SUFFIX_LENGTH; i++) {
            sb.append(ALPHABET.charAt(random.nextInt(ALPHABET.length())));
        }
        return sb.toString();
    }
}