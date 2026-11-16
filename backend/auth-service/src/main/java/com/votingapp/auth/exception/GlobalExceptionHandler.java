package com.votingapp.auth.exception;

import com.votingapp.auth.security.JwtValidationException;
import com.votingapp.auth.service.AuthService;
import com.votingapp.auth.service.DeviceSessionService;
import com.votingapp.common.dto.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

@Hidden
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(AuthService.AuthFailedException.class)
    public ResponseEntity<ApiErrorResponse> handleAuthFailed(AuthService.AuthFailedException ex, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, "Unauthorized", "Invalid credentials, or your session has expired.", req, Map.of());
    }

    @ExceptionHandler(AuthService.AccountNotActiveException.class)
    public ResponseEntity<ApiErrorResponse> handleAccountNotActive(AuthService.AccountNotActiveException ex, HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Account not active", ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(AuthService.AccountLockedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccountLocked(AuthService.AccountLockedException ex, HttpServletRequest req) {
        return build(HttpStatus.LOCKED, "Account locked", ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(AuthService.InvalidRefreshTokenException.class)
    public ResponseEntity<ApiErrorResponse> handleInvalidRefresh(AuthService.InvalidRefreshTokenException ex, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, "Unauthorized", "Invalid refresh token or session", req, Map.of());
    }

    @ExceptionHandler(DeviceSessionService.ActiveSessionExistsException.class)
    public ResponseEntity<ApiErrorResponse> handleActiveSession(DeviceSessionService.ActiveSessionExistsException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Concurrent session", "Another session is active on this account.", req, Map.of());
    }

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Invalid request", ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(JwtValidationException.class)
    public ResponseEntity<ApiErrorResponse> handleJwt(JwtValidationException ex, HttpServletRequest req) {
        return build(HttpStatus.UNAUTHORIZED, "Unauthorized", "Authentication failed", req, Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex, HttpServletRequest req) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                errors.put(fe.getField(), fe.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, "Validation failed",
                "One or more fields are invalid", req, errors);
    }

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Malformed request body",
                "The request body could not be parsed as JSON matching the expected schema", req, Map.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupported(HttpMediaTypeNotSupportedException ex, HttpServletRequest req) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type",
                "The request Content-Type is not accepted. Use application/json.", req, Map.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethod(HttpRequestMethodNotSupportedException ex, HttpServletRequest req) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed",
                "This HTTP method is not supported by the requested endpoint", req, Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex, HttpServletRequest req) {
        String correlationId = req.getHeader("X-Correlation-Id");
        log.error("Unhandled exception correlationId={} path={}", correlationId, req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error",
                "An unexpected error occurred", req, Map.of());
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String title, String detail,
                                                   HttpServletRequest req, Map<String, String> errors) {
        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank", title, status.value(), detail, req.getRequestURI(),
                Instant.now(), req.getHeader("X-Correlation-Id"), errors);
        return ResponseEntity.status(status).body(body);
    }
}