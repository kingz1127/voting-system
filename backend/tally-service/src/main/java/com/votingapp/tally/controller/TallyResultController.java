package com.votingapp.tally.controller;

import com.votingapp.tally.dto.TallyChainExportResponse;
import com.votingapp.tally.dto.TallyResponse;
import com.votingapp.tally.service.HashChainExportService;
import com.votingapp.tally.service.TallyAggregationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Instant;
import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/tally", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Tally", description = "Aggregate vote counts and hash-chained history")
public class TallyResultController {

    private final TallyAggregationService aggregation;
    private final HashChainExportService export;
    private final Clock clock;

    public TallyResultController(TallyAggregationService aggregation,
                                 HashChainExportService export,
                                 Clock clock) {
        this.aggregation = aggregation;
        this.export = export;
        this.clock = clock;
    }

    @GetMapping("/{officeId}")
    @Operation(
            summary = "Current aggregate tally for an office",
            description = """
                    Returns the latest vote count per candidate for the given
                    office and election cycle. Results are aggregate only —
                    never exposes individual ballots or voter identities.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Tally")
    public TallyResponse getTally(@PathVariable UUID officeId,
                                  @RequestParam UUID electionCycleId) {
        TallyAggregationService.TallySnapshot snapshot =
                aggregation.getTally(electionCycleId, officeId);
        List<TallyResponse.CandidateTally> candidates = snapshot.candidates().stream()
                .map(c -> new TallyResponse.CandidateTally(c.candidateId(), c.count()))
                .toList();
        return new TallyResponse(
                electionCycleId,
                officeId,
                candidates,
                Instant.now(clock));
    }

    @GetMapping("/{officeId}/export")
    @Operation(
            summary = "Export the hash-chained tally for independent verification",
            description = """
                    Returns the full tamper-evident chain of tally entries.
                    An external verifier can walk the chain, recompute each
                    hash from the documented canonical serialization, and
                    detect any tampering. No voter identity or ballot_token
                    is present in the export.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Chain export")
    public TallyChainExportResponse exportChain(@PathVariable UUID officeId,
                                                @RequestParam UUID electionCycleId) {
        return export.exportChain(electionCycleId, officeId);
    }
}