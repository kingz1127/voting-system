import type {
  ElectionStatus as _ElectionStatus,
  OfficeType as _OfficeType,
} from '../constants/enums';

// Re-export the canonical enums so `import { ElectionStatus } from '@nv/shared'`
// still works, while `shared/constants/enums.ts` remains the single source.
export type ElectionStatus = _ElectionStatus;
export type OfficeType = _OfficeType;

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
  startDateTime: string;
  endDateTime: string;
  status: ElectionStatus;
}

export interface Office {
  id: string;
  type: OfficeType;
  jurisdictionLevel: JurisdictionLevel;
  jurisdictionValue: string;
  electionCycleId: string;
}