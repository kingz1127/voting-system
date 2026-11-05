package com.votingapp.voter.controller;

import com.votingapp.voter.dto.VoterProfileResponse;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.security.AuthenticationPrincipal;
import com.votingapp.voter.security.RequestContext;
import com.votingapp.voter.service.VoterProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping(path = "/voters", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Voter Profile", description = "The caller's own voter profile")
public class VoterProfileController {

    private final VoterProfileService service;

    public VoterProfileController(VoterProfileService service) {
        this.service = service;
    }

    @GetMapping("/me")
    @Operation(
            summary = "Get the current voter's own profile",
            description = """
                    Returns the authenticated VOTER's own profile. Never
                    returns another voter's profile — the lookup is by the
                    caller's userId from the JWT (via X-User-Id), not by a
                    client-supplied id.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Profile")
    @ApiResponse(responseCode = "404", description = "No voter profile registered yet")
    public VoterProfileResponse me() {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        VoterProfile profile = service.findByUserId(caller.userId())
                .orElseThrow(() -> new ResponseStatusException(
                        HttpStatus.NOT_FOUND,
                        "No voter profile exists for this user"));
        return toResponse(profile);
    }

    private VoterProfileResponse toResponse(VoterProfile p) {
        return new VoterProfileResponse(
                p.getId(),
                p.getAppIdentityNumber(),
                p.getVoterId(),
                p.getFullName(),
                p.getRegisteredState(),
                p.getRegisteredLga(),
                p.getRegisteredWard(),
                p.getSenatorialDistrict(),
                p.getFederalConstituency(),
                p.getVerificationStatus(),
                p.isDuplicateSuspect(),
                p.getDuplicateRiskScore(),
                p.getSuspectedOriginalId(),
                p.getSuspectedOriginalVoterId(),
                p.getDuplicateReason(),
                p.getVerifiedAt(),
                p.getRejectionReason(),
                p.getCreatedAt()
        );
    }
}
