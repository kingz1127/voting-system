import { api } from './client';
import type { ElectionCycleResponse } from './types.hub';

export const electionAdminApi = {
  async list(): Promise<ElectionCycleResponse[]> {
    const { data } = await api.get<ElectionCycleResponse[]>('/elections');
    return data;
  },

  /**
   * SUPER_ADMIN only. IRREVERSIBLE: closes the election and WIPES its votes, tally, live results, candidates and
   * uploaded photos (the election record, with the closer and this reason, is kept and shown publicly).
   * Body is exactly {reason}: required, not blank, at most 500 characters.
   */
  async forceClose(electionCycleId: string, reason: string): Promise<ElectionCycleResponse> {
    const { data } = await api.post<ElectionCycleResponse>(`/elections/${electionCycleId}/force-close`, { reason });
    return data;
  },
};
