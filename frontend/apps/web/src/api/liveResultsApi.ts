import type { LiveResultsMessage } from '@nv/shared';
import { api } from './client';
import { isAxiosError } from 'axios';

export const liveResultsApi = {
  /** REST snapshot fallback when WS is unavailable */
  async snapshot(
    electionCycleId: string,
    officeId: string,
  ): Promise<LiveResultsMessage | null> {
    try {
      const { data } = await api.get<LiveResultsMessage | null>(
        `/live-results/${electionCycleId}/${officeId}/snapshot`,
      );
      return data;
    } catch (err) {
      if (isAxiosError(err) && (err.response?.status === 404 || err.response?.status === 410)) {
        // 404 = no snapshot yet / retention window ended; 410 = force-closed (wiped)
        return null;
      }
      throw err;
    }
  },
};