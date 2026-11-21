package com.votingapp.auth.exception;

import com.votingapp.auth.service.DeviceSessionService;
import com.votingapp.auth.service.OtpService;
import com.votingapp.auth.service.RateLimitService;
import com.votingapp.auth.service.RecoveryService;
import com.votingapp.common.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import com.votingapp.auth.service.AuthService;
import java.time.Instant;
import java.util.Map;

/**
 * Handlers for exceptions specific to auth-service. General Spring MVC
 * exceptions are handled by GlobalExceptionHandler.
 */
@RestControllerAdvice
public class AuthExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(AuthExceptionHandler.class);

    @ExceptionHandler(DeviceSessionService.ActiveSessionExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleActiveSession(DeviceSessionService.ActiveSessionExistsException ex,
                                                                HttpServletRequest req) {
        java.util.Map<String, String> errors = new java.util.HashMap<>();
        if (ex.getExistingSessionId() != null) {
            errors.put("existingSessionId", ex.getExistingSessionId().toString());
        }
        errors.put("forceAllowed", Boolean.toString(ex.isForceAllowed()));
        String detail;
        if (ex.isForceAllowed()) {
            detail = "Another device is already logged in. Confirm to log out the other device.";
        } else {
            errors.put("retryAfterSeconds", Long.toString(ex.getRetryAfterSeconds()));
            detail = "This account is already signed in on another device. Sign out there first, or try again later.";
        }
        return build(HttpStatus.CONFLICT, "Active session exists", detail, req, errors);
    }

    @ExceptionHandler(OtpService.OtpExpiredException.class)
    public ResponseEntity<ApiErrorResponse> handleOtpExpired(OtpService.OtpExpiredException ex,
                                                             HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "OTP expired", "No active OTP. Request a new one.",
                req, Map.of());
    }

    @ExceptionHandler(OtpService.OtpInvalidException.class)
    public ResponseEntity<ApiErrorResponse> handleOtpInvalid(OtpService.OtpInvalidException ex,
                                                             HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "OTP incorrect", "The submitted OTP is incorrect.",
                req, Map.of());
    }

    @ExceptionHandler(OtpService.OtpAttemptsExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleOtpAttemptsExceeded(OtpService.OtpAttemptsExceededException ex,
                                                                      HttpServletRequest req) {
        return build(HttpStatus.TOO_MANY_REQUESTS, "OTP attempts exceeded",
                "Too many incorrect attempts. Request a new OTP.",
                req, Map.of());
    }

    @ExceptionHandler(RecoveryService.RecoveryNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleRecoveryNotFound(RecoveryService.RecoveryNotFoundException ex,
                                                                   HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Recovery not found",
                "Recovery session does not exist or has expired.", req, Map.of());
    }

    @ExceptionHandler(RecoveryService.RecoveryStageException.class)
    public ResponseEntity<ApiErrorResponse> handleRecoveryStage(RecoveryService.RecoveryStageException ex,
                                                                HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Invalid recovery stage",
                "The recovery is not in the expected stage for this operation.", req, Map.of());
    }

    @ExceptionHandler(RecoveryService.CoolingOffNotElapsedException.class)
    public ResponseEntity<ApiErrorResponse> handleCoolingOff(RecoveryService.CoolingOffNotElapsedException ex,
                                                             HttpServletRequest req) {
        long remainingSeconds = Math.max(0, ex.getRemaining().toSeconds());
        return ResponseEntity.status(HttpStatus.CONFLICT)
                .header("Retry-After", Long.toString(remainingSeconds))
                .body(new ApiErrorResponse(
                        "about:blank", "Cooling-off period active",
                        409,
                        "Recovery cannot be completed until the cooling-off period has elapsed.",
                        req.getRequestURI(), Instant.now(),
                        req.getHeader("X-Correlation-Id"),
                        Map.of("retryAfterSeconds", Long.toString(remainingSeconds))
                ));
    }

    @ExceptionHandler(AuthService.AuthFailedException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthFailed(AuthService.AuthFailedException ex,
                                                             HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, "Authentication failed",
                "Invalid credentials", req, Map.of());
    }

    @ExceptionHandler(AuthService.AccountNotActiveException.class)
    public ResponseEntity<ApiErrorResponse> handleAccountNotActive(AuthService.AccountNotActiveException ex,
                                                                   HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Account not active",
                "This account is not currently active", req, Map.of());
    }

    @ExceptionHandler(AuthService.AccountLockedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccountLocked(AuthService.AccountLockedException ex,
                                                                HttpServletRequest req) {
        long retryAfterSeconds = Math.max(0,
                java.time.Duration.between(Instant.now(), ex.getLockedUntil()).toSeconds());
        return ResponseEntity.status(HttpStatus.LOCKED)
                .header("Retry-After", Long.toString(retryAfterSeconds))
                .body(new ApiErrorResponse(
                        "about:blank",
                        "Account locked",
                        423,
                        "This account is temporarily locked. Try again later.",
                        req.getRequestURI(),
                        Instant.now(),
                        req.getHeader("X-Correlation-Id"),
                        Map.of("retryAfterSeconds", Long.toString(retryAfterSeconds))
                ));
    }

    @ExceptionHandler(AuthService.InvalidRefreshTokenException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidRefresh(AuthService.InvalidRefreshTokenException ex,
                                                                 HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, "Invalid refresh token",
                "The refresh token is invalid or the session has ended. Log in again.",
                req, Map.of());
    }

    @ExceptionHandler(com.votingapp.auth.service.AdminUserService.DuplicateAdminException.class)
    public ResponseEntity<ApiErrorResponse> handleDuplicateAdmin(
            com.votingapp.auth.service.AdminUserService.DuplicateAdminException ex,
            HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Admin already exists",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(com.votingapp.auth.service.AdminUserService.AdminNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleAdminNotFound(
            com.votingapp.auth.service.AdminUserService.AdminNotFoundException ex,
            HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Admin not found",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(com.votingapp.auth.service.AdminUserService.InvalidAdminOperationException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidAdminOperation(
            com.votingapp.auth.service.AdminUserService.InvalidAdminOperationException ex,
            HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Invalid admin operation",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(RateLimitService.RateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleRateLimit(RateLimitService.RateLimitExceededException ex,
                                                            HttpServletRequest req) {
        long retryAfterSeconds = Math.max(0, ex.getRetryAfter().toSeconds());
        return ResponseEntity.status(HttpStatus.TOO_MANY_REQUESTS)
                .header("Retry-After", Long.toString(retryAfterSeconds))
                .body(new ApiErrorResponse(
                        "about:blank", "Rate limit exceeded",
                        429,
                        "Too many requests. Try again later.",
                        req.getRequestURI(), Instant.now(),
                        req.getHeader("X-Correlation-Id"),
                        Map.of("retryAfterSeconds", Long.toString(retryAfterSeconds))
                ));
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(
            org.springframework.security.access.AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(
            org.springframework.security.access.AccessDeniedException ex,
            HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Forbidden",
                "You do not have permission to perform this operation", req, Map.of());
    }

    @org.springframework.web.bind.annotation.ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalState(IllegalStateException ex,
                                                               HttpServletRequest req) {
        String msg = ex.getMessage() == null ? "" : ex.getMessage();
        if (msg.contains("Only SUPER_ADMIN") || msg.contains("SUPER_ADMIN can")
                || msg.contains("Only the original assigner")) {
            return build(HttpStatus.FORBIDDEN, "Forbidden", msg, req, Map.of());
        }
        return build(HttpStatus.CONFLICT, "Conflict", msg, req, Map.of());
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String title, String detail,
                                                   HttpServletRequest req, Map<String, String> errors) {
        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank", title, status.value(), detail, req.getRequestURI(),
                Instant.now(), req.getHeader("X-Correlation-Id"), errors);
        return ResponseEntity.status(status).body(body);
    }
}