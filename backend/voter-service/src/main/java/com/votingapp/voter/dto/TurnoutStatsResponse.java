package com.votingapp.voter.dto;

import com.votingapp.common.enums.NigerianState;

public record TurnoutStatsResponse(
        NigerianState state,
        String lga,
        long registeredCount,
        long approvedCount,
        long votedCount
) {}