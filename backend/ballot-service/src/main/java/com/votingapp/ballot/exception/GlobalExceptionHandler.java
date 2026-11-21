package com.votingapp.ballot.exception;

import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.geo.GeoPassRequiredException;
import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.service.VoteCastingService;
import com.votingapp.common.dto.ApiErrorResponse;
import io.swagger.v3.oas.annotations.Hidden;
import jakarta.servlet.http.HttpServletRequest;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.HttpMediaTypeNotSupportedException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.MissingServletRequestParameterException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.HashMap;
import java.util.Map;

/**
 * Central error handling for ballot-service.
 *
 * Includes the ResponseStatusException handler (Batch 5.4 lesson): without
 * it, the catch-all Exception handler would mask 4xx statuses from
 * controllers that throw ResponseStatusException.
 */
@Hidden
@RestControllerAdvice
public class GlobalExceptionHandler {

    private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

    @Hidden
    @ExceptionHandler(IllegalArgumentException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalArgument(IllegalArgumentException ex,
                                                                  HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Invalid request", ex.getMessage(), req, Map.of());
    }

    @Hidden
    @ExceptionHandler(IllegalStateException.class)
    public ResponseEntity<ApiErrorResponse> handleIllegalState(IllegalStateException ex,
                                                               HttpServletRequest req) {
        log.warn("Illegal state: {}", ex.getMessage());
        return build(HttpStatus.CONFLICT, "Conflict", ex.getMessage(), req, Map.of());
    }

    @Hidden
    @ExceptionHandler(AccessDeniedException.class)
    public ResponseEntity<ApiErrorResponse> handleAccessDenied(AccessDeniedException ex,
                                                               HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Forbidden",
                "You do not have permission to perform this operation", req, Map.of());
    }

    @Hidden
    @ExceptionHandler(ResponseStatusException.class)
    public ResponseEntity<ApiErrorResponse> handleResponseStatus(ResponseStatusException ex,
                                                                 HttpServletRequest req) {
        HttpStatus status = HttpStatus.valueOf(ex.getStatusCode().value());
        String title = status.getReasonPhrase();
        String detail = ex.getReason() != null ? ex.getReason() : title;
        return build(status, title, detail, req, Map.of());
    }

    @Hidden
    @ExceptionHandler(GeoPassRequiredException.class)
    public ResponseEntity<ApiErrorResponse> handleGeoPass(GeoPassRequiredException ex, HttpServletRequest req) {
        // errors.code tells the app which step to redo: GEO_PASS_REQUIRED / _INVALID / _EXPIRED
        return build(HttpStatus.FORBIDDEN, "Location check required", ex.getMessage(), req,
                Map.of("code", ex.code()));
    }

    @Hidden
    @ExceptionHandler(VoterServiceClient.VoterServiceUnavailableException.class)
    public ResponseEntity<ApiErrorResponse> handleVoterUnavailable(
            VoterServiceClient.VoterServiceUnavailableException ex,
            HttpServletRequest req) {
        log.warn("voter-service unavailable: {}", ex.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable",
                "voter-service is temporarily unavailable. Try again shortly.",
                req, Map.of());
    }

    @Hidden
    @ExceptionHandler(ElectionServiceClient.ElectionServiceUnavailableException.class)
    public ResponseEntity<ApiErrorResponse> handleElectionUnavailable(
            ElectionServiceClient.ElectionServiceUnavailableException ex,
            HttpServletRequest req) {
        log.warn("election-service unavailable: {}", ex.getMessage());
        return build(HttpStatus.SERVICE_UNAVAILABLE, "Service unavailable",
                "election-service is temporarily unavailable. Try again shortly.",
                req, Map.of());
    }

    @Hidden
    @ExceptionHandler(VoteCastingService.AlreadyVotedException.class)
    public ResponseEntity<ApiErrorResponse> handleAlreadyVoted(
            VoteCastingService.AlreadyVotedException ex,
            HttpServletRequest req) {
        return build(HttpStatus.CONFLICT, "Already voted", ex.getMessage(), req, Map.of());
    }

    @Hidden
    @ExceptionHandler(VoteCastingService.NotEligibleException.class)
    public ResponseEntity<ApiErrorResponse> handleNotEligible(
            VoteCastingService.NotEligibleException ex,
            HttpServletRequest req) {
        return build(HttpStatus.FORBIDDEN, "Not eligible", ex.getMessage(), req, Map.of());
    }

    @Hidden
    @ExceptionHandler(MethodArgumentNotValidException.class)
    public ResponseEntity<ApiErrorResponse> handleValidation(MethodArgumentNotValidException ex,
                                                             HttpServletRequest req) {
        Map<String, String> errors = new HashMap<>();
        ex.getBindingResult().getFieldErrors().forEach(fe ->
                errors.put(fe.getField(), fe.getDefaultMessage()));
        return build(HttpStatus.BAD_REQUEST, "Validation failed",
                "One or more fields are invalid", req, errors);
    }

    @Hidden
    @ExceptionHandler(MissingServletRequestParameterException.class)
    public ResponseEntity<ApiErrorResponse> handleMissingParam(MissingServletRequestParameterException ex,
                                                               HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Missing parameter",
                "Required parameter '" + ex.getParameterName() + "' is missing", req, Map.of());
    }

    @Hidden
    @ExceptionHandler(HttpMessageNotReadableException.class)
    public ResponseEntity<ApiErrorResponse> handleUnreadable(HttpMessageNotReadableException ex,
                                                             HttpServletRequest req) {
        return build(HttpStatus.BAD_REQUEST, "Malformed request body",
                "The request body could not be parsed as JSON matching the expected schema",
                req, Map.of());
    }

    @Hidden
    @ExceptionHandler(HttpMediaTypeNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleUnsupported(HttpMediaTypeNotSupportedException ex,
                                                              HttpServletRequest req) {
        return build(HttpStatus.UNSUPPORTED_MEDIA_TYPE, "Unsupported media type",
                "The request Content-Type is not accepted. Use application/json.", req, Map.of());
    }

    @Hidden
    @ExceptionHandler(HttpRequestMethodNotSupportedException.class)
    public ResponseEntity<ApiErrorResponse> handleMethod(HttpRequestMethodNotSupportedException ex,
                                                         HttpServletRequest req) {
        return build(HttpStatus.METHOD_NOT_ALLOWED, "Method not allowed",
                "This HTTP method is not supported by the requested endpoint", req, Map.of());
    }

    @Hidden
    @ExceptionHandler(Exception.class)
    public ResponseEntity<ApiErrorResponse> handleGeneric(Exception ex,
                                                          HttpServletRequest req) {
        String correlationId = req.getHeader("X-Correlation-Id");
        log.error("Unhandled exception correlationId={} path={}",
                correlationId, req.getRequestURI(), ex);
        return build(HttpStatus.INTERNAL_SERVER_ERROR, "Internal error",
                "An unexpected error occurred", req, Map.of());
    }

    private ResponseEntity<ApiErrorResponse> build(HttpStatus status,
                                                   String title,
                                                   String detail,
                                                   HttpServletRequest req,
                                                   Map<String, String> errors) {
        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank", title, status.value(), detail, req.getRequestURI(),
                Instant.now(), req.getHeader("X-Correlation-Id"), errors);
        return ResponseEntity.status(status).body(body);
    }
}