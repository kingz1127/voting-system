package com.votingapp.liveresults.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.votingapp.liveresults.service.ResultBroadcastService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(path = "/live-results", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Live Results", description = "Current aggregate results snapshot")
public class LiveResultsController {

    private static final String KEY_PREFIX = "live-results:snapshot:";

    private final StringRedisTemplate redis;
    private final ObjectMapper objectMapper;

    public LiveResultsController(StringRedisTemplate redis, ObjectMapper objectMapper) {
        this.redis = redis;
        this.objectMapper = objectMapper;
    }

    @GetMapping("/{electionCycleId}/{officeId}/snapshot")
    @Operation(
            summary = "Current aggregate snapshot for an office",
            description = """
                    REST fallback for clients that are not connected via
                    WebSocket. Returns the last broadcast payload for the
                    race, or 404 if no snapshot exists yet.
                    Aggregate counts only. Never exposes individual votes.
                    """
    )
    public ResponseEntity<JsonNode> snapshot(@PathVariable UUID electionCycleId,
                                             @PathVariable UUID officeId) throws Exception {
        String key = KEY_PREFIX + electionCycleId + ":" + officeId;
        String value = redis.opsForValue().get(key);
        if (value == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(objectMapper.readTree(value));
    }
}