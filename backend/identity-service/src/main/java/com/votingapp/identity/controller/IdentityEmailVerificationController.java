package com.votingapp.identity.controller;

import com.votingapp.identity.dto.IdentityEmailVerificationRequest;
import com.votingapp.identity.dto.IdentityEmailVerificationResponse;
import com.votingapp.identity.dto.IdentityEmailResendResponse;
import com.votingapp.identity.service.EmailVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping(path = "/identity", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Identity Email Verification",
        description = "Confirm the email address associated with an App Identity Number.")
public class IdentityEmailVerificationController {

    private final EmailVerificationService service;

    public IdentityEmailVerificationController(EmailVerificationService service) {
        this.service = service;
    }

    @PostMapping(path = "/verify-email", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(
            summary = "Submit the email verification OTP",
            description = """
                    Verifies the OTP sent to the email address associated with
                    the given App Identity Number. On success, the identity
                    transitions to EMAIL_VERIFIED. Email verification alone
                    does NOT grant voting eligibility.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "200", description = "Email verified"),
            @ApiResponse(responseCode = "400", description = "OTP invalid, expired, or identity not pending"),
            @ApiResponse(responseCode = "429", description = "Too many attempts"),
            @ApiResponse(responseCode = "404", description = "Identity not found")
    })
    public IdentityEmailVerificationResponse verify(
            @Valid @RequestBody IdentityEmailVerificationRequest request) {
        return service.verify(request);
    }

    @PostMapping(path = "/{id}/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(
            summary = "Request a new email verification OTP",
            description = """
                    Sends a fresh OTP if the identity exists and is pending
                    email verification. Always returns 202, even if the
                    identity does not exist, to prevent enumeration.
                    Rate-limited to 3 issues per identity per hour.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "202", description = "Request accepted"),
            @ApiResponse(responseCode = "429", description = "Rate limit exceeded")
    })
    public IdentityEmailResendResponse resend(
            @PathVariable UUID id,
            HttpServletRequest httpRequest) {
        String correlationId = httpRequest.getHeader("X-Correlation-Id");
        return service.resend(id, correlationId);
    }
}