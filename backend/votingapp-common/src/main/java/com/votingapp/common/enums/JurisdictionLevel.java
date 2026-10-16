package com.votingapp.common.enums;

/**
 * Administrative levels at which an office or a voter's registration can
 * exist, ordered from broadest to narrowest.
 */
public enum JurisdictionLevel {
    NATIONAL,
    STATE,
    SENATORIAL_DISTRICT,
    FEDERAL_CONSTITUENCY,
    LGA,
    WARD
}