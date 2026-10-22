package com.votingapp.liveresults.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;

/**
 * Security configuration for live-results-service.
 *
 * The public WebSocket topics and the REST snapshot endpoint are for
 * aggregate results that are meant to be public (or, during an open
 * election, contain only turnout). They are permitAll.
 *
 * Actuator is permitAll for k8s probes.
 *
 * Note: WebSocket connections are not authenticated. That is deliberate —
 * aggregate results are public information. Any authenticated-only access
 * would need the API Gateway (Batch 9) to authenticate the WebSocket
 * handshake before it reaches live-results-service.
 */
@Configuration
@EnableWebSecurity
public class SecurityConfig {

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
                        .requestMatchers("/ws/**").permitAll()
                        .requestMatchers("/live-results/**").permitAll()
                        .anyRequest().authenticated()
                );
        return http.build();
    }
}