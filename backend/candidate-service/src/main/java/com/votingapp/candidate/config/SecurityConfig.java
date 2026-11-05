package com.votingapp.candidate.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.candidate.security.GatewayHeaderAuthFilter;
import com.votingapp.common.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;

import java.io.IOException;
import java.time.Instant;
import java.util.Map;

/**
 * Security configuration for candidate-service.
 *
 * Authentication: from X-User-Id and X-User-Role headers set by the gateway.
 *
 * Endpoint rules:
 *   - Public: actuator, swagger
 *   - POST /candidates: ADMIN only (scope verified via auth-service)
 *   - POST /candidates/{id}/approve, /reject: SUPER_ADMIN only
 *   - GET /candidates: any authenticated user
 *   - Everything else: authenticated
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final GatewayHeaderAuthFilter authFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(GatewayHeaderAuthFilter authFilter, ObjectMapper objectMapper) {
        this.authFilter = authFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()

                        // Approve/reject are Super Admin operations
                        .requestMatchers(HttpMethod.POST, "/candidates/*/approve").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/candidates/*/reject").hasRole("SUPER_ADMIN")

                        // Candidate registration: ADMIN only.
                        // Whether the admin is scoped to the specific office is
                        // enforced in CandidateServiceImpl via AuthServiceClient.
                        .requestMatchers(HttpMethod.POST, "/candidates").hasRole("ADMIN")

                        // Reads: any authenticated user
                        .requestMatchers(HttpMethod.GET, "/candidates/**").authenticated()

                        .requestMatchers(HttpMethod.POST, "/uploads/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
                        .requestMatchers(HttpMethod.GET,  "/uploads/**").permitAll()   // dev only; prod → CDN

                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeProblem(res,
                                401, "Unauthorized", "Authentication required", req.getRequestURI()))
                        .accessDeniedHandler((req, res, e) -> writeProblem(res,
                                403, "Forbidden", "Insufficient permission", req.getRequestURI()))
                )
                .addFilterBefore(authFilter, UsernamePasswordAuthenticationFilter.class);

        return http.build();
    }

    private void writeProblem(HttpServletResponse res, int status, String title,
                              String detail, String path) throws IOException {
        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank", title, status, detail, path, Instant.now(), null, Map.of());
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write(objectMapper.writeValueAsString(body));
    }
}