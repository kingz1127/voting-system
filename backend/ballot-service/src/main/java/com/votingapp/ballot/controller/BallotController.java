package com.votingapp.ballot.controller;

import com.votingapp.ballot.dto.BallotResponse;
import com.votingapp.ballot.security.AuthenticationPrincipal;
import com.votingapp.ballot.security.RequestContext;
import com.votingapp.ballot.service.BallotGenerationService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(path = "/ballot", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Ballot", description = "Ballot generation for the authenticated voter")
public class BallotController {

    private final BallotGenerationService service;

    public BallotController(BallotGenerationService service) {
        this.service = service;
    }

    @GetMapping("/me")
    @Operation(
            summary = "Get the current voter's ballot",
            description = """
                    Returns offices the caller is eligible to vote for in
                    the given election cycle, and whether they have already
                    voted in each. Candidates are omitted in Batch 6.3 —
                    they will be added in a later batch.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Ballot")
    @ApiResponse(responseCode = "400", description = "No voter profile or invalid cycle")
    @ApiResponse(responseCode = "409", description = "Voter profile is not verified")
    public BallotResponse me(@RequestParam UUID electionCycleId) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        BallotGenerationService.BallotResponse internal =
                service.getBallot(caller.userId(), electionCycleId);
        return toDto(internal);
    }

    private BallotResponse toDto(BallotGenerationService.BallotResponse internal) {
        return new BallotResponse(
                internal.electionCycleId(),
                internal.offices().stream()
                        .map(o -> new BallotResponse.OfficeOnBallot(
                                o.officeId(),
                                o.officeType(),
                                o.jurisdictionValue(),
                                o.hasVoted(),
                                o.candidates().stream()
                                        .map(c -> new BallotResponse.CandidateOnBallot(
                                                c.candidateId(),
                                                c.name(),
                                                c.partyId()))
                                        .toList()))
                        .toList()
        );
    }
}