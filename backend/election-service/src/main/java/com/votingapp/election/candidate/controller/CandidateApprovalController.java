package com.votingapp.election.candidate.controller;

import com.votingapp.election.candidate.dto.CandidateResponse;
import com.votingapp.election.candidate.dto.RejectCandidateRequest;
import com.votingapp.election.candidate.entity.Candidate;
import com.votingapp.election.candidate.service.CandidateApprovalService;
import com.votingapp.election.security.AuthenticationPrincipal;
import com.votingapp.election.security.RequestContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(path = "/candidates", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Candidate Approval", description = "Super Admin approval workflow")
public class CandidateApprovalController {

    private final CandidateApprovalService service;

    public CandidateApprovalController(CandidateApprovalService service) {
        this.service = service;
    }

    @PostMapping(path = "/{id}/approve", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Approve a pending candidate",
            description = "SUPER_ADMIN only. Transitions PENDING -> APPROVED."
    )
    @ApiResponse(responseCode = "200", description = "Approved")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN")
    @ApiResponse(responseCode = "404", description = "Candidate not found")
    @ApiResponse(responseCode = "409", description = "Candidate already approved or rejected")
    public CandidateResponse approve(@PathVariable UUID id) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        Candidate candidate = service.approve(id, caller.userId());
        return toResponse(candidate);
    }

    @PostMapping(path = "/{id}/reject", consumes = MediaType.APPLICATION_JSON_VALUE)
    @Operation(
            summary = "Reject a pending candidate",
            description = "SUPER_ADMIN only. Reason required. Transitions PENDING -> REJECTED."
    )
    @ApiResponse(responseCode = "200", description = "Rejected")
    @ApiResponse(responseCode = "400", description = "Blank reason")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN")
    @ApiResponse(responseCode = "404", description = "Candidate not found")
    @ApiResponse(responseCode = "409", description = "Candidate already approved or rejected")
    public CandidateResponse reject(@PathVariable UUID id,
                                    @Valid @RequestBody RejectCandidateRequest request) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        Candidate candidate = service.reject(id, caller.userId(), request.reason());
        return toResponse(candidate);
    }

    private CandidateResponse toResponse(Candidate c) {
        return new CandidateResponse(
                c.getId(),
                c.getName(),
                c.getPartyId(),
                c.getOfficeId(),
                c.getElectionCycleId(),
                c.getJurisdictionValue(),
                c.getPhotoRef(),
                c.getManifesto(),
                c.getStatus(),
                c.getRegisteredByAdminId(),
                c.getApprovedByAdminId(),
                c.getApprovedAt(),
                c.getRejectionReason(),
                c.getCreatedAt(),
                c.getUpdatedAt()
        );
    }
}