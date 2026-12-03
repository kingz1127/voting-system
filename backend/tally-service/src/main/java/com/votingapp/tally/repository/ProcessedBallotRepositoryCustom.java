package com.votingapp.tally.repository;

import java.time.Instant;
import java.util.UUID;

public interface ProcessedBallotRepositoryCustom {
    int insertIfNotExists(UUID token, Instant processedAt);
}
