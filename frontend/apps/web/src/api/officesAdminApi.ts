import { api } from './client';
import type { Office } from '@nv/shared';

export interface CreateOfficeRequest {
  electionCycleId: string;
  type: 'PRESIDENT' | 'GOVERNOR' | 'SENATOR' | 'HOUSE_OF_REPS' | 'CHAIRMAN' | 'COUNCILLOR';
  jurisdictionLevel: 'NATIONAL' | 'STATE' | 'SENATORIAL_DISTRICT' | 'FEDERAL_CONSTITUENCY' | 'LGA' | 'WARD';
  jurisdictionValue: string;
}

export const officesAdminApi = {
  async create(payload: CreateOfficeRequest): Promise<Office> {
    const { data } = await api.post<Office>('/offices', payload);
    return data;
  },
};