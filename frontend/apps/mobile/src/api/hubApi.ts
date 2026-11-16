import { api } from './client';
import type { VoterProfileResponse } from './types.registration';
import type { BallotResponse, ElectionCycleResponse, TurnoutStatsResponse } from './types.hub';

export const hubApi = {
  async me(): Promise<VoterProfileResponse> {
    const { data } = await api.get<VoterProfileResponse>('/voters/me');
    return data;
  },
  async elections(): Promise<ElectionCycleResponse[]> {
    const { data } = await api.get<ElectionCycleResponse[]>('/elections');
    return data;
  },
  async ballot(electionCycleId: string): Promise<BallotResponse> {
    const { data } = await api.get<BallotResponse>('/ballot/me', { params: { electionCycleId } });
    return data;
  },
  async turnout(state: string, lga?: string): Promise<TurnoutStatsResponse> {
    const { data } = await api.get<TurnoutStatsResponse>('/voters/stats', { params: { state, lga } });
    return data;
  },
};
