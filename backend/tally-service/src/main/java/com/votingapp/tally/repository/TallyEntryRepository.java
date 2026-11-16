package com.votingapp.tally.repository;

import com.votingapp.tally.entity.TallyEntry;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public interface TallyEntryRepository extends JpaRepository<TallyEntry, UUID> {

    Optional<TallyEntry> findFirstByElectionCycleIdAndOfficeIdOrderBySequenceNumberDesc(
            UUID electionCycleId, UUID officeId);

    @Query("""
            SELECT t FROM TallyEntry t
            WHERE t.electionCycleId = :electionCycleId
              AND t.officeId = :officeId
            ORDER BY t.sequenceNumber ASC
            """)
    List<TallyEntry> findChainByElectionAndOffice(
            @Param("electionCycleId") UUID electionCycleId,
            @Param("officeId") UUID officeId);

    List<TallyEntry> findByElectionCycleIdAndOfficeId(
            UUID electionCycleId, UUID officeId);

    /** Force-close wipe: removes the whole hash chain of the cycle. */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM TallyEntry t WHERE t.electionCycleId = :cycleId")
    int deleteAllByElectionCycle(@Param("cycleId") UUID cycleId);

    /** Offices that have at least one counted vote in the cycle. */
    @Query("SELECT DISTINCT t.officeId FROM TallyEntry t WHERE t.electionCycleId = :cycleId")
    List<UUID> findDistinctOfficeIds(@Param("cycleId") UUID cycleId);
}
