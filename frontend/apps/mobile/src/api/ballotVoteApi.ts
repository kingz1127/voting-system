import { api } from './client';
import type { CandidateResponse, PartyResponse, VoteCastRequest, VoteCastResponse } from './types.ballot';

export const ballotVoteApi = {
  async parties(): Promise<PartyResponse[]> {
    const { data } = await api.get<PartyResponse[]>('/parties');
    return data;
  },

  /**
   * status=APPROVED is required: without it the backend returns candidates in
   * every status (PENDING/REJECTED included). The old `includeAll` param is not
   * recognised by the backend.
   */
  async candidates(officeId: string): Promise<CandidateResponse[]> {
    const { data } = await api.get<CandidateResponse[]>('/candidates', { params: { officeId, status: 'APPROVED' } });
    return data;
  },

  /**
   * Short timeout so network uncertainty surfaces fast. NEVER auto-retry:
   * on timeout the caller must re-check GET /ballot/me (hasVoted) instead.
   */
  async castVote(body: VoteCastRequest, geoPass?: string | null): Promise<VoteCastResponse> {
    // X-Geo-Pass is required by the server while location checks are enforced.
    const headers = geoPass ? { 'X-Geo-Pass': geoPass } : undefined;
    const { data } = await api.post<VoteCastResponse>('/votes', body, { timeout: 15_000, headers });
    return data;
  },
};
