/** Exact mirrors of backend DTOs. Sources: election/dto/ElectionCycleResponse, ballot/dto/BallotResponse, voter/dto/TurnoutStatsResponse */
import type { NigerianState } from '../constants/nigeria';

export type ElectionStatus = 'SCHEDULED' | 'ACTIVE' | 'CLOSED';
export type ClosureKind = 'SCHEDULED' | 'FORCED';

// GET /elections -> ElectionCycleResponse[]
export interface ElectionCycleResponse {
  id: string;
  year: number;
  startDateTime: string; // ISO Instant
  endDateTime: string;
  status: ElectionStatus;
  closedAt: string | null;
  closedBy: string | null;
  closeReason: string | null;
  closureKind: ClosureKind | null;
  createdAt: string;
  updatedAt: string;
}

export type OfficeType = 'PRESIDENT' | 'GOVERNOR' | 'SENATOR' | 'HOUSE_OF_REPS' | 'CHAIRMAN' | 'COUNCILLOR';

// GET /ballot/me?electionCycleId=<uuid>  (VOTER; 409 when profile is not APPROVED)
export interface CandidateOnBallot {
  candidateId: string;
  name: string;
  partyId: string;
}
export interface OfficeOnBallot {
  officeId: string;
  officeType: OfficeType;
  jurisdictionValue: string;
  hasVoted: boolean;
  candidates: CandidateOnBallot[];
}
export interface BallotResponse {
  electionCycleId: string;
  offices: OfficeOnBallot[];
}

// GET /voters/stats?state=&lga=
export interface TurnoutStatsResponse {
  state: NigerianState;
  lga: string | null;
  registeredCount: number;
  approvedCount: number;
  votedCount: number;
}
