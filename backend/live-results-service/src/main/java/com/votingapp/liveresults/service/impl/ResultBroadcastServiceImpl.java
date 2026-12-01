package com.votingapp.liveresults.service.impl;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.common.events.TallyUpdatedEvent;
import com.votingapp.liveresults.service.LiveResultsKeys;
import com.votingapp.liveresults.service.ResultBroadcastService;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.UUID;

@Service
public class ResultBroadcastServiceImpl implements ResultBroadcastService {

    private static final Logger log = LoggerFactory.getLogger(ResultBroadcastServiceImpl.class);
    private static final Duration LIVE_TTL = Duration.ofHours(24);

    private final SimpMessagingTemplate messaging;
    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;
    private final boolean resultsVisibleBeforeClose;

    /** How long results stay available after a timed-out (scheduled) close. */
    @Value("${app.live-results.retention-after-close:P7D}")
    private Duration retentionAfterClose = Duration.ofDays(7);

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
        UUID cycleId = event.electionCycleId();

        // A force-closed cycle is withdrawn for good: drop any late event for it.
        if (Boolean.TRUE.equals(redis.hasKey(LiveResultsKeys.wiped(cycleId)))) {
            log.warn("Ignoring tally update for wiped cycle {}", cycleId);
            return;
        }

        // Decide visibility. If the event says "not publicly visible" and our
        // own policy does not override, send only a "hidden" notice.
        boolean visible = event.resultsPubliclyVisible() || resultsVisibleBeforeClose;
        Map<String, Object> payload;
        if (visible) {
            payload = Map.of(
                    "electionCycleId", cycleId,
                    "officeId", event.officeId(),
                    "candidates", event.candidates(),
                    "chainHash", event.chainHash(),
                    "updatedAt", event.updatedAt().toString(),
                    "resultsVisible", true
            );
        } else {
            payload = Map.of(
                    "electionCycleId", cycleId,
                    "officeId", event.officeId(),
                    "updatedAt", event.updatedAt().toString(),
                    "resultsVisible", false,
                    "message", "Results will be published when the election closes"
            );
        }

        String topic = LiveResultsKeys.raceTopic(cycleId, event.officeId());
        messaging.convertAndSend(topic, payload);
        log.debug("Broadcast to {}: resultsVisible={}", topic, visible);

        String key = LiveResultsKeys.snapshot(cycleId, event.officeId());
        Duration ttl = snapshotTtl(cycleId);
        try {
            redis.opsForValue().set(key, objectMapper.writeValueAsString(payload), ttl);
            String indexKey = LiveResultsKeys.officeIndex(cycleId);
            redis.opsForSet().add(indexKey, event.officeId().toString());
            redis.expire(indexKey, ttl);
        } catch (JsonProcessingException e) {
            log.warn("Failed to serialize snapshot for {}: {}", key, e.getMessage());
        }
    }

    /**
     * 24h while the election runs. Once a timed-out close was recorded, a
     * snapshot lives until closedAt + retention (default 7 days).
     */
    private Duration snapshotTtl(UUID cycleId) {
        String closedAtMillis = redis.opsForValue().get(LiveResultsKeys.closedAt(cycleId));
        if (closedAtMillis == null) {
            return LIVE_TTL;
        }
        try {
            Instant end = Instant.ofEpochMilli(Long.parseLong(closedAtMillis)).plus(retentionAfterClose);
            Duration left = Duration.between(Instant.now(), end);
            return left.compareTo(Duration.ofSeconds(1)) < 0 ? Duration.ofSeconds(1) : left;
        } catch (NumberFormatException e) {
            return LIVE_TTL;
        }
    }
}
