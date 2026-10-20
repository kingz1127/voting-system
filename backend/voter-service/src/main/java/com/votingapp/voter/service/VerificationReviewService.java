package com.votingapp.voter.service;

import com.votingapp.voter.entity.VoterProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.UUID;

/**
 * Admin review of pending voter applications.
 *
 * Verification decisions are terminal: once approved or rejected, a profile
 * cannot be re-decided. If the decision was wrong, a NEW profile must be
 * created (which requires a new app identity number, per the identity-service
 * uniqueness rule).
 */
public interface VerificationReviewService {

    /**
     * Paginated queue of pending applications, oldest first.
     * Ordered by created_at ascending so the queue is FIFO.
     */
    Page<VoterProfile> listPending(Pageable pageable);

    /**
     * Approve a pending profile. Records decider and timestamp. Jurisdiction
     * is locked in from this point (any subsequent change requires a new
     * profile).
     */
    VoterProfile approve(UUID profileId, UUID adminId);

    /**
     * Reject a pending profile with a mandatory reason.
     */
    VoterProfile reject(UUID profileId, UUID adminId, String reason);
}