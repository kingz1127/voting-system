package com.votingapp.identity.repository;

import com.votingapp.identity.entity.IdentityRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface IdentityRegistrationRepository
        extends JpaRepository<IdentityRegistration, UUID> {

    Optional<IdentityRegistration> findByAppIdentityNumber(String appIdentityNumber);

    boolean existsByAppIdentityNumber(String appIdentityNumber);

    boolean existsByEmail(String email);

    @Query("""
            SELECT COUNT(i) > 0 FROM IdentityRegistration i
            WHERE LOWER(TRIM(i.fullName)) = LOWER(TRIM(:fullName))
              AND i.dateOfBirth = :dateOfBirth
            """)
    boolean existsByNormalizedNameAndDateOfBirth(
            @Param("fullName") String fullName,
            @Param("dateOfBirth") java.time.LocalDate dateOfBirth);
}