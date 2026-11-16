package com.votingapp.auth.identity.controller;

import com.votingapp.auth.identity.dto.IdentityRegistrationRequest;
import com.votingapp.auth.identity.dto.IdentityRegistrationResponse;
import com.votingapp.auth.identity.service.IdentityRegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping(path = "/identity", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Identity", description = "App Identity Number issuance")
public class IdentityRegistrationController {

    private final IdentityRegistrationService service;

    public IdentityRegistrationController(IdentityRegistrationService service) {
        this.service = service;
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register for an App Identity Number")
    public IdentityRegistrationResponse register(@Valid @RequestBody IdentityRegistrationRequest request,
                                                 HttpServletRequest httpRequest) {
        return service.register(request, httpRequest.getHeader("X-Correlation-Id"));
    }
}