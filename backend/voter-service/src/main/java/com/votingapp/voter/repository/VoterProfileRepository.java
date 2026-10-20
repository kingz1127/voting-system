package com.votingapp.voter.repository;

import com.votingapp.common.enums.NigerianState;
import com.votingapp.voter.entity.VoterProfile;
import com.votingapp.voter.enums.VerificationStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface VoterProfileRepository extends JpaRepository<VoterProfile, UUID> {

    Optional<VoterProfile> findByUserId(UUID userId);

    Optional<VoterProfile> findByAppIdentityNumber(String appIdentityNumber);

    boolean existsByUserId(UUID userId);

    boolean existsByAppIdentityNumber(String appIdentityNumber);

    /** Paginated queue of pending applications for Admin review. */
    Page<VoterProfile> findByVerificationStatusOrderByCreatedAtAsc(
            VerificationStatus status, Pageable pageable);

    /**
     * Approved voters in a state, ordered by name. Used by
     * VoterProfileService.listApprovedByState.
     */
    List<VoterProfile> findByRegisteredStateAndVerificationStatusOrderByFullNameAsc(
            NigerianState state, VerificationStatus status);

    /**
     * Approved voters in a specific LGA, ordered by name. Used by
     * VoterProfileService.listApprovedByStateAndLga.
     */
    List<VoterProfile> findByRegisteredStateAndRegisteredLgaAndVerificationStatusOrderByFullNameAsc(
            NigerianState state, String lga, VerificationStatus status);

    /** Total approved voters in a state (for turnout stats). */
    @Query("SELECT COUNT(v) FROM VoterProfile v " +
            "WHERE v.verificationStatus = 'APPROVED' AND v.registeredState = :state")
    long countApprovedByState(@Param("state") NigerianState state);

    /** Total approved voters in a state + LGA. */
    @Query("SELECT COUNT(v) FROM VoterProfile v " +
            "WHERE v.verificationStatus = 'APPROVED' " +
            "AND v.registeredState = :state " +
            "AND v.registeredLga = :lga")
    long countApprovedByStateAndLga(@Param("state") NigerianState state,
                                    @Param("lga") String lga);

    /** Total registered voters (any status) in a state. */
    @Query("SELECT COUNT(v) FROM VoterProfile v " +
            "WHERE v.registeredState = :state")
    long countAllByState(@Param("state") NigerianState state);

    /** Total registered voters (any status) in a state + LGA. */
    @Query("SELECT COUNT(v) FROM VoterProfile v " +
            "WHERE v.registeredState = :state AND v.registeredLga = :lga")
    long countAllByStateAndLga(@Param("state") NigerianState state,
                               @Param("lga") String lga);
}