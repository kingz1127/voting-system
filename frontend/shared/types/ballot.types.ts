import type { OfficeType } from './election.types';

/**
 * Contract: GET /ballot/me?electionCycleId=<uuid>.
 *
 * IMPORTANT (per api-reference.md): the backend currently returns an
 * EMPTY `candidates` array for every office because candidate-service
 * integration is deferred. The UI must render offices with an honest
 * "No approved candidates yet" state — not hide the office, not fake
 * candidates.
 */
export interface BallotCandidate {
  id: string;
  name: string;
  partyId: string;
  partyName?: string;   // present when the backend joins party data
  photoRef?: string;    // s3:// URL when available
}

export interface BallotOffice {
  officeId: string;
  officeType: OfficeType;
  jurisdictionValue: string;
  hasVoted: boolean;
  candidates: BallotCandidate[];
}

export interface Ballot {
  electionCycleId: string;
  offices: BallotOffice[];
}