package com.votingapp.election.controller;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.election.dto.CreateOfficeRequest;
import com.votingapp.election.dto.OfficeResponse;
import com.votingapp.election.entity.Office;
import com.votingapp.election.service.OfficeService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.access.prepost.PreAuthorize;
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
@RequestMapping(path = "/offices", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Offices", description = "Create and list offices within election cycles")
public class OfficeController {

    private final OfficeService service;

    public OfficeController(OfficeService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Create an office within an election cycle",
            description = """
                    Super Admin only. The office type determines the required
                    jurisdiction level (PRESIDENT→NATIONAL, GOVERNOR→STATE, ...).
                    """
    )
    @ApiResponse(responseCode = "201", description = "Office created")
    @ApiResponse(responseCode = "400", description = "Invalid input or mismatched jurisdiction")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN")
    @ApiResponse(responseCode = "409", description = "Duplicate office in same cycle")
    public OfficeResponse create(@Valid @RequestBody CreateOfficeRequest request) {
        Office office = service.createOffice(
                request.electionCycleId(),
                request.type(),
                request.jurisdictionLevel(),
                request.jurisdictionValue());
        return toResponse(office);
    }

    @GetMapping
    @Operation(
            summary = "List offices, filtered by election cycle or jurisdiction",
            description = "Supply `electionCycleId` OR (`jurisdictionLevel` AND `jurisdictionValue`)."
    )
    @ApiResponse(responseCode = "200", description = "List of offices")
    @ApiResponse(responseCode = "400", description = "Missing or conflicting filters")
    public List<OfficeResponse> list(
            @RequestParam(required = false) UUID electionCycleId,
            @RequestParam(required = false) JurisdictionLevel jurisdictionLevel,
            @RequestParam(required = false) String jurisdictionValue) {

        if (electionCycleId != null) {
            return service.listByElectionCycle(electionCycleId).stream()
                    .map(this::toResponse).toList();
        }
        if (jurisdictionLevel != null && jurisdictionValue != null) {
            return service.listByJurisdiction(jurisdictionLevel, jurisdictionValue).stream()
                    .map(this::toResponse).toList();
        }
        throw new IllegalArgumentException(
                "Either electionCycleId, or both jurisdictionLevel and jurisdictionValue must be supplied");
    }

    private OfficeResponse toResponse(Office o) {
        return new OfficeResponse(
                o.getId(),
                o.getElectionCycle().getId(),
                o.getType(),
                o.getJurisdictionLevel(),
                o.getJurisdictionValue(),
                o.getCreatedAt(),
                o.getUpdatedAt()
        );
    }
}