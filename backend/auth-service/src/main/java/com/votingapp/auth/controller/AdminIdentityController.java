package com.votingapp.auth.controller;

import com.votingapp.auth.identity.dto.AdminIdentityPage;
import com.votingapp.auth.identity.dto.AdminIdentityResponse;
import com.votingapp.auth.identity.dto.AdminIdentityReviewRequest;
import com.votingapp.auth.identity.dto.IdentityEmailResendResponse;
import com.votingapp.auth.identity.service.AdminIdentityService;
import com.votingapp.auth.security.AuthenticationPrincipal;
import com.votingapp.auth.security.RequestContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

/**
 * Support desk access to registered identities.
 *
 * NOTE: there is no SUPPORT role in the JWT today; support staff are ADMIN
 * accounts. These endpoints are therefore open to ADMIN and SUPER_ADMIN.
 * Add a dedicated role later and narrow @PreAuthorize here.
 */
@RestController
@RequestMapping(path = "/admin/identities", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Admin Identities", description = "Support desk view of registered identities")
@PreAuthorize("hasAnyRole('ADMIN','SUPER_ADMIN')")
public class AdminIdentityController {

    private final AdminIdentityService service;

    public AdminIdentityController(AdminIdentityService service) {
        this.service = service;
    }

    @GetMapping
    @Operation(summary = "List registered identities (filter by status, search name/email/AIN)")
    public AdminIdentityPage list(@RequestParam(required = false) String status,
                                  @RequestParam(required = false) String search,
                                  @RequestParam(defaultValue = "0") int page,
                                  @RequestParam(defaultValue = "25") int size) {
        return service.list(status, search, page, size);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get one identity")
    public AdminIdentityResponse get(@PathVariable UUID id) {
        return service.get(id);
    }

    @PostMapping(path = "/{id}/review", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Flag as duplicate, revoke, or restore an identity")
    public AdminIdentityResponse review(@PathVariable UUID id,
                                        @Valid @RequestBody AdminIdentityReviewRequest request) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        return service.review(id, request, caller.userId());
    }

    @PostMapping("/{id}/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Resend the email OTP on the registrant's behalf")
    public IdentityEmailResendResponse resend(@PathVariable UUID id, HttpServletRequest request) {
        return service.resendVerification(id, request.getHeader("X-Correlation-Id"));
    }
}
