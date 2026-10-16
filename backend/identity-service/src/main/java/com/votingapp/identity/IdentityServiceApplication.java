package com.votingapp.identity;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.context.annotation.Bean;

import java.security.SecureRandom;
import java.time.Clock;

@SpringBootApplication
public class IdentityServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(IdentityServiceApplication.class, args);
    }

    /**
     * Injected Clock makes age calculations testable. The default is UTC so
     * that "today" does not silently flip during a nightly test run.
     */
    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * A single shared SecureRandom bean so all token/number generators use
     * one cryptographically strong source.
     */
    @Bean
    public SecureRandom secureRandom() {
        return new SecureRandom();
    }
}