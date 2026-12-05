package com.votingapp.election.controller;

import com.votingapp.election.dto.CreateElectionCycleRequest;
import com.votingapp.election.dto.ElectionCycleResponse;
import com.votingapp.election.dto.ForceCloseRequest;
import com.votingapp.election.entity.ElectionCycle;
import com.votingapp.election.enums.ElectionStatus;
import com.votingapp.election.security.AuthenticationPrincipal;
import com.votingapp.election.security.RequestContext;
import com.votingapp.election.security.StepUpGate;
import com.votingapp.election.service.ElectionCycleService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.PageRequest;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;
import java.util.UUID;

@RestController
@RequestMapping(path = "/elections", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Election Cycles", description = "Create, list, and force-close election cycles")
public class ElectionCycleController {

    private final ElectionCycleService service;
    private final StepUpGate stepUpGate;

    public ElectionCycleController(ElectionCycleService service,
                                   StepUpGate stepUpGate) {
        this.service = service;
        this.stepUpGate = stepUpGate;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Create a new election cycle",
            description = "Super Admin only. Cycle starts in SCHEDULED status."
    )
    @ApiResponse(responseCode = "201", description = "Cycle created")
    @ApiResponse(responseCode = "400", description = "Invalid input (e.g., end before start)")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN, or the password confirmation (X-Step-Up-Token) is missing or invalid")
    public ElectionCycleResponse create(@Valid @RequestBody CreateElectionCycleRequest request) {
        ElectionCycle cycle = service.createCycle(
                request.year(), request.startDateTime(), request.endDateTime());
        return toResponse(cycle);
    }

    @GetMapping
    @Operation(summary = "Paginated list of election cycles, optionally filtered by status")
    @ApiResponse(responseCode = "200", description = "Paginated list of cycles")
    public Page<ElectionCycleResponse> list(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size,
            @RequestParam(required = false) ElectionStatus status) {

        int safeSize = Math.min(Math.max(size, 1), 100);
        int safePage = Math.max(page, 0);
        Pageable pageable = PageRequest.of(safePage, safeSize);

        Page<ElectionCycle> result;
        if (status == null) {
            result = repository.findAll(pageable);
        } else {
            result = repository.findByStatus(status, pageable);
        }
        return result.map(this::toResponse);
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get a cycle by id")
    @ApiResponse(responseCode = "200", description = "Cycle details")
    @ApiResponse(responseCode = "404", description = "Cycle not found")
    public ElectionCycleResponse getOne(@PathVariable UUID id) {
        return toResponse(service.findById(id));
    }

    @PostMapping(path = "/{id}/force-close", consumes = MediaType.APPLICATION_JSON_VALUE)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Force-close an election cycle early",
            description = """
                    Super Admin only. Requires a reason. Records closer, reason,
                    and closure timestamp on the cycle. A closed cycle cannot be
                    reopened.
                    """
    )
    @ApiResponse(responseCode = "200", description = "Cycle force-closed")
    @ApiResponse(responseCode = "400", description = "Blank reason or invalid cycle")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN")
    @ApiResponse(responseCode = "409", description = "Cycle is already CLOSED")
    public ElectionCycleResponse forceClose(@PathVariable UUID id,
                                            @Valid @RequestBody ForceCloseRequest request,
                                            @RequestHeader(value = "X-Step-Up-Token", required = false) String stepUpToken) {
        AuthenticationPrincipal caller = RequestContext.requirePrincipal();
        // The Super Admin must have re-entered their password (auth-service /auth/step-up) for THIS election.
        stepUpGate.requireForForceClose(stepUpToken, caller.userId(), id);
        ElectionCycle closed = service.forceClose(id, caller.userId(), request.reason());
        return toResponse(closed);
    }

    private ElectionCycleResponse toResponse(ElectionCycle c) {
        return new ElectionCycleResponse(
                c.getId(),
                c.getYear(),
                c.getStartDateTime(),
                c.getEndDateTime(),
                c.getStatus(),
                c.getClosedAt(),
                c.getClosedBy(),
                c.getCloseReason(),
                c.getClosureKind(),
                c.getCreatedAt(),
                c.getUpdatedAt()
        );
    }
}