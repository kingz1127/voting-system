package com.votingapp.tally.controller;

import com.votingapp.tally.entity.TallyEntry;
import com.votingapp.tally.repository.TallyEntryRepository;
import com.votingapp.tally.service.ElectionStatusCache;
import com.votingapp.tally.service.ElectionWipeGuard;
import com.votingapp.tally.service.HashChainService;
import com.votingapp.tally.service.TallyAggregationService;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@RestController
@RequestMapping(path = "/live-results", produces = MediaType.APPLICATION_JSON_VALUE)
public class LiveResultsController {

    private static final String SNAPSHOT_KEY_PREFIX = "live-results:snapshot:";

    private final StringRedisTemplate redis;
    private final TallyAggregationService aggregation;
    private final TallyEntryRepository tallyRepo;
    private final ElectionStatusCache statusCache;
    private final ElectionWipeGuard wipeGuard;
    private final Clock clock;
    private final boolean resultsVisibleBeforeClose;

    public LiveResultsController(
            StringRedisTemplate redis,
            TallyAggregationService aggregation,
            TallyEntryRepository tallyRepo,
            ElectionStatusCache statusCache,
            ElectionWipeGuard wipeGuard,
            Clock clock,
            @Value("${app.live-results.results-visible-before-close:false}")
            boolean resultsVisibleBeforeClose) {
        this.redis = redis;
        this.aggregation = aggregation;
        this.tallyRepo = tallyRepo;
        this.statusCache = statusCache;
        this.wipeGuard = wipeGuard;
        this.clock = clock;
        this.resultsVisibleBeforeClose = resultsVisibleBeforeClose;
    }

    @GetMapping("/{electionCycleId}/{officeId}/snapshot")
    public ResponseEntity<?> snapshot(@PathVariable UUID electionCycleId,
                                      @PathVariable UUID officeId) {
        if (wipeGuard.isWiped(electionCycleId)) {
            throw new ResponseStatusException(HttpStatus.GONE,
                    "This election was force-closed; its votes and tally were withdrawn.");
        }

        boolean visible = statusCache.isClosed(electionCycleId) || resultsVisibleBeforeClose;
        String key = SNAPSHOT_KEY_PREFIX + electionCycleId + ":" + officeId;

        String cached = redis.opsForValue().get(key);
        if (cached != null && (!visible || cached.contains("\"resultsVisible\":true"))) {
            return ResponseEntity.ok()
                    .contentType(MediaType.APPLICATION_JSON)
                    .body(cached);
        }

        if (!visible) {
            return ResponseEntity.ok(Map.of(
                    "electionCycleId", electionCycleId,
                    "officeId", officeId,
                    "updatedAt", Instant.now(clock).toString(),
                    "resultsVisible", false,
                    "message", "Results will be published when the election closes"
            ));
        }

        TallyAggregationService.TallySnapshot tally = aggregation.getTally(electionCycleId, officeId);
        List<Map<String, Object>> candidates = tally.candidates().stream()
                .map(c -> Map.<String, Object>of(
                        "candidateId", c.candidateId(),
                        "count", c.count()
                ))
                .toList();

        String chainHash = tallyRepo
                .findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(electionCycleId, officeId)
                .map(TallyEntry::getCurrentHash)
                .orElse(HashChainService.GENESIS_HASH);

        return ResponseEntity.ok(Map.of(
                "electionCycleId", electionCycleId,
                "officeId", officeId,
                "candidates", candidates,
                "chainHash", chainHash,
                "updatedAt", Instant.now(clock).toString(),
                "resultsVisible", true
        ));
    }
}