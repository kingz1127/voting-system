package com.votingapp.auth.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

/**
 * Password hashing for the entire application.
 *
 * BCrypt with cost factor 12. At the time of writing (2026) this is roughly
 * 250 ms per hash on ordinary server hardware: slow enough to make offline
 * brute-force attacks expensive, fast enough not to make login unpleasant.
 *
 * Cost factor must be increased periodically. When that happens, old hashes
 * still verify with their original cost — BCrypt hashes are self-describing.
 * A "rehash on login" flow (verify old, re-encode with new cost) is the
 * standard migration; we do not implement it in Batch 3 but it is a natural
 * candidate for later.
 */
@Configuration
public class PasswordEncoderConfig {

    @Bean
    public PasswordEncoder passwordEncoder() {
        return new BCryptPasswordEncoder(12);
    }
}