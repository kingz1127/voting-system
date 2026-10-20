package com.votingapp.election.service;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import com.votingapp.election.entity.Office;

import java.util.List;
import java.util.UUID;

public interface OfficeService {

    /**
     * Create an office within an election cycle. The office type determines
     * the required jurisdiction level (enforced by the Office entity); the
     * service also rejects duplicate (cycle, type, jurisdictionValue).
     */
    Office createOffice(UUID electionCycleId,
                        OfficeType type,
                        JurisdictionLevel jurisdictionLevel,
                        String jurisdictionValue);

    Office findById(UUID id);

    List<Office> listByElectionCycle(UUID electionCycleId);

    List<Office> listByJurisdiction(JurisdictionLevel level, String jurisdictionValue);
}