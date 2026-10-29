import type { ElectionCycle } from '@nv/shared';
import { api } from './client';

export const electionApi = {
  async listCycles(): Promise<ElectionCycle[]> {
    const { data } = await api.get<ElectionCycle[]>('/elections');
    return data;
  },
};