package com.votingapp.identity.exception;

import com.votingapp.common.dto.ApiErrorResponse;
import com.votingapp.identity.service.exception.*;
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
import org.springframework.web.servlet.NoHandlerFoundException;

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
 *   - Client errors (4xx) must not be mapped to 500. Every common Spring MVC
 *     exception that represents a client error has its own handler so it does
 *     not fall through to the catch-all.
 */
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

//    @ExceptionHandler(IllegalArgumentException.class)
//    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(
//            IllegalArgumentException ex, HttpServletRequest req) {
//        log.info("Domain validation error: {} path={}",
//                ex.getMessage(), req.getRequestURI());
//        return build(HttpStatus.BAD_REQUEST, "Invalid request",
//                "The request is invalid", req, Map.of());
//    }


    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(
            IllegalArgumentException ex, HttpServletRequest req) {
        log.info("Domain validation error: {} path={}",
                ex.getMessage(), req.getRequestURI());
        return build(HttpStatus.BAD_REQUEST, "Invalid request",
                ex.getMessage(), req, Map.of());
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

    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadableMessage(HttpMessageNotReadableException ex,
                                                                    HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST,
                "Malformed request body",
                "The request body could not be parsed as JSON matching the expected schema",
                req,
                Map.of());
    }

    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupportedMediaType(HttpMediaTypeNotSupportedException ex,
                                                                       HttpServletRequest req) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE,
                "Unsupported media type",
                "The request Content-Type is not accepted by this endpoint. Use application/json.",
                req,
                Map.of());
    }

    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethodNotSupported(HttpRequestMethodNotSupportedException ex,
                                                                     HttpServletRequest req) {
        return build(HttpStatus.METHOD_NOT_ALLOWED,
                "Method not allowed",
                "This HTTP method is not supported by the requested endpoint",
                req,
                Map.of());
    }

    @ExceptionHandler(NoHandlerFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleNoHandlerFound(NoHandlerFoundException ex,
                                                                 HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND,
                "Not found",
                "No endpoint matches the requested path",
                req,
                Map.of());
    }

    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex, HttpServletRequest req) {
        String correlationId = req.getHeader("X-Correlation-Id");
        log.error("Unhandled exception correlationId={} path={}", correlationId, req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR,
                "Internal error",
                "An unexpected error occurred",
                req,
                Map.of());
    }

    @ExceptionHandler(IdentityNotFoundException.class)
    public ResponseEntity<ApiErrorResponse> handleIdentityNotFound(
            IdentityNotFoundException ex, HttpServletRequest req) {
        return build(HttpStatus.NOT_FOUND, "Identity not found",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(IdentityNotPendingException.class)
    public ResponseEntity<ApiErrorResponse> handleNotPending(
            IdentityNotPendingException ex, HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Not pending verification",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(OtpExpiredException.class)
    public ResponseEntity<ApiErrorResponse> handleOtpExpired(
            OtpExpiredException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Verification code expired",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(OtpInvalidException.class)
    public ResponseEntity<ApiErrorResponse> handleOtpInvalid(
            OtpInvalidException ex, HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Verification code incorrect",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(OtpAttemptsExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleOtpAttemptsExceeded(
            OtpAttemptsExceededException ex, HttpServletRequest req) {
        return build(HttpStatus.TOO_MANY_REQUESTS, "Too many attempts",
                ex.getMessage(), req, Map.of());
    }

    @ExceptionHandler(ResendRateLimitExceededException.class)
    public ResponseEntity<ApiErrorResponse> handleResendRateLimit(
            ResendRateLimitExceededException ex, HttpServletRequest req) {
        return build(HttpStatus.TOO_MANY_REQUESTS, "Resend rate limit exceeded",
                ex.getMessage(), req, Map.of());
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