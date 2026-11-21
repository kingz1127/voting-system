package com.votingapp.ballot.config;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.ballot.security.GatewayHeaderAuthFilter;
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
 * Security configuration for ballot-service.
 *
 * Endpoint rules:
 *   - Public: actuator, swagger
 *   - POST /votes: VOTER only
 *   - GET /ballot/me: VOTER only
 *   - everything else: authenticated
 *
 * Note: the caller's identity comes from X-User-Id header. A VOTER can only
 * vote as themselves (the controller uses the caller's userId, not a
 * client-supplied id). A VOTER cannot vote on behalf of another voter.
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

                        // LGA names for the registration picker: public reference data (registration happens before login)
                        .requestMatchers(HttpMethod.GET, "/geo/lgas").permitAll()

                        .requestMatchers(HttpMethod.POST, "/votes/geo-check").hasRole("VOTER")
                        .requestMatchers(HttpMethod.GET, "/votes/geo-policy").hasRole("VOTER")
                        .requestMatchers(HttpMethod.POST, "/votes").hasRole("VOTER")
                        .requestMatchers(HttpMethod.GET, "/ballot/me").hasRole("VOTER")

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