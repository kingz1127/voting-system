package com.votingapp.tally.controller;

import com.votingapp.tally.dto.ReceiptStatusResponse;
import com.votingapp.tally.dto.TallyChainPageResponse;
import com.votingapp.tally.service.AuditChainService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.MediaType;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.UUID;

@RestController
@RequestMapping(path = "/tally", produces = MediaType.APPLICATION_JSON_VALUE)
@Tag(name = "Audit", description = "Independent verification of the tally")
public class TallyAuditController {

    private final AuditChainService audit;

    public TallyAuditController(AuditChainService audit) {
        this.audit = audit;
    }

    @GetMapping("/{officeId}/chain")
    @Operation(
            summary = "A window of the hash-chained tally (paged export)",
            description = """
                    Entries with sequenceNumber > afterSequence, in order, at most `limit` (1..5000, default 2000).
                    `hasMore`, `totalEntries`, `headSequence` and `headHash` let a client walk the whole chain page
                    by page, and confirm it reached the real end. See TallyChainPageResponse for the verification rule.
                    Available once the election has closed.
                    """
    )
    @ApiResponse(responseCode = "403", description = "Election not closed yet")
    @ApiResponse(responseCode = "410", description = "Election was force-closed; data withdrawn")
    public TallyChainPageResponse chain(@PathVariable UUID officeId,
                                        @RequestParam UUID electionCycleId,
                                        @RequestParam(defaultValue = "0") long afterSequence,
                                        @RequestParam(defaultValue = "2000") int limit) {
        return audit.page(electionCycleId, officeId, afterSequence, limit);
    }

    @GetMapping("/receipts/{ballotToken}")
    @Operation(
            summary = "Was my ballot receipt counted?",
            description = "counted=true once the tally has processed that receipt. Reveals nothing about the choice."
    )
    @ApiResponse(responseCode = "410", description = "Election was force-closed; data withdrawn")
    public ReceiptStatusResponse receipt(@PathVariable UUID ballotToken, @RequestParam UUID electionCycleId) {
        return new ReceiptStatusResponse(audit.receiptCounted(electionCycleId, ballotToken));
    }
}
