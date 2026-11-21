package com.votingapp.liveresults.controller;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.node.ObjectNode;
import com.votingapp.liveresults.service.LiveResultsKeys;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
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
                    REST fallback for clients that are not connected via WebSocket.
                    200: last broadcast payload for the race.
                    404: no snapshot (nothing counted yet, or the retention window
                         after a normal close has ended).
                    410: the election was force-closed and its results were withdrawn.
                    Aggregate counts only. Never exposes individual votes.
                    """
    )
    public ResponseEntity<JsonNode> snapshot(@PathVariable UUID electionCycleId,
                                             @PathVariable UUID officeId) throws Exception {
        String wipedReason = redis.opsForValue().get(LiveResultsKeys.wiped(electionCycleId));
        if (wipedReason != null) {
            ObjectNode gone = objectMapper.createObjectNode();
            gone.put("electionCycleId", electionCycleId.toString());
            gone.put("officeId", officeId.toString());
            gone.put("resultsVisible", false);
            gone.put("wiped", true);
            gone.put("message", "This election was force-closed. All results have been withdrawn.");
            if (!wipedReason.isBlank()) {
                gone.put("reason", wipedReason);
            }
            return ResponseEntity.status(HttpStatus.GONE).body(gone);
        }

        String value = redis.opsForValue().get(LiveResultsKeys.snapshot(electionCycleId, officeId));
        if (value == null) {
            return ResponseEntity.notFound().build();
        }
        return ResponseEntity.ok(objectMapper.readTree(value));
    }
}
