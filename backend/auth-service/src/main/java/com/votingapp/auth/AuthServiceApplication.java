package com.votingapp.auth;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.context.annotation.Bean;

import java.security.SecureRandom;
import java.time.Clock;

@SpringBootApplication
@ConfigurationPropertiesScan
public class AuthServiceApplication {

    public static void main(String[] args) {
        SpringApplication.run(AuthServiceApplication.class, args);
    }

    @Bean
    public Clock clock() {
        return Clock.systemUTC();
    }

    /**
     * Shared cryptographically strong RNG. Used by OTP generation and any
     * future token/number generation that must not use java.util.Random.
     */
    @Bean
    public SecureRandom secureRandom() {
        return new SecureRandom();
    }
}