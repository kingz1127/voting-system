package com.votingapp.auth.controller;

import com.votingapp.auth.dto.LoginRequest;
import com.votingapp.auth.dto.LoginResponse;
import com.votingapp.auth.dto.LogoutRequest;
import com.votingapp.auth.dto.RefreshRequest;
import com.votingapp.auth.dto.RefreshResponse;
import com.votingapp.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/auth", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Authentication", description = "Login, token refresh, and logout")
public class AuthController {

    private final AuthService authService;

    public AuthController(AuthService authService) {
        this.authService = authService;
    }

    @PostMapping(path = "/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(
            summary = "Log in with loginId and password",
            description = """
                    Returns a short-lived access token, a refresh token, and the
                    session id. Refresh tokens rotate on every refresh call.
                    If another session is active for this account, returns 409
                    unless forceLogout is true.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Authenticated")
    @ApiResponse(responseCode = "400", description = "Validation error")
    @ApiResponse(responseCode = "401", description = "Invalid credentials or account not active")
    @ApiResponse(responseCode = "409", description = "Another session is active (use forceLogout)")
    @ApiResponse(responseCode = "423", description = "Account temporarily locked")
    public LoginResponse login(@Valid @RequestBody LoginRequest request) {
        return authService.login(request);
    }

    @PostMapping(path = "/refresh", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.OK)
    @Operation(
            summary = "Rotate the access token and refresh token",
            description = """
                    Requires sessionId, refreshToken, and deviceId. On success,
                    returns a new access token and a new refresh token. The old
                    refresh token becomes invalid immediately.
                    A hash mismatch revokes the session, forcing re-login.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Tokens rotated")
    @ApiResponse(responseCode = "400", description = "Validation error")
    @ApiResponse(responseCode = "401", description = "Invalid refresh token or session")
    public RefreshResponse refresh(@Valid @RequestBody RefreshRequest request) {
        return authService.refresh(request);
    }

    @PostMapping(path = "/logout", consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(
            summary = "Invalidate the current session",
            description = """
                    Logout is idempotent. If the session already expired or the
                    refresh token is invalid, returns 204 without state change.
                    If the refresh token matches the session, the session is
                    deleted from Redis.
                    """
    )
    @ApiResponse(responseCode = "204", description = "Logged out or already logged out")
    @ApiResponse(responseCode = "400", description = "Validation error")
    public void logout(@Valid @RequestBody LogoutRequest request) {
        authService.logout(request);
    }
}