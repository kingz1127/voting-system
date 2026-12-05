package com.votingapp.ballot.controller;

import com.votingapp.ballot.dto.VoteCastRequest;
import com.votingapp.ballot.geo.GeoPassGate;
import com.votingapp.ballot.dto.VoteCastResponse;
import com.votingapp.ballot.security.AuthenticationPrincipal;
import com.votingapp.ballot.security.RequestContext;
import com.votingapp.ballot.service.VoteCastingService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/votes", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Votes", description = "Cast a vote")
public class VoteController {

    private final VoteCastingService service;
    private final GeoPassGate geoGate;

    public VoteController(VoteCastingService service, GeoPassGate geoGate) {
        this.service = service;
        this.geoGate = geoGate;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(
            summary = "Cast a vote for one office in an election cycle",
            description = """
                    The caller must be a verified VOTER eligible for the
                    office. One vote per office per election cycle is
                    enforced by the database.

                    Returns a `ballotToken` that is the voter's receipt.
                    The token is not linked to their identity; it cannot
                    be used to retrieve which candidate they voted for.
                    """
    )
    @ApiResponse(responseCode = "201", description = "Vote cast")
    @ApiResponse(responseCode = "400", description = "No voter profile, invalid input")
    @ApiResponse(responseCode = "403", description = "Location pass missing, invalid or expired (errors.code = GEO_PASS_*) when location checks are enforced")
    @ApiResponse(responseCode = "409", description = "Already voted for this office")
    @ApiResponse(responseCode = "400", description = "Not eligible for this office")
    public VoteCastResponse cast(@Valid @RequestBody VoteCastRequest request,
                                  @RequestHeader(value = "X-Geo-Pass", required = false) String geoPass) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        // Must hold a location pass issued to this voter for this election (no-op while enforcement is off).
        geoGate.require(geoPass, caller.userId(), request.electionCycleId());
        VoteCastingService.VoteCastResult result = service.castVote(
                caller.userId(),
                request.electionCycleId(),
                request.officeId(),
                request.candidateId(),
                request.clientIdempotencyKey(),
                request.facialMatchToken()
        );
        return new VoteCastResponse(
                result.ballotToken(),
                result.castAt(),
                "Vote recorded. Your ballot token is your receipt."
        );
    }
}