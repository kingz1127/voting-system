package com.votingapp.ballot.service;

import java.util.UUID;

/**
 * Facial cross-check at vote time.
 *
 * Before a voter can cast a ballot, their live facial capture must be
 * cross-checked against the selfie they enrolled during registration.
 * The client captures a live selfie, calls the facial verification service,
 * which issues a short-lived, single-use `facialMatchToken`. That token is
 * sent as a field on the vote request and validated here.
 *
 * This service is intentionally thin: the actual face-matching (liveness,
 * landmark comparison, glasses/object detection) is performed by the
 * client-side camera SDK and/or a dedicated facial-verification micro-service.
 * This layer only validates the token structure and single-use consumption.
 */
public interface FacialVerificationService {

    /**
     * Validate a facial match token for the given voter.
     *
     * @param token          the short-lived token issued after a successful
     *                       live face cross-check (must not be null/blank)
     * @param voterId        the voter whose selfie is the reference
     * @throws IllegalArgumentException if the token is null, blank, expired,
     *         already used, or does not belong to this voter
     */
    void verify(String token, UUID voterId);

    /**
     * Issue a facial match token for a voter after their live face has been
     * cross-checked against their enrolled selfie. Called by the facial
     * verification endpoint after a successful match.
     *
     * @param voterId the voter who passed the facial cross-check
     * @return a short-lived, single-use token
     */
    String issue(UUID voterId);
}
