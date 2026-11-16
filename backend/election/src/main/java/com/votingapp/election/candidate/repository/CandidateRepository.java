package com.votingapp.election.candidate.repository;

import com.votingapp.election.candidate.entity.Candidate;
import com.votingapp.election.candidate.enums.CandidateStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.UUID;

public interface CandidateRepository extends JpaRepository<Candidate, UUID> {

    List<Candidate> findByOfficeId(UUID officeId);

    List<Candidate> findByOfficeIdAndStatus(UUID officeId, CandidateStatus status);

    List<Candidate> findByElectionCycleId(UUID electionCycleId);

    List<Candidate> findByStatus(CandidateStatus status);

    /**
     * Whether a candidate with the given name, party, and office already exists
     * in the cycle. Used to prevent duplicate registrations before hitting the
     * database unique constraint.
     */


    boolean existsByElectionCycleIdAndOfficeIdAndPartyIdAndNameIgnoreCaseAndStatusNot(
            UUID electionCycleId,
            UUID officeId,
            UUID partyId,
            String name,
            CandidateStatus status);

    /**
     * Force-close wipe: removes every candidate of the cycle (any status).
     * Callers must read the photo refs BEFORE calling this.
     */
    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("DELETE FROM Candidate c WHERE c.electionCycleId = :cycleId")
    int deleteAllByElectionCycle(@Param("cycleId") UUID cycleId);
}
