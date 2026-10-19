package com.votingapp.auth.controller;

import com.votingapp.auth.dto.AdminAssignRequest;
import com.votingapp.auth.dto.AdminAssignmentResponse;
import com.votingapp.auth.entity.AdminAssignment;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.security.AuthenticationPrincipal;
import com.votingapp.auth.security.RequestContext;
import com.votingapp.auth.service.AdminAssignmentService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/admin/assignments", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Admin Assignment", description = "Super Admin assigns scopes to Admins")
public class AdminAssignmentController {

    private final AdminAssignmentService service;

    public AdminAssignmentController(AdminAssignmentService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Assign a scope to an Admin",
            description = "Only SUPER_ADMIN can call this. Idempotent against duplicate active scopes."
    )
    @ApiResponse(responseCode = "201", description = "Assignment created")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN")
    @ApiResponse(responseCode = "409", description = "Admin already has this scope")
    public AdminAssignmentResponse assign(@Valid @RequestBody AdminAssignRequest request) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        // The service needs the caller's login id to record who assigned.
        // We look it up via the loginId of the caller's user id. Simpler:
        // assume the caller's loginId equals the JWT subject? No, subject is
        // the user id. We need to fetch the caller's loginId.
        // Cleanest: add a lookup here, or change the service to accept the
        // assigner's userId and fetch internally. We do the latter by
        // delegating to the service with the caller's userId, and the
        // service resolves the loginId from the UserAccountRepository.
        //
        // For now, the AdminAssignmentService.assignAdmin takes loginIds.
        // We resolve the caller's loginId here.
        throw new UnsupportedOperationException(
                "TODO: resolve caller loginId or refactor service signature");
    }

    @GetMapping(path = "/{adminId}")
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(summary = "List active assignments for an admin")
    @ApiResponse(responseCode = "200", description = "List of active assignments")
    public List<AdminAssignmentResponse> list(@PathVariable UUID adminId) {
        return service.listActiveAssignments(adminId).stream()
                .map(this::toResponse)
                .toList();
    }

    @DeleteMapping(path = "/{assignmentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @PreAuthorize("hasRole('SUPER_ADMIN') or hasRole('ADMIN')")
    @Operation(summary = "Revoke an assignment")
    @ApiResponse(responseCode = "204", description = "Assignment revoked")
    public void revoke(@PathVariable UUID assignmentId) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        throw new UnsupportedOperationException(
                "TODO: resolve caller loginId or refactor service signature");
    }

    private AdminAssignmentResponse toResponse(AdminAssignment a) {
        UserAccount admin = a.getAdmin();
        UserAccount assigner = a.getAssignedBy();
        return new AdminAssignmentResponse(
                a.getId(),
                admin.getId(),
                admin.getLoginId(),
                a.getScopeType(),
                a.getScopeValue(),
                assigner.getId(),
                assigner.getLoginId(),
                a.getAssignedAt(),
                a.getRevokedAt(),
                a.getNotes()
        );
    }
}