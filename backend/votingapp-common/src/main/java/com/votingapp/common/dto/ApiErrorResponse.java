package com.votingapp.common.dto;

import java.time.Instant;
import java.util.Map;

/**
 * Consistent error body returned by every service's @ControllerAdvice.
 *
 * Shape is inspired by RFC 9457 (Problem Details for HTTP APIs) but is not
 * a strict implementation. We omit some RFC fields and add a correlationId
 * for tracing. If strict RFC 9457 conformance is required later, add the
 * media type `application/problem+json` and align field names.
 *
 * Never populate `detail` with stack traces, SQL, or internal hostnames.
 * Never populate `errors` with raw user input.
 */
public record ApiErrorResponse(
        String type,
        String title,
        int status,
        String detail,
        String instance,
        Instant timestamp,
        String correlationId,
        Map<String, String> errors
) {
}