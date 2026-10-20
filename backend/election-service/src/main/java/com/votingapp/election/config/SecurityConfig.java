package com.votingapp.election.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.dto.ApiErrorResponse;
import com.votingapp.election.security.GatewayHeaderAuthFilter;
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
 * Security configuration for election-service.
 *
 * Authentication: derived from X-User-Id and X-User-Role headers set by the
 * API Gateway. No JWT parsing here.
 *
 * Endpoint rules (finalized in 4.3b when controllers exist):
 *   - /actuator/health, /actuator/info, /v3/api-docs/**, /swagger-ui/** → public
 *   - POST /elections, POST /elections/{id}/force-close → SUPER_ADMIN only
 *   - POST /offices → SUPER_ADMIN only
 *   - POST /parties → SUPER_ADMIN only
 *   - GET /elections, GET /offices, GET /parties → authenticated
 *   - everything else → authenticated
 *
 * Rule application is deferred to 4.3b; this file uses a permissive default
 * so that the current 17 tests (which do not exercise endpoints) still pass.
 * 4.3b replaces anyRequest().permitAll() with the real rules.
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
                        // Public
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()

                        // Election cycle write operations — SUPER_ADMIN only
                        .requestMatchers(HttpMethod.POST, "/elections").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/elections/*/force-close").hasRole("SUPER_ADMIN")

                        // Party write operations — SUPER_ADMIN only
                        .requestMatchers(HttpMethod.POST, "/parties").hasRole("SUPER_ADMIN")

                        // Office write operations — SUPER_ADMIN only
                        .requestMatchers(HttpMethod.POST, "/offices").hasRole("SUPER_ADMIN")

                        // Read operations require authentication (any role).
                        // Precise role checks are deferred to gateway-level filtering;
                        // election-service trusts authenticated callers.
                        .requestMatchers(HttpMethod.GET, "/elections/**", "/offices/**", "/parties/**").authenticated()

                        // Everything else requires authentication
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

    private void writeProblem(HttpServletResponse res, int status, String title, String detail, String path)
            throws IOException {
        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank", title, status, detail, path, Instant.now(), null, Map.of());
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        res.getWriter().write(objectMapper.writeValueAsString(body));
    }
}