package com.votingapp.auth.controller.internal;

import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import io.swagger.v3.oas.annotations.Hidden;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.Map;
import java.util.UUID;

/**
 * Internal service-to-service endpoints for account state checks.
 * These are called by voter-service (and other services) via X-Service-Token.
 * Not exposed to end users.
 */
@Hidden
@Tag(name = "Internal Accounts", description = "Service-to-service account state checks")
@RestController
@RequestMapping(path = "/internal/accounts", produces = MediaType.APPLICATION_JSON_VALUE)
public class InternalAccountController {

    private final UserAccountRepository accounts;

    public InternalAccountController(UserAccountRepository accounts) {
        this.accounts = accounts;
    }

    @GetMapping("/{userId}/revoked")
    public ResponseEntity<Map<String, Boolean>> isRevoked(@PathVariable UUID userId) {
        boolean revoked = accounts.findById(userId)
                .map(UserAccount::getStatus)
                .map(status -> status == UserAccount.AccountStatus.REVOKED)
                .orElse(false);
        return ResponseEntity.ok(Map.of("revoked", revoked));
    }
}
