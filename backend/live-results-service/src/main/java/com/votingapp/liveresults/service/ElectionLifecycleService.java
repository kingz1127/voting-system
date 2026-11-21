package com.votingapp.liveresults.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.Instant;
import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Applies an election closing to the live results:
 * <ul>
 *   <li>{@link #wipe}: FORCE-close. Snapshots are deleted, a tombstone makes the
 *       REST snapshot answer 410, and a "wiped" message is pushed to every race
 *       topic and to the cycle topic so open apps clear their screens.</li>
 *   <li>{@link #retain}: timed-out close. Snapshots are kept until
 *       closedAt + retention (default 7 days), then Redis expires them.</li>
 * </ul>
 */
@Service
public class ElectionLifecycleService {

    private static final Logger log = LoggerFactory.getLogger(ElectionLifecycleService.class);

    private final StringRedisTemplate redis;
    private final SimpMessagingTemplate messaging;

    @Value("${app.live-results.retention-after-close:P7D}")
    private Duration retentionAfterClose = Duration.ofDays(7);

    public ElectionLifecycleService(StringRedisTemplate redis, SimpMessagingTemplate messaging) {
        this.redis = redis;
        this.messaging = messaging;
    }

    public void wipe(UUID cycleId, String reason) {
        Instant now = Instant.now();
        String indexKey = LiveResultsKeys.officeIndex(cycleId);
        Set<String> offices = redis.opsForSet().members(indexKey);
        int count = 0;
        if (offices != null) {
            for (String officeId : offices) {
                redis.delete(LiveResultsKeys.snapshot(cycleId, officeId));
                messaging.convertAndSend(LiveResultsKeys.raceTopic(cycleId, officeId),
                        wipedPayload(cycleId, officeId, reason, now));
                count++;
            }
        }
        redis.delete(indexKey);
        redis.delete(LiveResultsKeys.closedAt(cycleId));
        // Permanent tombstone (no TTL): late events are ignored and REST answers 410.
        redis.opsForValue().set(LiveResultsKeys.wiped(cycleId), reason == null ? "" : reason);
        messaging.convertAndSend(LiveResultsKeys.cycleTopic(cycleId), wipedPayload(cycleId, null, reason, now));
        log.warn("Live results wiped for force-closed cycle {}: {} race snapshot(s) removed", cycleId, count);
    }

    public void retain(UUID cycleId, Instant closedAt) {
        if (Boolean.TRUE.equals(redis.hasKey(LiveResultsKeys.wiped(cycleId)))) {
            return; // a force-close already won
        }
        Instant closed = closedAt != null ? closedAt : Instant.now();
        Instant end = closed.plus(retentionAfterClose);
        Duration left = Duration.between(Instant.now(), end);

        redis.opsForValue().set(LiveResultsKeys.closedAt(cycleId),
                Long.toString(closed.toEpochMilli()), retentionAfterClose.plusDays(1));

        String indexKey = LiveResultsKeys.officeIndex(cycleId);
        Set<String> offices = redis.opsForSet().members(indexKey);
        if (offices != null) {
            for (String officeId : offices) {
                String key = LiveResultsKeys.snapshot(cycleId, officeId);
                if (left.isNegative() || left.isZero()) {
                    redis.delete(key);
                } else {
                    redis.expire(key, left);
                }
            }
            if (left.isNegative() || left.isZero()) {
                redis.delete(indexKey);
            } else {
                redis.expire(indexKey, left);
            }
        }

        Map<String, Object> msg = new HashMap<>();
        msg.put("electionCycleId", cycleId);
        msg.put("closed", true);
        msg.put("retentionEndsAt", end.toString());
        messaging.convertAndSend(LiveResultsKeys.cycleTopic(cycleId), msg);
        log.info("Live results retained for closed cycle {} until {}", cycleId, end);
    }

    private static Map<String, Object> wipedPayload(UUID cycleId, String officeId, String reason, Instant now) {
        Map<String, Object> p = new HashMap<>();
        p.put("electionCycleId", cycleId);
        if (officeId != null) {
            p.put("officeId", officeId);
        }
        p.put("resultsVisible", false);
        p.put("wiped", true);
        p.put("message", "This election was force-closed. All results have been withdrawn.");
        if (reason != null && !reason.isBlank()) {
            p.put("reason", reason);
        }
        p.put("updatedAt", now.toString());
        return p;
    }
}
