package com.votingapp.identity.util;

import java.time.Clock;
import java.time.LocalDate;
import java.time.Period;

/**
 * Age calculation for the project's age gate.
 *
 * Design note: the source product documentation originally specified a
 * "current year minus year of birth" check. That is unsafe because:
 *
 *   1. It is wrong for anyone whose birthday has not yet occurred this year.
 *   2. It is wrong on January 1st for everyone.
 *   3. It cannot compute age on a future date such as election day.
 *
 * This class requires a full LocalDate and computes exact age on a given
 * reference date. The service calls the reference-date form with today's
 * date; a later service will call it with the election start date when
 * that is known.
 *
 * The reference date is passed in explicitly so tests are deterministic.
 */
public final class AgeValidator {

    public static final int MIN_VOTING_AGE = 18;

    private AgeValidator() {
        // static utility
    }

    /**
     * @param dateOfBirth full date of birth; must not be null or in the future
     * @param reference   the date on which age is assessed; must not be null
     * @return true if the person is at least {@link #MIN_VOTING_AGE} on {@code reference}
     * @throws IllegalArgumentException if any argument is null or the date of birth is in the future
     */
    public static boolean isEligible(LocalDate dateOfBirth, LocalDate reference) {
        if (dateOfBirth == null) {
            throw new IllegalArgumentException("dateOfBirth is required");
        }
        if (reference == null) {
            throw new IllegalArgumentException("reference date is required");
        }
        if (dateOfBirth.isAfter(reference)) {
            throw new IllegalArgumentException("dateOfBirth cannot be in the future");
        }
        return Period.between(dateOfBirth, reference).getYears() >= MIN_VOTING_AGE;
    }

    /**
     * Convenience overload. Uses {@code LocalDate.now(clock)} as the reference date.
     *
     * @throws IllegalArgumentException if {@code clock} is null
     */
    public static boolean isEligible(LocalDate dateOfBirth, Clock clock) {
        if (clock == null) {
            throw new IllegalArgumentException("clock is required");
        }
        return isEligible(dateOfBirth, LocalDate.now(clock));
    }
}