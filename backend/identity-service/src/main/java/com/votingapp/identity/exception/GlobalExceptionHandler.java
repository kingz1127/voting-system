package com.votingapp.identity.exception;

import com.votingapp.common.dto.ApiErrorResponse;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Central error handling for the identity service.
 *
 * Rules:
 *   - Never leak stack traces, SQL, or internal hostnames.
 *   - Never echo raw user input in the `detail` field.
 *   - Log unexpected exceptions with a correlation ID for support to trace.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex,
                                                                  HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST,
                "Invalid request",
                ex.getMessage(),
                req,
                Map.of());
    }

    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalState(IllegalStateException ex,
                                                               HttpServletRequest req) {
        log.warn("Illegal state encountered: {}", ex.getMessage());
        return build(HttpStatus.CONFLICT,
                "Conflict",
                "The operation could not be completed in the current state",
                req,
                Map.of());
    }

    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                             HttpServletRequest req) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                errors.put(fe.getField(), fe.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST,
                "Validation failed",
                "One or more fields are invalid",
                req,
                errors);
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex, HttpServletRequest req) {
        // Log with correlation ID but return a generic body.
        String correlationId = req.getHeader("X-Correlation-Id");
        log.error("Unhandled exception correlationId={} path={}", correlationId, req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal error",
                "An unexpected error occurred",
                req,
                Map.of());
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status,
                                                   String title,
                                                   String detail,
                                                   HttpServletRequest req,
                                                   Map<String, String> errors) {
        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank",
                title,
                status.value(),
                detail,
                req.getRequestURI(),
                Instant.now(),
                req.getHeader("X-Correlation-Id"),
                errors
        );
        return ResponseEntity.status(status).body(body);
    }
}