//package com.votingapp.candidate.controller;
//
//import com.votingapp.candidate.dto.CandidateResponse;
//import com.votingapp.candidate.dto.CreateCandidateRequest;
//import com.votingapp.candidate.entity.Candidate;
//import com.votingapp.candidate.security.AuthenticationPrincipal;
//import com.votingapp.candidate.security.RequestContext;
//import com.votingapp.candidate.service.CandidateService;
//import io.swagger.v3.oas.annotations.Operation;
//import io.swagger.v3.oas.annotations.responses.ApiResponse;
//import io.swagger.v3.oas.annotations.tags.Tag;
//import jakarta.validation.Valid;
//import org.springframework.http.HttpStatus;
//import org.springframework.http.MediaType;
//import org.springframework.web.bind.annotation.GetMapping;
//import org.springframework.web.bind.annotation.PostMapping;
//import org.springframework.web.bind.annotation.RequestBody;
//import org.springframework.web.bind.annotation.RequestMapping;
//import org.springframework.web.bind.annotation.RequestParam;
//import org.springframework.web.bind.annotation.ResponseStatus;
//import org.springframework.web.bind.annotation.RestController;
//
//import java.util.List;
//import java.util.UUID;
//
//@RestController
//@RequestMapping(path = "/candidates", produces = MediaType.APPLICATION_JSON_VALUE)
//@Tag(name = "Candidates", description = "Candidate registration and lookup")
//public class CandidateController {
//
//    private final CandidateService service;
//
//    public CandidateController(CandidateService service) {
//        this.service = service;
//    }
//
//    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
//    @ResponseStatus(HttpStatus.CREATED)
//    @Operation(
//            summary = "Register a new candidate",
//            description = """
//                    ADMIN only. The caller's scope over the target office is
//                    verified via auth-service. Fail-closed: if the check fails,
//                    registration is denied. Candidate is created in PENDING
//                    status; approval is a separate Super Admin action.
//                    """
//    )
//    @ApiResponse(responseCode = "201", description = "Candidate created")
//    @ApiResponse(responseCode = "400", description = "Validation error")
//    @ApiResponse(responseCode = "403", description = "Caller is not an ADMIN")
//    @ApiResponse(responseCode = "409", description = "Duplicate candidate or not scoped to office")
//    public CandidateResponse create(@Valid @RequestBody CreateCandidateRequest request) {
//        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
//        Candidate candidate = service.register(
//                request.name(),
//                request.partyId(),
//                request.officeId(),
//                request.electionCycleId(),
//                request.jurisdictionValue(),
//                request.photoRef(),
//                request.manifesto(),
//                caller.userId());
//        return toResponse(candidate);
//    }
//
//    @GetMapping
//    @Operation(
//            summary = "List candidates for an office",
//            description = """
//                    Returns all candidates (any status) for the given office.
//                    To see only approved candidates (the ones that appear on a
//                    ballot), use the `status=APPROVED` query parameter or the
//                    ballot-service's approved-only endpoint.
//                    """
//    )
//    @ApiResponse(responseCode = "200", description = "List of candidates")
//    public List<CandidateResponse> list(@RequestParam UUID officeId,
//                                        @RequestParam(required = false) String status) {
//        List<Candidate> candidates = (status != null && status.equalsIgnoreCase("APPROVED"))
//                ? service.listApprovedByOffice(officeId)
//                : service.listByOffice(officeId);
//        return candidates.stream().map(this::toResponse).toList();
//    }
//
//    private CandidateResponse toResponse(Candidate c) {
//        return new CandidateResponse(
//                c.getId(),
//                c.getName(),
//                c.getPartyId(),
//                c.getOfficeId(),
//                c.getElectionCycleId(),
//                c.getJurisdictionValue(),
//                c.getPhotoRef(),
//                c.getManifesto(),
//                c.getStatus(),
//                c.getRegisteredByAdminId(),
//                c.getApprovedByAdminId(),
//                c.getApprovedAt(),
//                c.getRejectionReason(),
//                c.getCreatedAt(),
//                c.getUpdatedAt()
//        );
//    }
//}


package com.votingapp.candidate.controller;

import com.votingapp.candidate.dto.CandidateResponse;
import com.votingapp.candidate.dto.CreateCandidateRequest;
import com.votingapp.candidate.entity.Candidate;
import com.votingapp.candidate.security.AuthenticationPrincipal;
import com.votingapp.candidate.security.RequestContext;
import com.votingapp.candidate.service.CandidateService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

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
    @Operation(
            summary = "Register a new candidate",
            description = """
                    ADMIN only. The caller's scope over the target office is
                    verified via auth-service. Fail-closed: if the check fails,
                    registration is denied. Candidate is created in PENDING
                    status; approval is a separate Super Admin action.
                    """
    )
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
    @Operation(
            summary = "List candidates for an office",
            description = """
                    Returns candidates for the given office.
                    Optional status filter: PENDING, APPROVED, or REJECTED.
                    Omit status to return all.
                    """
    )
    @ApiResponse(responseCode = "200", description = "List of candidates")
    public List<CandidateResponse> list(@RequestParam UUID officeId,
                                        @RequestParam(required = false) String status) {
        List<Candidate> candidates;
        if (status == null || status.isBlank()) {
            candidates = service.listByOffice(officeId);
        } else {
            try {
                var st = com.votingapp.candidate.enums.CandidateStatus.valueOf(status.trim().toUpperCase());
                candidates = service.listByOfficeAndStatus(officeId, st);
            } catch (IllegalArgumentException ex) {
                throw new IllegalArgumentException(
                        "Invalid status. Use PENDING, APPROVED, or REJECTED");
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