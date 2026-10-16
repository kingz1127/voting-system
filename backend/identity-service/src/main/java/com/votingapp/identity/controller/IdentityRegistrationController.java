package com.votingapp.identity.controller;

import com.votingapp.identity.dto.IdentityRegistrationRequest;
import com.votingapp.identity.dto.IdentityRegistrationResponse;
import com.votingapp.identity.service.IdentityRegistrationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.responses.ApiResponses;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/identity", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Identity",
        description = "App Identity Number issuance. Not a Nigerian NIN.")
public class IdentityRegistrationController {

    private final IdentityRegistrationService service;

    public IdentityRegistrationController(IdentityRegistrationService service) {
        this.service = service;
    }

    @PostMapping(path = "/register", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Register for an App Identity Number",
            description = """
                    Issues an App Identity Number to a person. The number is
                    specific to this application and is not a Nigerian National
                    Identification Number. The age gate is enforced server-side.
                    """
    )
    @ApiResponses({
            @ApiResponse(responseCode = "201", description = "Identity issued"),
            @ApiResponse(responseCode = "400", description = "Validation failed or age gate rejected")
    })
    public IdentityRegistrationResponse register(
            @Valid @RequestBody IdentityRegistrationRequest request,
            HttpServletRequest httpRequest) {
        String correlationId = httpRequest.getHeader("X-Correlation-Id");
        return service.register(request, correlationId);
    }
}