import { api } from './client';
import type { JurisdictionLevel, LiveMessage, OfficeResponse, TallyResponse } from './types.live';

export type SnapshotResult =
  | { kind: 'ok'; data: LiveMessage }
  /** 404: nothing counted yet, or the retention window ended. */
  | { kind: 'none' }
  /** 410: the election was force-closed and its results withdrawn. */
  | { kind: 'wiped'; data: LiveMessage };

export const liveApi = {
  async snapshot(electionCycleId: string, officeId: string): Promise<SnapshotResult> {
    const res = await api.get<LiveMessage>(`/live-results/${electionCycleId}/${officeId}/snapshot`, {
      validateStatus: (s) => s === 200 || s === 404 || s === 410,
    });
    if (res.status === 404) return { kind: 'none' };
    if (res.status === 410) return { kind: 'wiped', data: res.data };
    return { kind: 'ok', data: res.data };
  },

  async offices(electionCycleId: string, jurisdictionLevel?: JurisdictionLevel): Promise<OfficeResponse[]> {
    const { data } = await api.get<OfficeResponse[]>('/offices', { params: { electionCycleId, jurisdictionLevel } });
    return data;
  },

  /** Hash-chain tally (open to any signed-in user). Used by the Audit tab. */
  async tally(officeId: string, electionCycleId: string): Promise<TallyResponse> {
    const { data } = await api.get<TallyResponse>(`/tally/${officeId}`, { params: { electionCycleId } });
    return data;
  },
};
