import type { LiveResultsMessage } from '@nv/shared';
import { api } from './client';

export const liveResultsApi = {
  /** REST snapshot fallback when WS is unavailable */
  async snapshot(
    electionCycleId: string,
    officeId: string,
  ): Promise<LiveResultsMessage | null> {
    const { data } = await api.get<LiveResultsMessage | null>(
      `/live-results/${electionCycleId}/${officeId}/snapshot`,
    );
    return data;
  },
};