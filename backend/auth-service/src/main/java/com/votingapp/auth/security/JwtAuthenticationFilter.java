package com.votingapp.auth.security;

import com.votingapp.auth.service.DeviceSessionService;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.lang.NonNull;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.authentication.WebAuthenticationDetailsSource;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Parses `Authorization: Bearer <token>` and installs an authenticated
 * principal in the SecurityContext.
 *
 * Behavior:
 *   - No Authorization header → filter does nothing (anonymous).
 *   - Malformed/expired token → filter does nothing (anonymous). The
 *     AuthenticationEntryPoint will return 401 if the endpoint requires auth.
 *   - Valid token but session revoked → filter does nothing.
 *   - Valid token and active session → sets Authentication.
 *
 * The filter does NOT decide access. It only establishes identity. Access
 * decisions live in SecurityConfig and in method-level @PreAuthorize.
 */
@Component
public class JwtAuthenticationFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(JwtAuthenticationFilter.class);
    private static final String AUTH_HEADER = "Authorization";
    private static final String BEARER = "Bearer ";

    private final JwtService jwtService;
    private final DeviceSessionService sessionService;

    public JwtAuthenticationFilter(JwtService jwtService,
                                   DeviceSessionService sessionService) {
        this.jwtService = jwtService;
        this.sessionService = sessionService;
    }

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String header = request.getHeader(AUTH_HEADER);
        if (header == null || !header.startsWith(BEARER)) {
            filterChain.doFilter(request, response);
            return;
        }

        String token = header.substring(BEARER.length()).trim();
        if (token.isEmpty()) {
            filterChain.doFilter(request, response);
            return;
        }

        try {
            JwtService.ValidatedToken validated = jwtService.validate(token);

            // Confirm the session is still active (not logged out, not
            // force-logged-out by a new device).
            if (sessionService.findSession(validated.sessionId()).isEmpty()) {
                log.debug("Token valid but session {} not active", validated.sessionId());
                filterChain.doFilter(request, response);
                return;
            }

            AuthenticationPrincipal principal = new AuthenticationPrincipal(
                    validated.userId(), validated.role(), validated.sessionId());

            UsernamePasswordAuthenticationToken auth =
                    new UsernamePasswordAuthenticationToken(
                            principal,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + validated.role().name())));
            auth.setDetails(new WebAuthenticationDetailsSource().buildDetails(request));
            SecurityContextHolder.getContext().setAuthentication(auth);

            // Best-effort touch. Updates last-seen-at.
            sessionService.touch(validated.sessionId());

        } catch (JwtValidationException e) {
            // Do not fail the request here. Let Spring's authorization layer
            // decide whether the endpoint requires authentication.
            log.debug("JWT validation failed: {}", e.getMessage());
        }

        filterChain.doFilter(request, response);
    }
}