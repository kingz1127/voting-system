import { api } from './client';
import type { ElectionCycleResponse } from './types.hub';
import { STEP_UP_ACTION } from '../utils/forceClose';

export const electionAdminApi = {
  async list(): Promise<ElectionCycleResponse[]> {
    const { data } = await api.get<ElectionCycleResponse[]>('/elections');
    return data;
  },

  /**
   * Step 1 of a force-close: re-enter the Super Admin password. auth-service checks it (5 wrong tries per 15 minutes
   * then it refuses) and returns a 2-minute token valid only for THIS election and THIS user. The password is sent
   * to auth-service only; it never reaches election-service.
   */
  async stepUp(password: string, electionCycleId: string): Promise<{ stepUpToken: string; expiresAt: string }> {
    const { data } = await api.post<{ stepUpToken: string; expiresAt: string }>('/auth/step-up', {
      password,
      action: STEP_UP_ACTION,
      resourceId: electionCycleId,
    });
    return data;
  },

  /**
   * Step 2. SUPER_ADMIN only. IRREVERSIBLE: closes the election and WIPES its votes, tally, live results, candidates
   * and uploaded photos (the election record, with the closer and this reason, is kept and shown publicly).
   * Body is exactly {reason}: required, not blank, at most 500 characters. Needs the step-up token header.
   */
  async forceClose(electionCycleId: string, reason: string, stepUpToken: string): Promise<ElectionCycleResponse> {
    const { data } = await api.post<ElectionCycleResponse>(
      `/elections/${electionCycleId}/force-close`,
      { reason },
      { headers: { 'X-Step-Up-Token': stepUpToken } },
    );
    return data;
  },
};
