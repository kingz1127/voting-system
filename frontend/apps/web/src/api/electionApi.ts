import type { ElectionCycle, Office } from '@nv/shared';
import { api } from './client';

export const electionApi = {
  async listCycles(): Promise<ElectionCycle[]> {
    const { data } = await api.get<ElectionCycle[]>('/elections');
    return data;
  },

  async getCycle(id: string): Promise<ElectionCycle> {
    const { data } = await api.get<ElectionCycle>(`/elections/${id}`);
    return data;
  },

  async listOffices(params: {
    electionCycleId?: string;
    jurisdictionLevel?: string;
    jurisdictionValue?: string;
  }): Promise<Office[]> {
    const { data } = await api.get<Office[]>('/offices', { params });
    return data;
  },
};