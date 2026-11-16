/** Exact mirrors of backend DTOs. Sources: election/dto/PartyResponse, election/candidate/dto/CandidateResponse, ballot/dto/Vote*.java */

// GET /parties
export interface PartyResponse {
  id: string;
  name: string;
  abbreviation: string;
  logoRef: string | null;
  createdAt: string;
}

export type CandidateStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

// GET /candidates?officeId=<uuid>&status=APPROVED
export interface CandidateResponse {
  id: string;
  name: string;
  partyId: string;
  officeId: string;
  electionCycleId: string;
  jurisdictionValue: string;
  photoRef: string | null;
  manifesto: string | null;
  status: CandidateStatus;
  registeredByAdminId: string | null;
  approvedByAdminId: string | null;
  approvedAt: string | null;
  rejectionReason: string | null;
  createdAt: string;
  updatedAt: string;
}

// POST /votes (201)
export interface VoteCastRequest {
  electionCycleId: string;
  officeId: string;
  candidateId: string;
  clientIdempotencyKey?: string;
}
export interface VoteCastResponse {
  ballotToken: string; // receipt; NOT linked to identity or choice
  castAt: string;
  message: string;
}
