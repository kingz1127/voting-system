package com.votingapp.election.security;

import com.votingapp.common.enums.UserRole;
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
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;
import java.util.UUID;

/**
 * Reads X-User-Id and X-User-Role headers (set by the API Gateway in
 * production, or by tests) and populates the SecurityContext.
 *
 * Behavior:
 *   - Both headers present and valid → authenticated.
 *   - Both headers absent → anonymous. Spring Security's URL rules apply.
 *   - Only one header present, or role is not a valid UserRole, or userId
 *     is not a valid UUID → treated as anonymous (not rejected here).
 *
 * The filter does not reject requests. Spring Security's authorization
 * rules decide whether the endpoint requires auth and whether the role
 * is sufficient.
 *
 * SECURITY NOTE: this filter blindly trusts headers. That is correct for
 * a service behind the API Gateway, which MUST:
 *   (a) validate the JWT, and
 *   (b) strip any X-User-* headers supplied by clients before forwarding.
 * Both are enforced in Batch 9. Until then, election-service must not be
 * directly reachable from the public internet.
 */
@Component
public class GatewayHeaderAuthFilter extends OncePerRequestFilter {

    private static final Logger log = LoggerFactory.getLogger(GatewayHeaderAuthFilter.class);
    private static final String HDR_USER_ID = "X-User-Id";
    private static final String HDR_USER_ROLE = "X-User-Role";

    @Override
    protected void doFilterInternal(@NonNull HttpServletRequest request,
                                    @NonNull HttpServletResponse response,
                                    @NonNull FilterChain filterChain)
            throws ServletException, IOException {

        String userIdHeader = request.getHeader(HDR_USER_ID);
        String roleHeader = request.getHeader(HDR_USER_ROLE);

        if (userIdHeader != null && roleHeader != null) {
            try {
                UUID userId = UUID.fromString(userIdHeader);
                UserRole role = UserRole.valueOf(roleHeader);

                AuthenticationPrincipal principal = new AuthenticationPrincipal(userId, role);
                UsernamePasswordAuthenticationToken auth = new UsernamePasswordAuthenticationToken(
                        principal,
                        null,
                        List.of(new SimpleGrantedAuthority("ROLE_" + role.name()))
                );
                SecurityContextHolder.getContext().setAuthentication(auth);
            } catch (IllegalArgumentException e) {
                log.debug("Rejected gateway headers: userId={} role={}",
                        userIdHeader, roleHeader);
            }
        }

        filterChain.doFilter(request, response);
    }
}