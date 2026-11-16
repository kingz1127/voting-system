package com.votingapp.election.candidate.service;//package com.votingapp.candidate.service;
//
//import com.votingapp.candidate.entity.Candidate;
//
//import java.util.List;
//import java.util.UUID;
//
//public interface CandidateService {
//
//    /**
//     * Register a new candidate. The registering Admin must have scope over
//     * the office, verified via auth-service. The candidate is created in
//     * PENDING status; approval is a separate Super Admin action.
//     *
//     * @param adminId the caller's user id (from X-User-Id header)
//     */
//    Candidate register(String name,
//                       UUID partyId,
//                       UUID officeId,
//                       UUID electionCycleId,
//                       String jurisdictionValue,
//                       String photoRef,
//                       String manifesto,
//                       UUID adminId);
//
//    Candidate findById(UUID id);
//
//    List<Candidate> listByOffice(UUID officeId);
//
//    /**
//     * Approved candidates only. Used by ballot-service.
//     */
//    List<Candidate> listApprovedByOffice(UUID officeId);
//
//    List<Candidate> listByElectionCycle(UUID electionCycleId);
//
//    List<Candidate> listByStatus(com.votingapp.candidate.enums.com.votingapp.election.candidate.enums.CandidateStatus status);
//}


import com.votingapp.election.candidate.entity.Candidate;
import com.votingapp.election.candidate.enums.CandidateStatus;

import java.util.List;
import java.util.UUID;

public interface CandidateService {

    Candidate register(String name,
                       UUID partyId,
                       UUID officeId,
                       UUID electionCycleId,
                       String jurisdictionValue,
                       String photoRef,
                       String manifesto,
                       UUID adminId);

    Candidate findById(UUID id);

    List<Candidate> listByOffice(UUID officeId);

    List<Candidate> listApprovedByOffice(UUID officeId);

    /** Filter by office and status (PENDING / APPROVED / REJECTED). */
    List<Candidate> listByOfficeAndStatus(UUID officeId, CandidateStatus status);

    List<Candidate> listByElectionCycle(UUID electionCycleId);

    List<Candidate> listByStatus(CandidateStatus status);
}