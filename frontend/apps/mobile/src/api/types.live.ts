/** Exact mirrors of backend DTOs. Sources: tally/dto/TallyResponse, election/dto/OfficeResponse */
import type { OfficeType } from './types.hub';

// GET /tally/{officeId}?electionCycleId=<uuid>  (any authenticated user)
export interface CandidateTally {
  candidateId: string;
  count: number;
}
export interface TallyResponse {
  electionCycleId: string;
  officeId: string;
  candidates: CandidateTally[];
  generatedAt: string; // ISO Instant
}

export type JurisdictionLevel = 'NATIONAL' | 'STATE' | 'SENATORIAL_DISTRICT' | 'FEDERAL_CONSTITUENCY' | 'LGA' | 'WARD';

// GET /offices?electionCycleId=&jurisdictionLevel=
export interface OfficeResponse {
  id: string;
  electionCycleId: string;
  type: OfficeType;
  jurisdictionLevel: JurisdictionLevel;
  jurisdictionValue: string;
  createdAt: string;
  updatedAt: string;
}

/**
 * STOMP message on /topic/live-results/{electionCycleId}/{officeId}.
 * Shape taken from the validation in api/liveResultsSocket.ts: the server that
 * publishes it was not among the uploaded services, so it is not verified.
 */
export interface LiveCountMessage {
  candidateId: string;
  newCount: number;
  updatedAt: string;
}
