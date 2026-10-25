package com.votingapp.common.events;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

/**
 * Payload of the `identity.issued` topic.
 *
 * <p>Published by identity-service when an identity transitions to
 * EMAIL_VERIFIED (i.e., the user has confirmed their email address). This
 * is the trigger for voter-service to move the voter application forward.
 *
 * <p>SECURITY: This event does NOT contain the email address, the full name,
 * the selfie reference, or any other PII beyond the App Identity Number.
 * Voter-service looks up the identity via the existing internal
 * /identity/{id} endpoint using the identityId carried here. This keeps
 * PII off the event bus.
 *
 * <p>The event is intentionally NOT published at registration time. Publishing
 * an "issued" event before email verification would let a rogue caller
 * claim an App Identity Number without controlling the associated email.
 */
public record IdentityIssuedEvent(
        UUID identityId,
        String appIdentityNumber,
        String trigger,
        Instant issuedAt
) {
    public IdentityIssuedEvent {
        Objects.requireNonNull(identityId, "identityId");
        Objects.requireNonNull(appIdentityNumber, "appIdentityNumber");
        Objects.requireNonNull(trigger, "trigger");
        Objects.requireNonNull(issuedAt, "issuedAt");
    }
}