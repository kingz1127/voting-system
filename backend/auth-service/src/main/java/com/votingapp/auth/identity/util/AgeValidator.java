package com.votingapp.auth.identity.util;

import java.time.LocalDate;
import java.time.Period;

public final class AgeValidator {
    private AgeValidator() {}
    public static boolean isEligible(LocalDate dateOfBirth, LocalDate reference) {
        if (dateOfBirth == null || reference == null) return false;
        if (dateOfBirth.isAfter(reference)) return false;
        return Period.between(dateOfBirth, reference).getYears() >= 18;
    }
}