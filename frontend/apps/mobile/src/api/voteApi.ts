import type { CastVoteRequest, CastVoteResponse } from '@nv/shared';
import { api } from './client';

export const voteApi = {
  /**
   * POST /votes.
   *
   * 15s timeout — shorter than the default 30s, so network uncertainty
   * surfaces quickly. The caller must not auto-retry on timeout: the
   * backend does not yet honor clientIdempotencyKey (see api-reference.md),
   * so a blind retry risks a 409 if the first request reached the server.
   */
  async castVote(payload: CastVoteRequest): Promise<CastVoteResponse> {
    const { data } = await api.post<CastVoteResponse>('/votes', payload, {
      timeout: 15_000,
    });
    return data;
  },
};