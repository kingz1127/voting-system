package com.votingapp.voter.controller;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.dto.VerificationDecisionRequest;
import com.votingapp.voter.dto.VoterProfileResponse;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.security.AuthenticationPrincipal;
import com.votingapp.voter.security.RequestContext;
import com.votingapp.voter.service.VerificationReviewService;
import com.votingapp.voter.service.VoterProfileService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/voters", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Voter Verification & Registry", description = "Admin review of applications and voter registry queries")
public class VoterVerificationController {

    private static final int MAX_PAGE_SIZE = 100;

    private final VerificationReviewService service;
    private final VoterProfileService profileService;
    private final VoterProfileRepository repository;

    public VoterVerificationController(VerificationReviewService service,
                                       VoterProfileService profileService,
                                       VoterProfileRepository repository) {
        this.service = service;
        this.profileService = profileService;
        this.repository = repository;
    }

    @GetMapping("/pending-review")
    @Operation(summary = "Paginated queue of pending applications (FIFO) for SUPPORT review")
    @ApiResponse(responseCode = "200", description = "Paginated list of pending profiles")
    public Page<VoterProfileResponse> pendingReview(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<VoterProfile> result = service.listPending(pageable);
        return result.map(this::toResponse);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Inspect individual voter profile details by ID")
    @ApiResponse(responseCode = "200", description = "Profile details")
    public VoterProfileResponse getById(@PathVariable UUID id) {
        VoterProfile profile = profileService.findById(id);
        return toResponse(profile);
    }

    @GetMapping
    @Operation(summary = "Paginated, filtered voter registry query by state, LGA, or status")
    @ApiResponse(responseCode = "200", description = "Paginated filtered voter list")
    public Page<VoterProfileResponse> listVoters(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) NigerianState state,
            @RequestParam(required = false) String lga,
            @RequestParam(required = false) VerificationStatus status) {

        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        VerificationStatus targetStatus = status != null ? status : VerificationStatus.APPROVED;
        Page<VoterProfile> result;

        if (state != null && lga != null && !lga.isBlank()) {
            result = profileService.listApprovedByStateAndLga(state, lga.trim(), pageable);
        } else if (state != null) {
            result = profileService.listApprovedByState(state, pageable);
        } else if (targetStatus != null) {
            result = repository.findByVerificationStatus(targetStatus, pageable);
        } else {
            result = repository.findAll(pageable);
        }

        return result.map(this::toResponse);
    }

    @PostMapping(path = "/{id}/decision", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(summary = "Approve or reject a voter application")
    public VoterProfileResponse decide(@PathVariable UUID id,
                                       @Valid @RequestBody VerificationDecisionRequest request) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();

        VoterProfile result = switch (request.decision()) {
            case APPROVE -> service.approve(id, caller.userId());
            case REJECT -> service.reject(id, caller.userId(), request.reason());
        };
        return toResponse(result);
    }

    private VoterProfileResponse toResponse(VoterProfile p) {
        return new VoterProfileResponse(
                p.getId(),
                p.getAppIdentityNumber(),
                p.getVoterId(),
                p.getFullName(),
                p.getDateOfBirth(),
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
                p.getCreatedAt(),
                p.getSelfiePath() != null
        );
    }
}