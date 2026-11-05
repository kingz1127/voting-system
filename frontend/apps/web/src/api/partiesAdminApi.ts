import { api } from './client';
import type { Party } from '@nv/shared';

export interface CreatePartyRequest {
  name: string;
  abbreviation: string;
  logoRef?: string;
}

export const partiesAdminApi = {
  async create(payload: CreatePartyRequest): Promise<Party> {
    const { data } = await api.post<Party>('/parties', payload);
    return data;
  },
};