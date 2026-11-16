package com.votingapp.auth.identity.controller;

import com.votingapp.auth.identity.dto.IdentityEmailResendResponse;
import com.votingapp.auth.identity.dto.IdentityEmailVerificationRequest;
import com.votingapp.auth.identity.dto.IdentityEmailVerificationResponse;
import com.votingapp.auth.identity.service.EmailVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping(path = "/identity", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Identity Email Verification", description = "Email verification flow")
public class IdentityEmailVerificationController {

    private final EmailVerificationService service;

    public IdentityEmailVerificationController(EmailVerificationService service) {
        this.service = service;
    }

    @PostMapping(path = "/verify-email", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Submit email verification OTP")
    public IdentityEmailVerificationResponse verify(@Valid @RequestBody IdentityEmailVerificationRequest request) {
        return service.verify(request);
    }

    @PostMapping(path = "/{id}/resend-verification")
    @ResponseStatus(HttpStatus.ACCEPTED)
    @Operation(summary = "Resend email verification OTP")
    public IdentityEmailResendResponse resend(@PathVariable UUID id, HttpServletRequest httpRequest) {
        return service.resend(id, httpRequest.getHeader("X-Correlation-Id"));
    }
}