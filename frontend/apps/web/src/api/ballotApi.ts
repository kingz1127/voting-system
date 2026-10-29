import type { Ballot } from '@nv/shared';
import { api } from './client';

export const ballotApi = {
  /** GET /ballot/me?electionCycleId=<uuid> — VOTER only */
  async myBallot(electionCycleId: string): Promise<Ballot> {
    const { data } = await api.get<Ballot>('/ballot/me', {
      params: { electionCycleId },
    });
    return data;
  },
};