package com.votingapp.election.controller;

import com.votingapp.election.dto.CreatePartyRequest;
import com.votingapp.election.dto.PartyResponse;
import com.votingapp.election.entity.Party;
import com.votingapp.election.service.PartyService;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping(path = "/parties", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Parties", description = "Create and list political parties")
public class PartyController {

    private final PartyService service;

    public PartyController(PartyService service) {
        this.service = service;
    }

    @PostMapping(consumes = MediaType.APPLICATION_JSON_VALUE)
    @ResponseStatus(HttpStatus.CREATED)
    @PreAuthorize("hasRole('SUPER_ADMIN')")
    @Operation(
            summary = "Create a political party",
            description = "Super Admin only. Name and abbreviation must be unique."
    )
    @ApiResponse(responseCode = "201", description = "Party created")
    @ApiResponse(responseCode = "400", description = "Invalid input")
    @ApiResponse(responseCode = "403", description = "Caller is not SUPER_ADMIN")
    @ApiResponse(responseCode = "409", description = "Duplicate name or abbreviation")
    public PartyResponse create(@Valid @RequestBody CreatePartyRequest request) {
        Party party = service.createParty(request.name(), request.abbreviation(), request.logoRef());
        return toResponse(party);
    }

    @GetMapping
    @Operation(summary = "List all political parties")
    @ApiResponse(responseCode = "200", description = "List of parties")
    public List<PartyResponse> list() {
        return service.listAll().stream().map(this::toResponse).toList();
    }

    private PartyResponse toResponse(Party p) {
        return new PartyResponse(
                p.getId(),
                p.getName(),
                p.getAbbreviation(),
                p.getLogoRef(),
                p.getCreatedAt()
        );
    }
}