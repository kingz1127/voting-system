/**
 * Contract: docs/api-reference.md (Batch 11.3).
 * Fields mirror the election-service DTOs.
 */
export type ElectionStatus = 'SCHEDULED' | 'ACTIVE' | 'CLOSED';

export type OfficeType =
  | 'PRESIDENT'
  | 'GOVERNOR'
  | 'SENATOR'
  | 'HOUSE_OF_REPS'
  | 'CHAIRMAN'
  | 'COUNCILLOR';

export type JurisdictionLevel =
  | 'NATIONAL'
  | 'STATE'
  | 'SENATORIAL_DISTRICT'
  | 'FEDERAL_CONSTITUENCY'
  | 'LGA'
  | 'WARD';

export interface ElectionCycle {
  id: string;
  year: number;
  startDateTime: string; // ISO 8601
  endDateTime: string;   // ISO 8601
  status: ElectionStatus;
}

export interface Office {
  id: string;
  type: OfficeType;
  jurisdictionLevel: JurisdictionLevel;
  jurisdictionValue: string;
  electionCycleId: string;
}