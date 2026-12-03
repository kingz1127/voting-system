import type { LiveResultsMessage } from '@nv/shared';
import { api } from './client';
import { isAxiosError } from 'axios';

export interface LiveResultsSnapshotPayload {
  electionCycleId: string;
  officeId: string;
  candidates?: Array<{ candidateId: string; count: number }>;
  chainHash?: string;
  currentHash?: string;
  updatedAt: string;
  resultsVisible?: boolean;
  message?: string;
  // Legacy single-candidate fallback
  candidateId?: string;
  newCount?: number;
}

export interface NormalizedLiveSnapshot {
  resultsVisible: boolean;
  message?: string;
  updatedAt: string;
  entries: LiveResultsMessage[];
}

export function normalizeLivePayload(
  raw: LiveResultsSnapshotPayload,
): NormalizedLiveSnapshot {
  if (raw.resultsVisible === false) {
    return {
      resultsVisible: false,
      message: raw.message ?? 'Results will be published when the election closes',
      updatedAt: raw.updatedAt,
      entries: [],
    };
  }

  const currentHash = raw.currentHash ?? raw.chainHash ?? '';

  if (Array.isArray(raw.candidates)) {
    return {
      resultsVisible: true,
      updatedAt: raw.updatedAt,
      entries: raw.candidates.map((c) => ({
        electionCycleId: raw.electionCycleId,
        officeId: raw.officeId,
        candidateId: c.candidateId,
        newCount: c.count,
        currentHash,
        updatedAt: raw.updatedAt,
      })),
    };
  }

  if (typeof raw.candidateId === 'string' && typeof raw.newCount === 'number') {
    return {
      resultsVisible: true,
      updatedAt: raw.updatedAt,
      entries: [
        {
          electionCycleId: raw.electionCycleId,
          officeId: raw.officeId,
          candidateId: raw.candidateId,
          newCount: raw.newCount,
          currentHash,
          updatedAt: raw.updatedAt,
        },
      ],
    };
  }

  return { resultsVisible: true, updatedAt: raw.updatedAt, entries: [] };
}

export const liveResultsApi = {
  /** REST snapshot fallback when WS is unavailable */
  async snapshot(
    electionCycleId: string,
    officeId: string,
  ): Promise<NormalizedLiveSnapshot | null> {
    try {
      const { data } = await api.get<LiveResultsSnapshotPayload | null>(
        `/live-results/${electionCycleId}/${officeId}/snapshot`,
      );
      return data ? normalizeLivePayload(data) : null;
    } catch (err) {
      if (isAxiosError(err) && (err.response?.status === 404 || err.response?.status === 410)) {
        return null;
      }
      throw err;
    }
  },
};
