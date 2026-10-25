package com.votingapp.gateway.security;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.dto.ApiErrorResponse;
import org.springframework.core.io.buffer.DataBuffer;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.server.reactive.ServerHttpResponse;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Instant;
import java.util.Map;

/**
 * Writes a JSON error response with the same shape as the downstream
 * services' GlobalExceptionHandler. This ensures clients see consistent
 * error bodies regardless of whether the error came from the gateway or
 * a downstream service.
 */
@Component
public class ErrorResponseWriter {

    private final ObjectMapper objectMapper;

    public ErrorResponseWriter(ObjectMapper objectMapper) {
        this.objectMapper = objectMapper;
    }

    public Mono<Void> write(ServerWebExchange exchange, HttpStatus status,
                            String title, String detail) {
        ServerHttpResponse response = exchange.getResponse();
        response.setStatusCode(status);
        response.getHeaders().setContentType(MediaType.APPLICATION_JSON);

        ApiErrorResponse body = new ApiErrorResponse(
                "about:blank",
                title,
                status.value(),
                detail,
                exchange.getRequest().getPath().value(),
                Instant.now(),
                exchange.getRequest().getHeaders().getFirst("X-Correlation-Id"),
                Map.of()
        );

        try {
            byte[] bytes = objectMapper.writeValueAsBytes(body);
            DataBuffer buffer = response.bufferFactory().wrap(bytes);
            return response.writeWith(Mono.just(buffer));
        } catch (Exception e) {
            return response.setComplete();
        }
    }
}