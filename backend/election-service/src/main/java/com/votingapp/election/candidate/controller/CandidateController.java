package com.votingapp.election.candidate.controller;

import com.votingapp.election.candidate.dto.CandidateResponse;
import com.votingapp.election.candidate.dto.CreateCandidateRequest;
import com.votingapp.election.candidate.entity.Candidate;
import com.votingapp.election.candidate.enums.CandidateStatus;
import com.votingapp.election.candidate.service.CandidateService;
import com.votingapp.election.security.AuthenticationPrincipal;
import com.votingapp.election.security.RequestContext;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/candidates", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Candidates", description = "Candidate registration and lookup")
public class CandidateController {

    private final CandidateService service;

    public CandidateController(CandidateService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Register a new candidate")
    @ApiResponse(responseCode = "201", description = "Candidate created")
    @ApiResponse(responseCode = "400", description = "Validation error")
    @ApiResponse(responseCode = "403", description = "Caller is not an ADMIN")
    @ApiResponse(responseCode = "409", description = "Duplicate candidate or not scoped to office")
    public CandidateResponse create(@Valid @RequestBody CreateCandidateRequest request) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        Candidate candidate = service.register(
                request.name(),
                request.partyId(),
                request.officeId(),
                request.electionCycleId(),
                request.jurisdictionValue(),
                request.photoRef(),
                request.manifesto(),
                caller.userId());
        return toResponse(candidate);
    }

    @GetMapping
    @Operation(summary = "List candidates for an office")
    @ApiResponse(responseCode = "200", description = "List of candidates")
    public List<CandidateResponse> list(@RequestParam UUID officeId,
                                        @RequestParam(required = false) String status) {
        List<Candidate> candidates;
        if (status == null || status.isBlank()) {
            candidates = service.listByOffice(officeId);
        } else {
            try {
                CandidateStatus st = CandidateStatus.valueOf(status.trim().toUpperCase());
                candidates = service.listByOfficeAndStatus(officeId, st);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException("Invalid status. Use PENDING, APPROVED, or REJECTED");
            }
        }
        return candidates.stream().map(this::toResponse).toList();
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