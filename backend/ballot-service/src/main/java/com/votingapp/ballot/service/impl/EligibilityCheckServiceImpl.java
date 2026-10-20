package com.votingapp.ballot.service.impl;

import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.service.EligibilityCheckService;
import org.springframework.stereotype.Service;

@Service
public class EligibilityCheckServiceImpl implements EligibilityCheckService {

    @Override
    public boolean isEligible(VoterServiceClient.VoterProfileSnapshot voter,
                              ElectionServiceClient.OfficeSnapshot office) {
        if (voter == null || office == null) {
            return false;
        }

        // Only APPROVED voters can vote
        if (!"APPROVED".equals(voter.verificationStatus())) {
            return false;
        }

        return switch (office.type()) {
            case PRESIDENT ->
                // National: any voter in Nigeria (jurisdiction_value="NG")
                    "NG".equals(office.jurisdictionValue());

            case GOVERNOR ->
                // State: voter's registered_state matches jurisdiction_value
                    voter.registeredState() != null
                            && ("NG/" + voter.registeredState().name())
                            .equals(office.jurisdictionValue());

            case SENATOR ->
                // Senatorial district: voter must have it and it must match
                    voter.senatorialDistrict() != null
                            && voter.senatorialDistrict().equals(office.jurisdictionValue());

            case HOUSE_OF_REPS ->
                // Federal constituency: same as senate
                    voter.federalConstituency() != null
                            && voter.federalConstituency().equals(office.jurisdictionValue());

            case CHAIRMAN -> {
                // LGA: voter's state + LGA must both match
                String expected = "NG/" + voter.registeredState().name() + "/" + voter.registeredLga();
                yield expected.equals(office.jurisdictionValue());
            }

            case COUNCILLOR -> {
                // Ward: voter's state + LGA + ward must all match
                String expected = "NG/" + voter.registeredState().name()
                        + "/" + voter.registeredLga() + "/" + voter.registeredWard();
                yield expected.equals(office.jurisdictionValue());
            }
        };
    }
}