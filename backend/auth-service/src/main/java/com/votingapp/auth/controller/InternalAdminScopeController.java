package com.votingapp.auth.controller;

import com.votingapp.auth.dto.HasScopeResponse;
import com.votingapp.auth.enums.AdminScopeType;
import com.votingapp.auth.internal.InternalServiceTokenValidator;
import com.votingapp.auth.service.AdminAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.UUID;

/**
 * INTERNAL endpoint. Used by candidate-service (and later voter-service,
 * ballot-service) to verify that a given admin is scoped to a given
 * office/jurisdiction before performing a scoped operation.
 *
 * <p>Authentication: X-Service-Token header matching
 * app.internal.service-token. Fail-closed if the token is not configured.
 *
 * <p>This endpoint is separate from the interactive
 * {@code /admin/assignments/{adminId}/has-scope} endpoint. That one is
 * SUPER_ADMIN-only. This one is service-token-only. Keeping them separate
 * makes the auth model trivial to reason about.
 *
 * <p>The gateway must NOT route {@code /internal/**} publicly. See
 * api-gateway routes — there is no /internal route, and the gateway's
 * SecurityConfig rejects it.
 */
@RestController
@RequestMapping(path = "/internal", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Internal — Admin Scope",
        description = "Service-to-service admin scope check. Never expose publicly.")
public class InternalAdminScopeController {

    private final AdminAssignmentService service;
    private final InternalServiceTokenValidator tokenValidator;

    private final com.votingapp.auth.repository.UserAccountRepository users;
    private final java.time.Clock clock;

    // Inject users and clock in the constructor:
    public InternalAdminScopeController(
            AdminAssignmentService service,
            InternalServiceTokenValidator tokenValidator,
            com.votingapp.auth.repository.UserAccountRepository users,
            java.time.Clock clock) {
        this.service = service;
        this.tokenValidator = tokenValidator;
        this.users = users;
        this.clock = clock;
    }

    @org.springframework.web.bind.annotation.PostMapping(path = "/assign-voter-id")
    @org.springframework.web.bind.annotation.ResponseStatus(HttpStatus.NO_CONTENT)
    public void assignVoterId(
            @RequestParam String appIdentityNumber,
            @RequestParam String voterId,
            HttpServletRequest request) {

        if (!tokenValidator.isValid(request)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or missing service token");
        }

        users.findByAppIdentityNumber(appIdentityNumber.trim()).ifPresent(user -> {
            user.setLoginId(voterId.trim(), Instant.now(clock));
            users.saveAndFlush(user);
        });
    }

    /**
     * Resolves the login account id for an App Identity Number. Used by voter-service so
     * a voter profile is bound to the right account on the server, never to an id the
     * client supplies. Requires X-Service-Token; not routed through the gateway.
     */
    @GetMapping(path = "/user-id")
    public java.util.Map<String, UUID> userIdByAppIdentityNumber(
            @RequestParam String appIdentityNumber,
            HttpServletRequest request) {

        if (!tokenValidator.isValid(request)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid or missing service token");
        }

        var user = users.findByAppIdentityNumber(appIdentityNumber.trim())
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Unknown identity number"));
        return java.util.Map.of("userId", user.getId());
    }

    @GetMapping(path = "/has-scope")
    @Operation(
            summary = "Check if an admin has a specific scope assignment (internal)",
            description = "Requires X-Service-Token. Used by candidate-service."
    )
    public HasScopeResponse hasScope(
            @RequestParam UUID adminId,
            @RequestParam AdminScopeType scopeType,
            @RequestParam String scopeValue,
            HttpServletRequest request) {

        if (!tokenValidator.isValid(request)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Invalid or missing service token");
        }

        boolean has = service.isAdminScopedTo(adminId, scopeType, scopeValue);
        return new HasScopeResponse(has);
    }


}