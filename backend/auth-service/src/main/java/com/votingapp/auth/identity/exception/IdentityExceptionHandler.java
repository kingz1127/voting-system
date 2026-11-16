package com.votingapp.auth.identity.exception;

import com.votingapp.common.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.Map;

/**
 * Maps identity-flow exceptions to HTTP statuses. Highest precedence so the
 * generic Exception handler in GlobalExceptionHandler never swallows them.
 */
@RestControllerAdvice
@Order(Ordered.HIGHEST_PRECEDENCE)
public class IdentityExceptionHandler {

    @ExceptionHandler(IdentityNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> notFound(IdentityNotFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Identity not found", ex.getMessage(), req);
    }

    @ExceptionHandler(IdentityNotPendingException.class)
    public ResponseEntity<ApiErrorResponse> notPending(IdentityNotPendingException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Not pending verification", ex.getMessage(), req);
    }

    @ExceptionHandler(OtpExpiredException.class)
    public ResponseEntity<ApiErrorResponse> expired(OtpExpiredException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Verification code expired", ex.getMessage(), req);
    }

    @ExceptionHandler(OtpInvalidException.class)
    public ResponseEntity<ApiErrorResponse> invalid(OtpInvalidException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Verification code incorrect", ex.getMessage(), req);
    }

    @ExceptionHandler(OtpAttemptsExceededException.class)
    public ResponseEntity<ApiErrorResponse> attempts(OtpAttemptsExceededException ex, HttpServletRequest req) {
        return build(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts", ex.getMessage(), req);
    }

    @ExceptionHandler(ResendRateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> resendLimit(ResendRateLimitExceededException ex, HttpServletRequest req) {
        return build(HttpStatus.TOO_MANY_REQUESTS, "Resend rate limit exceeded", ex.getMessage(), req);
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status, String title, String detail, HttpServletRequest req) {
        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank", title, status.value(), detail, req.getRequestURI(),
                Instant.now(), req.getHeader("X-Correlation-Id"), Map.of());
        return ResponseEntity.status(status).body(body);
    }
}
