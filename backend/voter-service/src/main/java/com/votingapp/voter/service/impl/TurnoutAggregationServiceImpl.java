package com.votingapp.voter.service.impl;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.repository.VoterProfileRepository;
import com.votingapp.voter.service.TurnoutAggregationService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TurnoutAggregationServiceImpl implements TurnoutAggregationService {

    private final VoterProfileRepository repository;

    public TurnoutAggregationServiceImpl(VoterProfileRepository repository) {
        this.repository = repository;
    }

    @Override
    @Transactional(readOnly = true)
    public TurnoutStats getStats(NigerianState state, String lga) {
        if (state == null) {
            throw new IllegalArgumentException("state is required");
        }

        long registered;
        long approved;
        if (lga == null || lga.isBlank()) {
            registered = repository.countAllByState(state);
            approved = repository.countApprovedByState(state);
        } else {
            registered = repository.countAllByStateAndLga(state, lga.trim());
            approved = repository.countApprovedByStateAndLga(state, lga.trim());
        }
        long voted = 0L; // VoterBallotStatus is Batch 6

        return new TurnoutStats(state, lga, registered, approved, voted);
    }
}