import { api } from './client';
import type { ChainEntry } from '../utils/chainVerify';

/** Mirrors tally-service TallyChainPageResponse / ReceiptStatusResponse. */
export interface ChainPage {
  electionCycleId: string;
  officeId: string;
  afterSequence: number;
  entries: ChainEntry[];
  hasMore: boolean;
  totalEntries: number;
  headSequence: number;
  headHash: string;
  exportedAt: string;
}

export type ChainResult =
  | { kind: 'ok'; page: ChainPage }
  /** 403: the audit chain is published when the election closes. */
  | { kind: 'notClosed' }
  /** 410: the election was force-closed and its tally withdrawn. */
  | { kind: 'withdrawn' };

export type ReceiptResult = { kind: 'ok'; counted: boolean } | { kind: 'withdrawn' };

export const auditApi = {
  async chain(officeId: string, electionCycleId: string, afterSequence: number, limit: number): Promise<ChainResult> {
    const res = await api.get<ChainPage>(`/tally/${officeId}/chain`, {
      params: { electionCycleId, afterSequence, limit },
      timeout: 60_000,
      validateStatus: (s) => s === 200 || s === 403 || s === 410,
    });
    if (res.status === 403) return { kind: 'notClosed' };
    if (res.status === 410) return { kind: 'withdrawn' };
    return { kind: 'ok', page: res.data };
  },

  async receipt(ballotToken: string, electionCycleId: string): Promise<ReceiptResult> {
    const res = await api.get<{ counted: boolean }>(`/tally/receipts/${ballotToken}`, {
      params: { electionCycleId },
      validateStatus: (s) => s === 200 || s === 410,
    });
    return res.status === 410 ? { kind: 'withdrawn' } : { kind: 'ok', counted: res.data.counted };
  },
};
