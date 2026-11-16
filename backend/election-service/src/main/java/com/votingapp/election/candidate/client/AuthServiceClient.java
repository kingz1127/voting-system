package com.votingapp.election.candidate.client;

import java.util.UUID;

/**
 * Client for auth-service's admin-scope endpoints.
 *
 * The candidate-service needs to know: "is this ADMIN allowed to register
 * candidates for this OFFICE?" That is determined by auth-service, which
 * owns the admin_assignment table.
 *
 * Fail-closed policy: if auth-service returns an unexpected response, times
 * out, or is unreachable, the client returns false. An admin who cannot be
 * verified as scoped to an office cannot register candidates for it. This
 * is a deliberate safety choice — better to block a legitimate admin than
 * to allow an unscoped one.
 */
public interface AuthServiceClient {

    /**
     * Whether the given admin has an active assignment to the given office.
     *
     * @return true if the admin is scoped to the office; false if not, or if
     *         the check could not be performed
     */
    boolean hasOfficeScope(UUID adminId, UUID officeId);
}