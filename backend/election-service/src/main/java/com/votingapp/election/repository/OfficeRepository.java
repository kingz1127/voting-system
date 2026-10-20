package com.votingapp.election.repository;

import com.votingapp.common.enums.JurisdictionLevel;
import com.votingapp.common.enums.OfficeType;
import com.votingapp.election.entity.Office;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface OfficeRepository extends JpaRepository<Office, UUID> {

    List<Office> findByElectionCycle_Id(UUID electionCycleId);

    List<Office> findByJurisdictionLevelAndJurisdictionValue(
            JurisdictionLevel level, String value);

    /** Offices for a given election cycle and jurisdiction value. */
    @Query("""
            SELECT o FROM Office o
            JOIN FETCH o.electionCycle
            WHERE o.electionCycle.id = :electionCycleId
              AND o.jurisdictionValue = :jurisdictionValue
            """)
    List<Office> findByElectionCycleAndJurisdictionValue(
            @Param("electionCycleId") UUID electionCycleId,
            @Param("jurisdictionValue") String jurisdictionValue);

    /** Whether an office of this type already exists in the cycle for this jurisdiction. */
    boolean existsByElectionCycle_IdAndTypeAndJurisdictionValue(
            UUID electionCycleId, OfficeType type, String jurisdictionValue);
}