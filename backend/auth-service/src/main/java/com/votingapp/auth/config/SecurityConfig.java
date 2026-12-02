//package com.votingapp.auth.config;
//
//import com.votingapp.auth.security.JwtAuthenticationFilter;
//import com.votingapp.common.dto.ApiErrorResponse;
//import com.fasterxml.jackson.databind.ObjectMapper;
//import jakarta.servlet.http.HttpServletResponse;
//import org.springframework.context.annotation.Bean;
//import org.springframework.context.annotation.Configuration;
//import org.springframework.http.HttpMethod;
//import org.springframework.http.MediaType;
//import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
//import org.springframework.security.config.annotation.web.builders.HttpSecurity;
//import org.springframework.security.config.http.SessionCreationPolicy;
//import org.springframework.security.web.SecurityFilterChain;
//import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
//
//import java.io.IOException;
//import java.time.Instant;
//import java.util.Map;
//
///**
// * Spring Security configuration.
// *
// * <p>Endpoint categories:
// * <ul>
// *   <li>Public: login, refresh, logout, OTP verify, OTP resend, recovery
// *       flows, actuator health/info, Swagger in dev profile.</li>
// *   <li>Internal: endpoints under /internal/** use X-Service-Token
// *       validated inside the controller. Gateway must not route /internal
// *       publicly. Fail-closed if the token is not configured.</li>
// *   <li>Admin-only: /admin/** requires SUPER_ADMIN or ADMIN at the framework
// *       level; method-level @PreAuthorize further restricts specific
// *       operations.</li>
// *   <li>Everything else: authenticated.</li>
// * </ul>
// *
// * <p>Stateless: no HTTP session, no cookies. Tokens are the only credential.
// * CSRF disabled because we do not use cookies. CORS is configured at the
// * gateway for any browser client.
// */
//@Configuration
//@EnableMethodSecurity
//public class SecurityConfig {
//
//    private final JwtAuthenticationFilter jwtFilter;
//    private final ObjectMapper objectMapper;
//
//    public SecurityConfig(JwtAuthenticationFilter jwtFilter, ObjectMapper objectMapper) {
//        this.jwtFilter = jwtFilter;
//        this.objectMapper = objectMapper;
//    }
//
//    @Bean
//    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
//        http
//                .csrf(csrf -> csrf.disable())
//                .cors(cors -> cors.disable())
//                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
//                .authorizeHttpRequests(auth -> auth
//                        // Error dispatch. Without this, any unhandled exception makes
//                        // Spring forward to /error, which would be rejected with a
//                        // misleading 401 that hides the real failure.
//                        .requestMatchers("/error").permitAll()
//
//                        // Actuator
//                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()
//
//                        // Swagger (dev profile only)
//                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()
//
//                        // Public auth flows
//                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/auth/refresh").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/auth/logout").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/auth/otp/verify").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/auth/otp/resend").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/auth/recovery/**").permitAll()
//
//                        // Public identity flows
//                        .requestMatchers(HttpMethod.POST, "/identity/register").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/identity/verify-email").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/identity/*/resend-verification").permitAll()
//                        .requestMatchers(HttpMethod.POST, "/identity/verify").permitAll()
//
//                        // Must be allowed for PENDING_VERIFICATION accounts.
//                        // The gateway enforces the "must change password" gate elsewhere.
//                        .requestMatchers(HttpMethod.POST, "/auth/change-password").authenticated()
//
//                        // Internal service-to-service endpoints. Auth is enforced INSIDE
//                        // the controller via X-Service-Token (fail-closed). The gateway
//                        // must not route /internal publicly.
//                        .requestMatchers("/internal/**").permitAll()
//
//                        // Service-to-service scope check. MUST come before /admin/**
//                        // (first match wins, otherwise this rule is never reached).
//                        .requestMatchers(HttpMethod.GET, "/admin/assignments/*/has-scope").permitAll()
//
//                        // Admin endpoints — framework-level check.
//                        .requestMatchers("/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")
//
//                        // Everything else requires authentication.
//                        .anyRequest().authenticated()
//                )
//                .exceptionHandling(ex -> ex
//                        .authenticationEntryPoint((req, res, e) -> writeProblem(res,
//                                401, "Unauthorized", "Authentication required", req.getRequestURI()))
//                        .accessDeniedHandler((req, res, e) -> writeProblem(res,
//                                403, "Forbidden", "Insufficient permission", req.getRequestURI()))
//                )
//                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);
//
//        return http.build();
//    }
//
//    private void writeProblem(HttpServletResponse res, int status, String title,
//                              String detail, String path) throws IOException {
//        ApiErrorResponse body = new ApiErrorResponse(
//                "about:blank", title, status, detail, path, Instant.now(), null, Map.of());
//        res.setStatus(status);
//        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
//        res.setCharacterEncoding("UTF-8");
//        res.getWriter().write(objectMapper.writeValueAsString(body));
//    }
//}

package com.votingapp.auth.config;

import com.votingapp.auth.security.JwtAuthenticationFilter;
import com.votingapp.common.dto.ApiErrorResponse;
import com.fasterxml.jackson.databind.ObjectMapper;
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
 * Spring Security configuration.
 *
 * <p>Endpoint categories:
 * <ul>
 *   <li>Public: login, refresh, logout, OTP verify, OTP resend, recovery
 *       flows, actuator health/info, Swagger in dev profile.</li>
 *   <li>Internal: endpoints under /internal/** use X-Service-Token
 *       validated inside the controller. Gateway must not route /internal
 *       publicly. Fail-closed if the token is not configured.</li>
 *   <li>Admin-only: /admin/** requires SUPER_ADMIN or ADMIN at the framework
 *       level; method-level @PreAuthorize further restricts specific
 *       operations.</li>
 *   <li>Everything else: authenticated.</li>
 * </ul>
 *
 * <p>Stateless: no HTTP session, no cookies. Tokens are the only credential.
 * CSRF disabled because we do not use cookies. CORS is configured at the
 * gateway for any browser client.
 */
@Configuration
@EnableMethodSecurity
public class SecurityConfig {

    private final JwtAuthenticationFilter jwtFilter;
    private final ObjectMapper objectMapper;

    public SecurityConfig(JwtAuthenticationFilter jwtFilter, ObjectMapper objectMapper) {
        this.jwtFilter = jwtFilter;
        this.objectMapper = objectMapper;
    }

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(cors -> cors.disable())
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        // Error dispatch. Without this, any unhandled exception makes
                        // Spring forward to /error, which would be rejected with a
                        // misleading 401 that hides the real failure.
                        .requestMatchers("/error").permitAll()

                        // Actuator
                        .requestMatchers("/actuator/health", "/actuator/health/**", "/actuator/info").permitAll()

                        // Swagger (dev profile only)
                        .requestMatchers("/v3/api-docs/**", "/swagger-ui/**", "/swagger-ui.html").permitAll()

                        // Public auth flows
                        .requestMatchers(HttpMethod.POST, "/auth/login").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/refresh").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/logout").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/otp/verify").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/otp/resend").permitAll()
                        .requestMatchers(HttpMethod.POST, "/auth/recovery/**").permitAll()

                        // Public identity flows
                        .requestMatchers(HttpMethod.POST, "/identity/register").permitAll()
                        .requestMatchers(HttpMethod.POST, "/identity/verify-email").permitAll()
                        .requestMatchers(HttpMethod.POST, "/identity/*/resend-verification").permitAll()
                        .requestMatchers(HttpMethod.POST, "/identity/verify").permitAll()

                        // Must be allowed for PENDING_VERIFICATION accounts.
                        // The gateway enforces the "must change password" gate elsewhere.
                        .requestMatchers(HttpMethod.POST, "/auth/change-password").authenticated()

                        // Internal service-to-service endpoints. Auth is enforced INSIDE
                        // the controller via X-Service-Token (fail-closed). The gateway
                        // must not route /internal publicly.
                        .requestMatchers("/internal/**").permitAll()

                        // Admin endpoints — framework-level check.
                        .requestMatchers("/admin/**").hasAnyRole("ADMIN", "SUPER_ADMIN")

                        // Everything else requires authentication.
                        .anyRequest().authenticated()
                )
                .exceptionHandling(ex -> ex
                        .authenticationEntryPoint((req, res, e) -> writeProblem(res,
                                401, "Unauthorized", "Authentication required", req.getRequestURI()))
                        .accessDeniedHandler((req, res, e) -> writeProblem(res,
                                403, "Forbidden", "Insufficient permission", req.getRequestURI()))
                )
                .addFilterBefore(jwtFilter, UsernamePasswordAuthenticationFilter.class);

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