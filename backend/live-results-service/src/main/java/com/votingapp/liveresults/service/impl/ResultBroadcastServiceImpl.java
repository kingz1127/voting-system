package com.votingapp.liveresults.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.liveresults.service.ResultBroadcastService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.util.Map;

@Service
public class ResultBroadcastServiceImpl implements ResultBroadcastService {

    private static final Logger log = LoggerFactory.getLogger(ResultBroadcastServiceImpl.class);
    private static final String SNAPSHOT_KEY_PREFIX = "live-results:snapshot:";

    private final SimpMessagingTemplate messaging;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final boolean resultsVisibleBeforeClose;

    public ResultBroadcastServiceImpl(SimpMessagingTemplate messaging,
                                      StringRedisTemplate redis,
                                      ObjectMapper objectMapper,
                                      @Value("${app.live-results.results-visible-before-close:false}")
                                      boolean resultsVisibleBeforeClose) {
        this.messaging = messaging;
        this.redis = redis;
        this.objectMapper = objectMapper;
        this.resultsVisibleBeforeClose = resultsVisibleBeforeClose;
    }

    @Override
    public void broadcast(TallyUpdatedEvent event) {
        // Decide visibility. If the event says "not publicly visible" and our
        // own policy does not override, send only turnout.
        boolean visible = event.resultsPubliclyVisible() || resultsVisibleBeforeClose;

        Map<String, Object> payload;
        if (visible) {
            payload = Map.of(
                    "electionCycleId", event.electionCycleId(),
                    "officeId", event.officeId(),
                    "candidates", event.candidates(),
                    "chainHash", event.chainHash(),
                    "updatedAt", event.updatedAt().toString(),
                    "resultsVisible", true
            );
        } else {
            payload = Map.of(
                    "electionCycleId", event.electionCycleId(),
                    "officeId", event.officeId(),
                    "updatedAt", event.updatedAt().toString(),
                    "resultsVisible", false,
                    "message", "Results will be published when the election closes"
            );
        }

        // Push to WebSocket subscribers on the topic for this race.
        String topic = "/topic/live-results/" + event.electionCycleId() + "/" + event.officeId();
        messaging.convertAndSend(topic, payload);
        log.debug("Broadcast to {}: resultsVisible={}", topic, visible);

        // Update Redis snapshot for REST fallback.
        String key = SNAPSHOT_KEY_PREFIX + event.electionCycleId() + ":" + event.officeId();
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(payload),
                    Duration.ofHours(24));
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize snapshot for {}: {}", key, e.getMessage());
        }
    }
}