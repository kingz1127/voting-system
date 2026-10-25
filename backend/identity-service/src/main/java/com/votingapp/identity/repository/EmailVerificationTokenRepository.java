package com.votingapp.identity.repository;

import com.votingapp.identity.entity.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface EmailVerificationTokenRepository
        extends JpaRepository<EmailVerificationToken, UUID> {

    /**
     * The currently-active (unconsumed) token for an identity. The partial
     * unique index enforces at most one per identity.
     */
    @Query("""
            SELECT t FROM EmailVerificationToken t
            WHERE t.identity.id = :identityId
              AND t.consumedAt IS NULL
            """)
    Optional<EmailVerificationToken> findActiveForIdentity(
            @Param("identityId") UUID identityId);

    /**
     * Count of tokens created for an identity since a given instant.
     * Used for resend rate limiting (default: at most 3 issues per hour).
     */
    @Query("""
            SELECT COUNT(t) FROM EmailVerificationToken t
            WHERE t.identity.id = :identityId
              AND t.createdAt >= :since
            """)
    long countRecentIssues(
            @Param("identityId") UUID identityId,
            @Param("since") java.time.Instant since);
}