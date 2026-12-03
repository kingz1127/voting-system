package com.votingapp.gateway.ratelimit;

import com.votingapp.gateway.security.ErrorResponseWriter;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.cloud.gateway.filter.GlobalFilter;
import org.springframework.core.Ordered;
import org.springframework.data.redis.core.ReactiveStringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ServerWebExchange;
import reactor.core.publisher.Mono;

import java.time.Duration;
import java.util.List;

/**
 * Redis-backed rate limiting using a simple INCR + EXPIRE counter.
 *
 * Runs AFTER the JWT filter (order 20) so that authenticated requests
 * can be limited by user ID rather than IP. Runs BEFORE routing so that
 * rejected requests never reach downstream services.
 *
 * Bucket algorithm:
 *   - Key format: rate-limit:<dimension>:<value>:<minute-epoch>
 *   - INCR increments the counter for the current minute.
 *   - On first increment, EXPIRE sets the key TTL to 120 seconds
 *     (buffer over the 60-second window).
 *   - If the counter exceeds the limit, respond 429 with Retry-After: 60.
 *
 * This is less precise than a sliding-window or token-bucket algorithm,
 * but it is atomic and correct for the purpose: preventing brute force
 * and abuse.
 */
@Component
public class RateLimitFilter implements GlobalFilter, Ordered {

    private static final Logger log = LoggerFactory.getLogger(RateLimitFilter.class);
    private static final Duration WINDOW = Duration.ofSeconds(120);

    private static final List<String> LOGIN_PATHS = List.of(
            "/auth/login",
            "/auth/otp/verify",
            "/identity/register",
            "/voters/register"
    );

    private final ReactiveStringRedisTemplate redis;
    private final RateLimitConfig config;
    private final ErrorResponseWriter errorWriter;

    public RateLimitFilter(ReactiveStringRedisTemplate redis,
                           RateLimitConfig config,
                           ErrorResponseWriter errorWriter) {
        this.redis = redis;
        this.config = config;
        this.errorWriter = errorWriter;
    }

    @Override
    public Mono<Void> filter(ServerWebExchange exchange, GatewayFilterChain chain) {
        String path = exchange.getRequest().getPath().value();

        // Skip rate limiting for actuator (used by k8s probes) and Swagger.
        if (path.startsWith("/actuator/")) {
            return chain.filter(exchange);
        }

        String dimension;
        String value;
        int limit;

        // If the JWT filter injected X-User-Id, limit by user.
        String userId = exchange.getRequest().getHeaders().getFirst("X-User-Id");
        if (userId != null) {
            dimension = "user";
            value = userId;
            limit = config.getAuthenticatedPerUserPerMinute();
        } else if (isLoginPath(path)) {
            dimension = "login-ip";
            value = clientIp(exchange);
            limit = config.getLoginPerIpPerMinute();
        } else {
            dimension = "anon-ip";
            value = clientIp(exchange);
            limit = config.getAnonymousPerIpPerMinute();
        }

        long minute = System.currentTimeMillis() / 60_000L;
        String key = "rate-limit:" + dimension + ":" + value + ":" + minute;

        return redis.opsForValue().increment(key)
                .flatMap(count -> {
                    if (count == 1L) {
                        // First request in this window — set TTL
                        return redis.expire(key, WINDOW).thenReturn(count);
                    }
                    return Mono.just(count);
                })
                .flatMap(count -> {
                    if (count > limit) {
                        log.debug("Rate limit exceeded: dimension={} value={} count={} limit={}",
                                dimension, value, count, limit);
                        exchange.getResponse().getHeaders()
                                .add("Retry-After", "60");
                        return errorWriter.write(exchange, HttpStatus.TOO_MANY_REQUESTS,
                                "Too many requests",
                                "Rate limit exceeded. Try again in a minute.");
                    }
                    return chain.filter(exchange);
                })
                .onErrorResume(e -> {
                    // If Redis is unavailable, fail open (allow the request).
                    // Rationale: rate limiting is a protective layer, not a
                    // correctness layer. A Redis outage should not take the
                    // whole system down.
                    log.warn("Rate limiting failed, allowing request: {}", e.getMessage());
                    return chain.filter(exchange);
                });
    }

    private static boolean isLoginPath(String path) {
        return LOGIN_PATHS.contains(path);
    }

    private static String clientIp(ServerWebExchange exchange) {
        // Use the direct remote address. Do NOT trust X-Forwarded-For unless
        // the gateway is behind a known reverse proxy that strips it.
        var remoteAddress = exchange.getRequest().getRemoteAddress();
        if (remoteAddress == null || remoteAddress.getAddress() == null) {
            return "unknown";
        }
        return remoteAddress.getAddress().getHostAddress();
    }

    @Override
    public int getOrder() {
        return 20;
    }
}