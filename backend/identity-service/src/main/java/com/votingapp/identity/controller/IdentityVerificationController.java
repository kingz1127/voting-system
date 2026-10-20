package com.votingapp.identity.controller;

import com.votingapp.identity.dto.IdentityVerificationRequest;
import com.votingapp.identity.dto.IdentityVerificationResponse;
import com.votingapp.identity.service.IdentityVerificationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;

/**
 * INTERNAL endpoint. Called only by voter-service. Never expose publicly.
 *
 * Authentication: shared-secret header check. The service token must match
 * the value configured in `app.internal.service-token` (env: IDENTITY_SERVICE_TOKEN).
 * This is a lightweight service-to-service authentication suitable until
 * mTLS arrives in Batch 9. It is NOT a substitute for mTLS — it provides
 * "anyone with the shared secret" access, not "only service X".
 *
 * The secret must be at least 32 bytes and cryptographically random. In
 * production, it is injected from Kubernetes Secrets. In dev, if the secret
 * is unset, the endpoint refuses all calls (fail-closed) with a clear log
 * line, so that a misconfigured deployment cannot accidentally expose it.
 */
@RestController
@RequestMapping(path = "/identity", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Identity Verification (internal)",
        description = "Internal-only identity cross-check. Never expose publicly.")
public class IdentityVerificationController {

    private final IdentityVerificationService service;
    private final String expectedToken;

    public IdentityVerificationController(
            IdentityVerificationService service,
            @Value("${app.internal.service-token:}") String expectedToken) {
        this.service = service;
        this.expectedToken = expectedToken;
    }

    @PostMapping(path = "/verify", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(
            summary = "Cross-check an App Identity Number against a submitted name + selfie",
            description = """
                    INTERNAL ONLY. Requires the X-Service-Token header matching
                    the configured shared secret. Used by voter-service during
                    voter registration.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Verification decision returned")
    @ApiResponse(responseCode = "401", description = "Missing or invalid X-Service-Token")
    @ApiResponse(responseCode = "403", description = "Endpoint not enabled (token not configured)")
    public IdentityVerificationResponse verify(
            @RequestHeader(value = "X-Service-Token", required = false) String token,
            @Valid @RequestBody IdentityVerificationRequest request) {

        if (expectedToken == null || expectedToken.isBlank()) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN,
                    "Service token not configured; /identity/verify is disabled");
        }
        if (token == null || !constantTimeEquals(token, expectedToken)) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED,
                    "Invalid service token");
        }
        return service.verify(request);
    }

    /**
     * Constant-time string comparison via SHA-256 to avoid timing side channels.
     */
    private static boolean constantTimeEquals(String a, String b) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] ha = md.digest(a.getBytes(StandardCharsets.UTF_8));
            byte[] hb = md.digest(b.getBytes(StandardCharsets.UTF_8));
            return MessageDigest.isEqual(ha, hb);
        } catch (Exception e) {
            return false;
        }
    }
}