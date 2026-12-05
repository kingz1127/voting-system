package com.votingapp.voter.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.dto.ApiErrorResponse;
import com.votingapp.voter.security.GatewayHeaderAuthFilter;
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
 * Security configuration for voter-service.
 *
 * Endpoint rules:
 *   - Public: actuator, swagger
 *   - /voters/me: VOTER only (returns the caller's own profile)
 *   - /voters/pending-review, /voters/{id}/decision: SUPPORT only
 *     (Support owns the voter review queue; ADMIN / SUPER_ADMIN are intentionally excluded.)
 *   - /voters/stats: any authenticated user (per decision D7=A)
 *   - /voters, /voters/{id}: ADMIN or SUPER_ADMIN only
 *     (Admin registry; SUPPORT is intentionally excluded.)
 *   - everything else: authenticated
 *
 * In future batches, admin scope checks will be enforced per-ADMIN via a call
 * to auth-service. Per D7=A, that scope check is deferred to Batch 9.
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
                        // Error dispatch: without this an unhandled exception is re-routed to
                        // /error and comes back as a misleading 401 "Authentication required".
                        .requestMatchers("/error").permitAll()
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()


                        .requestMatchers(HttpMethod.POST, "/voters/register").permitAll()

                        // Own profile — VOTER only
                        .requestMatchers(HttpMethod.GET, "/voters/me").hasRole("VOTER")

                        // Support verification endpoints — SUPPORT owns the voter review queue.
                        // ADMIN and SUPER_ADMIN are intentionally excluded from the support queue.
                        .requestMatchers(HttpMethod.GET, "/voters/pending-review")
                        .hasRole("SUPPORT")
                        .requestMatchers(HttpMethod.POST, "/voters/*/decision")
                        .hasRole("SUPPORT")

                        // Stats — any authenticated user
                        .requestMatchers(HttpMethod.GET, "/voters/stats").authenticated()

                        // Registry and single-profile lookups expose personal data: ADMIN / SUPER_ADMIN only.
                        // SUPPORT is intentionally excluded from the admin registry.
                        .requestMatchers(HttpMethod.GET, "/voters", "/voters/{id}")
                        .hasAnyRole("ADMIN", "SUPER_ADMIN")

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