package com.votingapp.auth.controller;

import com.votingapp.auth.dto.ChangePasswordRequest;
import com.votingapp.auth.security.AuthenticationPrincipal;
import com.votingapp.auth.security.RequestContext;
import com.votingapp.auth.security.JwtService;
import com.votingapp.auth.entity.UserAccount;
import com.votingapp.auth.repository.UserAccountRepository;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping(path = "/auth/change-password", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Password Change",
        description = "Change password. Required on first login for invited admins.")
public class ChangePasswordController {

    private static final Logger log = LoggerFactory.getLogger(ChangePasswordController.class);

    private final UserAccountRepository users;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public ChangePasswordController(UserAccountRepository users,
                                    PasswordEncoder passwordEncoder,
                                    Clock clock) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Change the current user's password",
            description = """
                    Requires authentication. The current password must match.
                    On success, sets first_login_completed = true. If the
                    caller was in first-login state, the gateway will now
                    allow them to use the rest of the app.

                    Note: this endpoint does NOT issue new tokens. The caller
                    keeps their existing session. To force a token refresh,
                    call /auth/refresh afterwards.
                    """
    )
    @ApiResponse(responseCode = "204", description = "Password changed")
    @ApiResponse(responseCode = "400", description = "Current password does not match")
    @Transactional
    public void change(@Valid @RequestBody ChangePasswordRequest request) {
        AuthenticationPrincipal principal = RequestContext.requirePrincipal();

        UserAccount user = users.findById(principal.userId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.UNAUTHORIZED, "User no longer exists"));

        if (!passwordEncoder.matches(request.currentPassword(), user.getPasswordHash())) {
            log.warn("Password change rejected: userId={} reason=current-password-mismatch",
                    user.getId());
            throw new ResponseStatusException(
                    HttpStatus.BAD_REQUEST, "Current password is incorrect");
        }

        Instant now = Instant.now(clock);
        user.setPasswordHash(passwordEncoder.encode(request.newPassword()), now);
        user.setFirstLoginCompleted(true, now);

        // If the account was PENDING_VERIFICATION, activate it now.
        if (user.getStatus() == UserAccount.AccountStatus.PENDING_VERIFICATION) {
            user.setStatus(UserAccount.AccountStatus.ACTIVE, now);
        }

        users.saveAndFlush(user);

        log.info("Password changed: userId={}", user.getId());
    }
}