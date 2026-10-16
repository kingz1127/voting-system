package com.votingapp.common.enums;

/**
 * The 36 states of the Federal Republic of Nigeria plus the Federal Capital
 * Territory.
 *
 * This is the single authoritative definition. Identity, Voter, Election,
 * Candidate, and Ballot services must import from here — never redeclare.
 *
 * The FCT is included because it participates in presidential elections and
 * is commonly treated as a state-equivalent administrative unit for the
 * purposes of this project.
 *
 * Expected count: 37. Enforced by NigerianStateTest.
 */
public enum NigerianState {
    ABIA,
    ADAMAWA,
    AKWA_IBOM,
    ANAMBRA,
    BAUCHI,
    BAYELSA,
    BENUE,
    BORNO,
    CROSS_RIVER,
    DELTA,
    EBONYI,
    EDO,
    EKITI,
    ENUGU,
    FCT_ABUJA,
    GOMBE,
    IMO,
    JIGAWA,
    KADUNA,
    KANO,
    KATSINA,
    KEBBI,
    KOGI,
    KWARA,
    LAGOS,
    NASARAWA,
    NIGER,
    OGUN,
    ONDO,
    OSUN,
    OYO,
    PLATEAU,
    RIVERS,
    SOKOTO,
    TARABA,
    YOBE,
    ZAMFARA
}