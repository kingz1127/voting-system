package com.votingapp.ballot.service;

import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.client.VoterServiceClient;

/**
 * Determines whether a voter is eligible to vote for a given office,
 * based on their registered jurisdiction.
 *
 * Eligibility matrix (from source doc, D14 resolved):
 *   PRESIDENT          → NATIONAL: any voter (jurisdiction_value="NG")
 *   GOVERNOR           → STATE: voter's registered_state matches
 *   SENATOR            → SENATORIAL_DISTRICT: voter's senatorial_district matches
 *                         (requires voter to have it populated; null → not eligible)
 *   HOUSE_OF_REPS      → FEDERAL_CONSTITUENCY: voter's federal_constituency matches
 *                         (same null rule)
 *   CHAIRMAN           → LGA: voter's state + LGA match
 *   COUNCILLOR         → WARD: voter's state + LGA + ward match
 */
public interface EligibilityCheckService {

    boolean isEligible(VoterServiceClient.VoterProfileSnapshot voter,
                       ElectionServiceClient.OfficeSnapshot office);
}