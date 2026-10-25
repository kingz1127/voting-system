package com.votingapp.gateway.security;

import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.http.server.reactive.ServerHttpRequest;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.util.List;

/**
 * Strips any X-User-* headers supplied by the client BEFORE any other
 * gateway filter runs.
 *
 * The downstream services trust these headers (Batch 4 onwards). If a client
 * could send them, it could impersonate any user. This filter removes them
 * from the incoming request. The JWT filter later injects fresh values from
 * the validated JWT.
 *
 * Runs at order 0 — before every other filter.
 */
@Component
public class HeaderStrippingFilter implements GlobalFilter, Ordered {

    private static final List<String> HEADERS_TO_STRIP = List.of(
            "X-User-Id",
            "X-User-Role",
            "X-User-Scope",
            "X-Internal-User",
            "X-Authenticated-User"
    );

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        ServerHttpRequest mutatedRequest = exchange.getRequest().mutate()
                .headers(headers -> {
                    for (String h : HEADERS_TO_STRIP) {
                        headers.remove(h);
                    }
                })
                .build();
        return chain.filter(exchange.mutate().request(mutatedRequest).build());
    }

    @Override
    public int getOrder() {
        return 0;
    }
}