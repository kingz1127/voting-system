import type { Party } from '@nv/shared';
import { api } from './client';

export const partyApi = {
  async list(): Promise<Party[]> {
    const { data } = await api.get<Party[]>('/parties');
    return data;
  },
};