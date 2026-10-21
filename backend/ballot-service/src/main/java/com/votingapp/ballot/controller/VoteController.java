package com.votingapp.ballot.controller;

import com.votingapp.ballot.dto.VoteCastRequest;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping(path = "/votes", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Votes", description = "Cast a vote")
public class VoteController {

    private final VoteCastingService service;

    public VoteController(VoteCastingService service) {
        this.service = service;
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
    @ApiResponse(responseCode = "409", description = "Already voted for this office")
    @ApiResponse(responseCode = "400", description = "Not eligible for this office")
    public VoteCastResponse cast(@Valid @RequestBody VoteCastRequest request) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        VoteCastingService.VoteCastResult result = service.castVote(
                caller.userId(),
                request.electionCycleId(),
                request.officeId(),
                request.candidateId(),
                request.clientIdempotencyKey()
        );
        return new VoteCastResponse(
                result.ballotToken(),
                result.castAt(),
                "Vote recorded. Your ballot token is your receipt."
        );
    }
}