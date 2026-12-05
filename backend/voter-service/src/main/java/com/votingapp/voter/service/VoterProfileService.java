package com.votingapp.voter.service;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Read-only queries on voter profiles.
 *
 * All methods are read-only. Writes go through VoterRegistrationService or
 * VerificationReviewService, never through this service.
 */
public interface VoterProfileService {

    VoterProfile findById(UUID id);

    Optional<VoterProfile> findByUserId(UUID userId);

    Optional<VoterProfile> findByAppIdentityNumber(String appIdentityNumber);

    List<VoterProfile> listApprovedByState(NigerianState state);

    Page<VoterProfile> listApprovedByState(NigerianState state, Pageable pageable);

    List<VoterProfile> listApprovedByStateAndLga(NigerianState state, String lga);

    Page<VoterProfile> listApprovedByStateAndLga(NigerianState state, String lga, Pageable pageable);
}