import type {
  Candidate,
  CandidateRegistrationRequest,
  CandidateRejectionRequest,
} from '@nv/shared';
import { api } from './client';

export const candidateApi = {
  /**
   * GET /candidates?officeId=<uuid>.
   * By default the backend returns only APPROVED candidates for ballot
   * display. Add `includeAll=true` for admin views — the flag is
   * documented in api-reference.md.
   */
  async listForOffice(officeId: string, includeAll = false): Promise<Candidate[]> {
    const { data } = await api.get<Candidate[]>('/candidates', {
      params: { officeId, includeAll: includeAll ? 'true' : undefined },
    });
    return data;
  },

  async register(payload: CandidateRegistrationRequest): Promise<Candidate> {
    const { data } = await api.post<Candidate>('/candidates', payload);
    return data;
  },

   async approve(id: string): Promise<Candidate> {
    const { data } = await api.post<Candidate>(
      `/candidates/${id}/approve`,
      {},
      { headers: { 'Content-Type': 'application/json' } },
    );
    return data;
  },

  async reject(id: string, payload: CandidateRejectionRequest): Promise<Candidate> {
    const { data } = await api.post<Candidate>(
      `/candidates/${id}/reject`,
      payload,
    );
    return data;
  },

  
};