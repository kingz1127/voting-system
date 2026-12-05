package com.votingapp.voter.service.impl;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.VoterProfileService;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

@Service
public class VoterProfileServiceImpl implements VoterProfileService {

    private final VoterProfileRepository repository;

    public VoterProfileServiceImpl(VoterProfileRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public VoterProfile findById(UUID id) {
        return repository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Voter profile not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VoterProfile> findByUserId(UUID userId) {
        return repository.findByUserId(userId);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<VoterProfile> findByAppIdentityNumber(String appIdentityNumber) {
        if (appIdentityNumber == null || appIdentityNumber.isBlank()) {
            return Optional.empty();
        }
        return repository.findByAppIdentityNumber(appIdentityNumber);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VoterProfile> listApprovedByState(NigerianState state) {
        if (state == null) {
            throw new IllegalArgumentException("state is required");
        }
        return repository.findByRegisteredStateAndVerificationStatusOrderByFullNameAsc(
                state, VerificationStatus.APPROVED);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VoterProfile> listApprovedByState(NigerianState state, Pageable pageable) {
        if (state == null) {
            throw new IllegalArgumentException("state is required");
        }
        return repository.findByRegisteredStateAndVerificationStatusOrderByFullNameAsc(
                state, VerificationStatus.APPROVED, pageable);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VoterProfile> listApprovedByStateAndLga(NigerianState state, String lga) {
        if (state == null) {
            throw new IllegalArgumentException("state is required");
        }
        if (lga == null || lga.isBlank()) {
            throw new IllegalArgumentException("lga is required");
        }
        return repository.findByRegisteredStateAndRegisteredLgaAndVerificationStatusOrderByFullNameAsc(
                state, lga, VerificationStatus.APPROVED);
    }

    @Override
    @Transactional(readOnly = true)
    public Page<VoterProfile> listApprovedByStateAndLga(NigerianState state, String lga, Pageable pageable) {
        if (state == null) {
            throw new IllegalArgumentException("state is required");
        }
        if (lga == null || lga.isBlank()) {
            throw new IllegalArgumentException("lga is required");
        }
        return repository.findByRegisteredStateAndRegisteredLgaAndVerificationStatusOrderByFullNameAsc(
                state, lga, VerificationStatus.APPROVED, pageable);
    }
}