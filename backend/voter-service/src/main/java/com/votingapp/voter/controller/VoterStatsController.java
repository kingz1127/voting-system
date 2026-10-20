package com.votingapp.voter.controller;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.dto.TurnoutStatsResponse;
import com.votingapp.voter.service.TurnoutAggregationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/voters", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Voter Statistics", description = "Aggregate turnout statistics")
public class VoterStatsController {

    private final TurnoutAggregationService service;

    public VoterStatsController(TurnoutAggregationService service) {
        this.service = service;
    }

    @GetMapping("/stats")
    @Operation(
            summary = "Turnout statistics by state (optionally narrowed by LGA)",
            description = """
                    Public aggregate statistics. Any authenticated user can call
                    this. Per-ADMIN scope enforcement is deferred to Batch 9;
                    until then, all authenticated users see the same aggregates.
                    votedCount is 0 until Batch 6, when the vote-casting path
                    and VoterBallotStatus are added.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Turnout stats")
    public TurnoutStatsResponse stats(
            @RequestParam NigerianState state,
            @RequestParam(required = false) String lga) {
        TurnoutAggregationService.TurnoutStats stats = service.getStats(state, lga);
        return new TurnoutStatsResponse(
                stats.state(),
                stats.lga(),
                stats.registeredCount(),
                stats.approvedCount(),
                stats.votedCount()
        );
    }
}