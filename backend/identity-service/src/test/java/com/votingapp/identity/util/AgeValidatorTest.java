package com.votingapp.identity.util;

import org.junit.jupiter.api.Test;

import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class AgeValidatorTest {

    private static final LocalDate ELECTION_DAY = LocalDate.of(2027, 2, 20);

    @Test
    void exactlyEighteenOnElectionDayIsEligible() {
        assertTrue(AgeValidator.isEligible(LocalDate.of(2009, 2, 20), ELECTION_DAY));
    }

    @Test
    void oneDayBeforeEighteenthBirthdayIsIneligible() {
        assertFalse(AgeValidator.isEligible(LocalDate.of(2009, 2, 21), ELECTION_DAY));
    }

    /**
     * This is the case a year-only check gets wrong: born later in the same
     * year as the cutoff, so "current year minus birth year" would say 18
     * but the person is not yet 18 on election day.
     */
    @Test
    void bornLaterInSameYearIsIneligible() {
        assertFalse(AgeValidator.isEligible(LocalDate.of(2009, 12, 31), ELECTION_DAY));
    }

    @Test
    void clearlyOlderIsEligible() {
        assertTrue(AgeValidator.isEligible(LocalDate.of(1990, 1, 1), ELECTION_DAY));
    }

    @Test
    void leapDayBirthdayHandled() {
        // Born 2008-02-29. In non-leap years, the "birthday" is conventionally
        // the day after 28 Feb or the 1st of March. We use Period.between,
        // which returns 17 years on 2026-02-28 and 18 years on 2026-03-01.
        assertFalse(AgeValidator.isEligible(
                LocalDate.of(2008, 2, 29),
                LocalDate.of(2026, 2, 28)));
        assertTrue(AgeValidator.isEligible(
                LocalDate.of(2008, 2, 29),
                LocalDate.of(2026, 3, 1)));
    }

    @Test
    void rejectsFutureDateOfBirth() {
        assertThrows(IllegalArgumentException.class,
                () -> AgeValidator.isEligible(LocalDate.of(2030, 1, 1), ELECTION_DAY));
    }

    @Test
    void rejectsNullDateOfBirth() {
        assertThrows(IllegalArgumentException.class,
                () -> AgeValidator.isEligible(null, ELECTION_DAY));
    }

    @Test
    void rejectsNullReference() {
        assertThrows(IllegalArgumentException.class,
                () -> AgeValidator.isEligible(LocalDate.of(1990, 1, 1), (LocalDate) null));
    }
}