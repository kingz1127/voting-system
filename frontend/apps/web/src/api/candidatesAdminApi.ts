import { api } from './client';
import type { Candidate } from '@nv/shared';

/**
 * Admin-only candidate operations. Uses the same `/candidates` resource
 * as the regular candidateApi but adds approve/reject + status filter.
 */
export const candidatesAdminApi = {
  async listByStatus(officeId: string, status: string): Promise<Candidate[]> {
    const { data } = await api.get<Candidate[]>('/candidates', {
      params: { officeId, status },
    });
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

  async reject(id: string, reason: string): Promise<Candidate> {
    const { data } = await api.post<Candidate>(`/candidates/${id}/reject`, {
      reason,
    });
    return data;
  },
};