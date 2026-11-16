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
                        .requestMatchers(HttpMethod.GET, "/uploads/**").permitAll()

                        // Candidate approve/reject — SUPER_ADMIN only
                        .requestMatchers(HttpMethod.POST, "/candidates/*/approve").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/candidates/*/reject").hasRole("SUPER_ADMIN")

                        // Candidate registration & uploads
                        .requestMatchers(HttpMethod.POST, "/candidates").hasRole("ADMIN")
                        .requestMatchers(HttpMethod.POST, "/uploads/**").hasAnyRole("ADMIN", "SUPER_ADMIN")

                        // Election cycle write operations — SUPER_ADMIN only
                        .requestMatchers(HttpMethod.POST, "/elections").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/elections/*/force-close").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/parties").hasRole("SUPER_ADMIN")
                        .requestMatchers(HttpMethod.POST, "/offices").hasRole("SUPER_ADMIN")

                        // Read operations require authentication
                        .requestMatchers(HttpMethod.GET, "/elections/**", "/offices/**", "/parties/**", "/candidates/**").authenticated()

                        // Everything else requires authentication (called only once)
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