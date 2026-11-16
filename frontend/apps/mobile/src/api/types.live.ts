/** Exact mirrors of backend DTOs. Sources: tally/dto/TallyResponse, election/dto/OfficeResponse, live-results broadcast payloads */
import type { OfficeType } from './types.hub';

// GET /tally/{officeId}?electionCycleId=<uuid>  (used by the Audit tab, not by Live Results)
export interface CandidateTally {
  candidateId: string;
  count: number;
}
export interface TallyResponse {
  electionCycleId: string;
  officeId: string;
  candidates: CandidateTally[];
  generatedAt: string;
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
 * live-results-service payloads (verified against its source):
 *  - GET  /live-results/{cycleId}/{officeId}/snapshot  -> 200 | 404 | 410
 *  - STOMP /topic/live-results/{cycleId}/{officeId}    (race updates)
 *  - STOMP /topic/live-results/{cycleId}               (cycle events: wiped, closed)
 */
export interface LiveMessage {
  electionCycleId: string;
  officeId?: string;
  resultsVisible?: boolean;
  /** Full list of counts (a complete snapshot, not a delta). Present only when resultsVisible. */
  candidates?: CandidateTally[];
  chainHash?: string;
  updatedAt?: string;
  message?: string;
  /** Force-closed: everything was withdrawn. */
  wiped?: boolean;
  reason?: string;
  /** Cycle topic only: the election closed by itself. */
  closed?: boolean;
  retentionEndsAt?: string;
}
