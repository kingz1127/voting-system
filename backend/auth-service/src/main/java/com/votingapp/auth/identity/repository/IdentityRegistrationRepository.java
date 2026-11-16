package com.votingapp.auth.identity.repository;

import com.votingapp.auth.identity.entity.IdentityRegistration;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.votingapp.auth.identity.enums.IdentityStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.util.Collection;
import java.util.List;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

public interface IdentityRegistrationRepository extends JpaRepository<IdentityRegistration, UUID> {
    Optional<IdentityRegistration> findByAppIdentityNumber(String appIdentityNumber);
    boolean existsByAppIdentityNumber(String appIdentityNumber);
    boolean existsByEmail(String email);

    @Query("SELECT COUNT(i) > 0 FROM IdentityRegistration i WHERE LOWER(TRIM(i.fullName)) = LOWER(TRIM(:fullName)) AND i.dateOfBirth = :dateOfBirth")
    boolean existsByNormalizedNameAndDateOfBirth(@Param("fullName") String fullName, @Param("dateOfBirth") LocalDate dateOfBirth);

    @Query("""
            SELECT i FROM IdentityRegistration i
            WHERE i.status IN :statuses
              AND (LOWER(i.fullName) LIKE :q
                   OR LOWER(i.email) LIKE :q
                   OR LOWER(COALESCE(i.appIdentityNumber, '')) LIKE :q)
            """)
    Page<IdentityRegistration> search(@Param("statuses") Collection<IdentityStatus> statuses,
                                      @Param("q") String q,
                                      Pageable pageable);

    @Query("SELECT i.status AS status, COUNT(i) AS total FROM IdentityRegistration i GROUP BY i.status")
    List<StatusCount> countByStatus();

    interface StatusCount {
        IdentityStatus getStatus();
        long getTotal();
    }
}