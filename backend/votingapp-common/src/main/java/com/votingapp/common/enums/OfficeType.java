package com.votingapp.common.enums;

/**
 * Elective offices this system supports.
 *
 * Each value maps to exactly one jurisdiction level, enforced by
 * OfficeTypeJurisdictionTest in the Election Service:
 *
 *   PRESIDENT      -> NATIONAL
 *   GOVERNOR       -> STATE
 *   SENATOR        -> SENATORIAL_DISTRICT
 *   HOUSE_OF_REPS  -> FEDERAL_CONSTITUENCY
 *   CHAIRMAN       -> LGA
 *   COUNCILLOR     -> WARD
 */
public enum OfficeType {
    PRESIDENT,
    GOVERNOR,
    SENATOR,
    HOUSE_OF_REPS,
    CHAIRMAN,
    COUNCILLOR
}