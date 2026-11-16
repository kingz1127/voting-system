import { api } from './client';
import type { JurisdictionLevel, OfficeResponse, TallyResponse } from './types.live';

export const liveApi = {
  async tally(officeId: string, electionCycleId: string): Promise<TallyResponse> {
    const { data } = await api.get<TallyResponse>(`/tally/${officeId}`, { params: { electionCycleId } });
    return data;
  },
  async offices(electionCycleId: string, jurisdictionLevel?: JurisdictionLevel): Promise<OfficeResponse[]> {
    const { data } = await api.get<OfficeResponse[]>('/offices', { params: { electionCycleId, jurisdictionLevel } });
    return data;
  },
};
