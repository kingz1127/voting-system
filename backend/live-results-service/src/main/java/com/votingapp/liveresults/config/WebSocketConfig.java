package com.votingapp.liveresults.config;

import org.springframework.context.annotation.Configuration;
import org.springframework.messaging.simp.config.MessageBrokerRegistry;
import org.springframework.web.socket.config.annotation.EnableWebSocketMessageBroker;
import org.springframework.web.socket.config.annotation.StompEndpointRegistry;
import org.springframework.web.socket.config.annotation.WebSocketMessageBrokerConfigurer;

/**
 * STOMP over WebSocket for pushing aggregate results to connected clients.
 *
 * The broker is a simple in-memory broker — enough for a single live-results
 * instance. In a multi-instance deployment, this would need an external
 * broker (ActiveMQ, RabbitMQ, or a Redis-backed broker).
 *
 * Endpoint: `/ws` (SockJS fallback enabled for browser clients).
 * Topic prefix: `/topic/live-results/{electionCycleId}/{officeId}`.
 *
 * WebSocket clients subscribe to a topic for the specific race they want
 * to watch. Each race has its own topic. Aggregate counts only — no
 * individual vote data ever flows through this.
 */
@Configuration
@EnableWebSocketMessageBroker
public class WebSocketConfig implements WebSocketMessageBrokerConfigurer {

    @Override
    public void registerStompEndpoints(StompEndpointRegistry registry) {
        registry.addEndpoint("/ws").setAllowedOriginPatterns("*").withSockJS();
    }

    @Override
    public void configureMessageBroker(MessageBrokerRegistry registry) {
        registry.enableSimpleBroker("/topic");
        registry.setApplicationDestinationPrefixes("/app");
    }
}