import { api } from './client';
import type { ElectionCycle } from '@nv/shared';

export interface CreateCycleRequest {
  year: number;
  startDateTime: string; // ISO 8601
  endDateTime: string;   // ISO 8601
}

export const electionsAdminApi = {
  async create(payload: CreateCycleRequest): Promise<ElectionCycle> {
    const { data } = await api.post<ElectionCycle>('/elections', payload);
    return data;
  },

  async forceClose(id: string, reason: string): Promise<ElectionCycle> {
    const { data } = await api.post<ElectionCycle>(
      `/elections/${id}/force-close`,
      { reason },
    );
    return data;
  },
};