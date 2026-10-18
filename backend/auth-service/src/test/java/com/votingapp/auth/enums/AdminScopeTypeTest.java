package com.votingapp.auth.enums;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class AdminScopeTypeTest {

    @Test
    void hasExactlyTwoValues() {
        assertEquals(2, AdminScopeType.values().length);
    }

    @Test
    void containsOfficeAndJurisdiction() {
        assertEquals(AdminScopeType.OFFICE, AdminScopeType.valueOf("OFFICE"));
        assertEquals(AdminScopeType.JURISDICTION, AdminScopeType.valueOf("JURISDICTION"));
    }
}