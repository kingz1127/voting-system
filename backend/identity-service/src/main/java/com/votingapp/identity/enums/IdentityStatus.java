package com.votingapp.identity.enums;

/**
 * Lifecycle of a registered identity.
 *
 * <pre>
 *   PENDING_EMAIL_VERIFICATION — the identity was registered but the email
 *                                address has not been confirmed. The
 *                                /identity/verify cross-check refuses to
 *                                return any decision other than
 *                                EMAIL_NOT_VERIFIED for these identities.
 *
 *   EMAIL_VERIFIED             — the email address has been confirmed via
 *                                the OTP flow. This is a necessary but NOT
 *                                sufficient condition for identity approval.
 *                                An identity verification decision (approve /
 *                                reject) is a separate workflow managed by
 *                                voter-service.
 *
 *   ACTIVE                     — the identity is active and approved. Set
 *                                only when the voter-service decision is
 *                                APPROVED (or for admin accounts). Not set
 *                                by the registration flow.
 *
 *   FLAGGED_DUPLICATE          — a possible duplicate was detected; blocked
 *                                pending review. (Duplicate detection is in
 *                                V2 constraints; application-level scanning
 *                                is a future enhancement.)
 *
 *   REVOKED                    — withdrawn by the operator or by the holder;
 *                                not usable.
 * </pre>
 *
 * <p>The transition PENDING_EMAIL_VERIFICATION → EMAIL_VERIFIED is the only
 * one that happens inside identity-service. The transition EMAIL_VERIFIED →
 * ACTIVE is triggered by voter-service approval (via event or synchronous
 * call — see docs/identity-email-verification.md).
 *
 * <p>Existing rows at migration time are set to PENDING_EMAIL_VERIFICATION,
 * not ACTIVE. There is no historical data to prove any email was ever
 * verified, so ACTIVE cannot be assumed.
 */
public enum IdentityStatus {
    PENDING_EMAIL_VERIFICATION,
    EMAIL_VERIFIED,
    ACTIVE,
    FLAGGED_DUPLICATE,
    REVOKED
}