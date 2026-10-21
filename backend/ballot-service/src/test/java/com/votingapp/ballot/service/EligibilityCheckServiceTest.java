package com.votingapp.ballot.service;

import com.votingapp.ballot.client.ElectionServiceClient;
import com.votingapp.ballot.client.VoterServiceClient;
import com.votingapp.ballot.service.impl.EligibilityCheckServiceImpl;
import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.NigerianState;
import com.votingapp.common.enums.OfficeType;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class EligibilityCheckServiceTest {

    private final EligibilityCheckServiceImpl service = new EligibilityCheckServiceImpl();

    private VoterServiceClient.VoterProfileSnapshot voter(
            NigerianState state, String lga, String ward, String senate, String fedConst, String status) {
        return new VoterServiceClient.VoterProfileSnapshot(
                UUID.randomUUID(), "AIN-X", state, lga, ward, senate, fedConst, status);
    }

    private ElectionServiceClient.OfficeSnapshot office(OfficeType type,
                                                        JurisdictionLevel level,
                                                        String value) {
        return new ElectionServiceClient.OfficeSnapshot(
                UUID.randomUUID(), UUID.randomUUID(), type, level, value);
    }

    @Test
    void pendingVoterIsNeverEligible() {
        var v = voter(NigerianState.LAGOS, "Ikeja", "Ward 5", "Lagos West", "Ikeja", "PENDING_VERIFICATION");
        var o = office(OfficeType.PRESIDENT, JurisdictionLevel.NATIONAL, "NG");
        assertFalse(service.isEligible(v, o));
    }

    @Test
    void approvedVoterIsEligibleForPresident() {
        var v = voter(NigerianState.LAGOS, "Ikeja", "Ward 5", "Lagos West", "Ikeja", "APPROVED");
        var o = office(OfficeType.PRESIDENT, JurisdictionLevel.NATIONAL, "NG");
        assertTrue(service.isEligible(v, o));
    }

    @Test
    void governorEligibilityMatchesState() {
        var v = voter(NigerianState.LAGOS, "Ikeja", "Ward 5", "Lagos West", "Ikeja", "APPROVED");
        assertTrue(service.isEligible(v,
                office(OfficeType.GOVERNOR, JurisdictionLevel.STATE, "NG/LAGOS")));
        assertFalse(service.isEligible(v,
                office(OfficeType.GOVERNOR, JurisdictionLevel.STATE, "NG/KANO")));
    }

    @Test
    void senatorRequiresMatchingDistrict() {
        var v = voter(NigerianState.LAGOS, "Ikeja", "Ward 5", "Lagos West", "Ikeja", "APPROVED");
        assertTrue(service.isEligible(v,
                office(OfficeType.SENATOR, JurisdictionLevel.SENATORIAL_DISTRICT, "Lagos West")));
        assertFalse(service.isEligible(v,
                office(OfficeType.SENATOR, JurisdictionLevel.SENATORIAL_DISTRICT, "Lagos East")));
    }

    @Test
    void senatorIneligibleWhenDistrictIsNull() {
        var v = voter(NigerianState.ABIA, "Aba North", "Ward 1", null, null, "APPROVED");
        assertFalse(service.isEligible(v,
                office(OfficeType.SENATOR, JurisdictionLevel.SENATORIAL_DISTRICT, "Abia South")));
    }

    @Test
    void houseOfRepsRequiresMatchingConstituency() {
        var v = voter(NigerianState.LAGOS, "Ikeja", "Ward 5", "Lagos West", "Ikeja", "APPROVED");
        assertTrue(service.isEligible(v,
                office(OfficeType.HOUSE_OF_REPS, JurisdictionLevel.FEDERAL_CONSTITUENCY, "Ikeja")));
        assertFalse(service.isEligible(v,
                office(OfficeType.HOUSE_OF_REPS, JurisdictionLevel.FEDERAL_CONSTITUENCY, "Eti-Osa")));
    }

    @Test
    void chairmanRequiresStateAndLga() {
        var v = voter(NigerianState.LAGOS, "Ikeja", "Ward 5", "Lagos West", "Ikeja", "APPROVED");
        assertTrue(service.isEligible(v,
                office(OfficeType.CHAIRMAN, JurisdictionLevel.LGA, "NG/LAGOS/Ikeja")));
        assertFalse(service.isEligible(v,
                office(OfficeType.CHAIRMAN, JurisdictionLevel.LGA, "NG/LAGOS/Eti-Osa")));
        assertFalse(service.isEligible(v,
                office(OfficeType.CHAIRMAN, JurisdictionLevel.LGA, "NG/KANO/Ikeja")));
    }

    @Test
    void councillorRequiresStateLgaWard() {
        var v = voter(NigerianState.LAGOS, "Ikeja", "Ward 5", "Lagos West", "Ikeja", "APPROVED");
        assertTrue(service.isEligible(v,
                office(OfficeType.COUNCILLOR, JurisdictionLevel.WARD, "NG/LAGOS/Ikeja/Ward 5")));
        assertFalse(service.isEligible(v,
                office(OfficeType.COUNCILLOR, JurisdictionLevel.WARD, "NG/LAGOS/Ikeja/Ward 6")));
    }
}