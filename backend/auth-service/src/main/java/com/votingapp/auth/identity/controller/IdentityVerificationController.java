package com.votingapp.auth.identity.controller;

import com.votingapp.auth.identity.dto.IdentityVerificationRequest;
import com.votingapp.auth.identity.dto.IdentityVerificationResponse;
import com.votingapp.auth.identity.service.IdentityVerificationService;
import com.votingapp.auth.internal.InternalServiceTokenValidator;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(path = "/identity", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Identity Verification (internal)", description = "Internal cross-check endpoint")
public class IdentityVerificationController {

    private final IdentityVerificationService service;
    private final InternalServiceTokenValidator tokenValidator;

    public IdentityVerificationController(IdentityVerificationService service,
                                          InternalServiceTokenValidator tokenValidator) {
        this.service = service;
        this.tokenValidator = tokenValidator;
    }

    @PostMapping(path = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(summary = "Internal identity cross-check")
    public IdentityVerificationResponse verify(@Valid @RequestBody IdentityVerificationRequest request,
                                               HttpServletRequest httpRequest) {
        if (!tokenValidator.isValid(httpRequest)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Invalid service token");
        }
        return service.verify(request);
    }
}