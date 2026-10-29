/**
 * Contract: GET /tally/{officeId}?electionCycleId=<uuid> (api-reference.md).
 * Aggregates only — the backend never returns individual votes here.
 */
export interface TallyCandidateCount {
  candidateId: string;
  count: number;
}

export interface Tally {
  officeId: string;
  electionCycleId: string;
  candidates: TallyCandidateCount[];
  totalVotes: number;
  lastUpdated: string; // ISO 8601
}