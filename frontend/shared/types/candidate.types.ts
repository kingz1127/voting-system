
export type com.votingapp.election.candidate.enums.CandidateStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export interface Candidate {
  id: string;
  name: string;
  partyId: string;
  officeId: string;
  electionCycleId: string;        // ← was missing; backend sends it
  jurisdictionValue: string;
  photoRef?: string | null;
  manifesto?: string | null;
  status: com.votingapp.election.candidate.enums.CandidateStatus;
  registeredByAdminId: string | null;   // ← backend can send null
  approvedByAdminId: string | null;     // ← was missing
  approvedAt: string | null;            // ← was missing
  rejectionReason: string | null;       // ← was missing
  createdAt: string;                    // ← was missing
  updatedAt: string;                    // ← was missing
}

/**
 * POST /candidates (ADMIN, scoped).
 * Backend enforces that the admin's scope matches the office's jurisdiction
 * (via internal /admin/assignments/{adminId}/has-scope). If it doesn't,
 * the request 403s and the form shows the backend detail verbatim.
 */
export interface CandidateRegistrationRequest {
  name: string;
  partyId: string;
  officeId: string;
  electionCycleId: string;        // ← was missing; backend requires it
  jurisdictionValue: string;
  photoRef?: string | null;
  manifesto?: string | null;
}

export interface CandidateRejectionRequest {
  reason: string;
}