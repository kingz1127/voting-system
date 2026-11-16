package com.votingapp.election.candidate.service;

import com.votingapp.election.candidate.entity.Candidate;

import java.util.UUID;

public interface CandidateApprovalService {

    /**
     * Approve a pending candidate. Super Admin only (enforced at the
     * controller layer; this service is a defense-in-depth re-check).
     * Transitions PENDING -> APPROVED. Records approver and timestamp.
     */
    Candidate approve(UUID candidateId, UUID approverId);

    /**
     * Reject a pending candidate with a mandatory reason. Super Admin only.
     * Transitions PENDING -> REJECTED. Records approver, reason, timestamp.
     */
    Candidate reject(UUID candidateId, UUID approverId, String reason);
}