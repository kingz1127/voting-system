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

        if (!"APPROVED".equals(voter.verificationStatus())) {
            return false;
        }

        return switch (office.type()) {
            case PRESIDENT ->
                // Accept "NG", "National", or "NATIONAL" for nationwide presidential office
                    "NG".equalsIgnoreCase(office.jurisdictionValue())
                            || "National".equalsIgnoreCase(office.jurisdictionValue());

            case GOVERNOR ->
                    voter.registeredState() != null
                            && ("NG/" + voter.registeredState().name()).equalsIgnoreCase(office.jurisdictionValue());

            case SENATOR ->
                    voter.senatorialDistrict() != null
                            && voter.senatorialDistrict().equalsIgnoreCase(office.jurisdictionValue());

            case HOUSE_OF_REPS ->
                    voter.federalConstituency() != null
                            && voter.federalConstituency().equalsIgnoreCase(office.jurisdictionValue());

            case CHAIRMAN -> {
                String expected = "NG/" + voter.registeredState().name() + "/" + voter.registeredLga();
                yield expected.equalsIgnoreCase(office.jurisdictionValue());
            }

            case COUNCILLOR -> {
                String expected = "NG/" + voter.registeredState().name()
                        + "/" + voter.registeredLga() + "/" + voter.registeredWard();
                yield expected.equalsIgnoreCase(office.jurisdictionValue());
            }
        };
    }
}