package com.votingapp.auth.controller;

import com.votingapp.auth.dto.AdminInviteRequest;
import com.votingapp.auth.dto.AdminInviteResponse;
import com.votingapp.auth.dto.AdminUpdateRequest;
import com.votingapp.auth.dto.AdminUserResponse;
import com.votingapp.auth.security.AuthenticationPrincipal;
import com.votingapp.auth.security.RequestContext;
import com.votingapp.auth.service.AdminUserService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/admin/users", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Admin Users", description = "Super Admin creates and manages ADMIN accounts")
public class AdminUserController {

    private final AdminUserService service;

    public AdminUserController(AdminUserService service) {
        this.service = service;
    }

    @PostMapping(path = "/invite", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Invite a new ADMIN",
            description = """
                    Creates an ADMIN account with the given email (as both
                    loginId and email), generates a temporary password, sends
                    it by email, and assigns the given scope. The new admin
                    must change their password on first login within 72 hours.
                    """
    )
    @ApiResponse(responseCode = "201", description = "Admin created, invitation emailed")
    @ApiResponse(responseCode = "400", description = "Validation error")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN")
    @ApiResponse(responseCode = "409", description = "Email already exists")
    public AdminInviteResponse invite(@Valid @RequestBody AdminInviteRequest request,
                                      HttpServletRequest httpRequest) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        String correlationId = httpRequest.getHeader("X-Correlation-Id");
        return service.invite(request, caller.userId(), correlationId);
    }

    @GetMapping
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "List all ADMIN accounts")
    public List<AdminUserResponse> list() {
        return service.listAdmins();
    }

    @GetMapping(path = "/{userId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Get one ADMIN account by ID")
    public AdminUserResponse get(@PathVariable UUID userId) {
        return service.getAdmin(userId);
    }

    @PatchMapping(path = "/{userId}", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Update an ADMIN account",
            description = """
                    Change email, add a scope assignment, or revoke a scope
                    assignment. At least one field must be present. Changing
                    email requires re-verification.
                    """
    )
    public AdminUserResponse update(@PathVariable UUID userId,
                                    @Valid @RequestBody AdminUpdateRequest request,
                                    HttpServletRequest httpRequest) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        String correlationId = httpRequest.getHeader("X-Correlation-Id");
        return service.updateAdmin(userId, request, caller.userId(), correlationId);
    }

    @DeleteMapping(path = "/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Suspend an ADMIN account",
            description = """
                    Soft delete: sets status to SUSPENDED. The account can
                    be reactivated with POST /admin/users/{userId}/reactivate.
                    Active sessions are invalidated when suspended.
                    """
    )
    public void suspend(@PathVariable UUID userId, HttpServletRequest httpRequest) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        String correlationId = httpRequest.getHeader("X-Correlation-Id");
        service.suspendAdmin(userId, caller.userId(), correlationId);
    }

    @PostMapping(path = "/{userId}/reactivate")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "Reactivate a suspended ADMIN account")
    public void reactivate(@PathVariable UUID userId, HttpServletRequest httpRequest) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        String correlationId = httpRequest.getHeader("X-Correlation-Id");
        service.reactivateAdmin(userId, caller.userId(), correlationId);
    }
}