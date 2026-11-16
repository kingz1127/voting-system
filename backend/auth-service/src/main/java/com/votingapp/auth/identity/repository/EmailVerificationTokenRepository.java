package com.votingapp.auth.identity.repository;

import com.votingapp.auth.identity.entity.EmailVerificationToken;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

public interface EmailVerificationTokenRepository extends JpaRepository<EmailVerificationToken, UUID> {
    @Query("SELECT t FROM EmailVerificationToken t WHERE t.identity.id = :identityId AND t.consumedAt IS NULL")
    Optional<EmailVerificationToken> findActiveForIdentity(@Param("identityId") UUID identityId);

    @Query("SELECT COUNT(t) FROM EmailVerificationToken t WHERE t.identity.id = :identityId AND t.createdAt >= :since")
    long countRecentIssues(@Param("identityId") UUID identityId, @Param("since") Instant since);
}