package com.votingapp.voter.controller;

import com.votingapp.voter.dto.VerificationDecisionRequest;
import com.votingapp.voter.dto.VoterProfileResponse;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.security.AuthenticationPrincipal;
import com.votingapp.voter.security.RequestContext;
import com.votingapp.voter.service.VerificationReviewService;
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
@Tag(name = "Voter Verification", description = "Admin review of pending voter applications")
public class VoterVerificationController {

    private static final int MAX_PAGE_SIZE = 100;

    private final VerificationReviewService service;

    public VoterVerificationController(VerificationReviewService service) {
        this.service = service;
    }

    @GetMapping("/pending-review")
    @Operation(
            summary = "Paginated queue of pending applications",
            description = "Ordered by created_at ascending (FIFO)."
    )
    @ApiResponse(responseCode = "200", description = "List of pending profiles")
    public List<VoterProfileResponse> pendingReview(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        int safeSize = Math.min(Math.max(size, 1), MAX_PAGE_SIZE);
        int safePage = Math.max(page, 0);
        Pageable pageable = PageRequest.of(safePage, safeSize);
        Page<VoterProfile> result = service.listPending(pageable);
        return result.getContent().stream().map(this::toResponse).toList();
    }

    @PostMapping(path = "/{id}/decision", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Approve or reject a pending voter application",
            description = """
                    Decision is terminal. A profile cannot be re-decided. Reason
                    is required for REJECT and ignored for APPROVE.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Decision applied")
    @ApiResponse(responseCode = "400", description = "Missing reason for REJECT")
    @ApiResponse(responseCode = "404", description = "Profile not found")
    @ApiResponse(responseCode = "409", description = "Profile already decided")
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
                p.getFullName(),
                p.getRegisteredState(),
                p.getRegisteredLga(),
                p.getRegisteredWard(),
                p.getSenatorialDistrict(),
                p.getFederalConstituency(),
                p.getVerificationStatus(),
                p.getVerifiedAt(),
                p.getRejectionReason(),
                p.getCreatedAt()
        );
    }
}