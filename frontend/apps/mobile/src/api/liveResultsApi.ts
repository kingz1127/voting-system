import type { LiveResultsMessage } from '@nv/shared';
import { api } from './client';

export const liveResultsApi = {
  async snapshot(electionCycleId: string, officeId: string): Promise<LiveResultsMessage | null> {
    const { data } = await api.get<LiveResultsMessage | null>(
      `/live-results/${electionCycleId}/${officeId}/snapshot`,
    );
    return data;
  },
};