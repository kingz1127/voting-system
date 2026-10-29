import type { CastVoteRequest, CastVoteResponse } from '@nv/shared';
import { api } from './client';

export const voteApi = {
  /**
   * POST /votes.
   *
   * Caller is responsible for generating a unique `clientIdempotencyKey`
   * per submit action (not per click). See VoteConfirmPage.
   *
   * No automatic retry on network failure — the caller must decide based
   * on the error status. Documented in api-reference.md: the backend
   * does not yet honor clientIdempotencyKey, so a blind retry risks a
   * double-vote conflict on the (unlikely) chance the first request
   * reached the server.
   */
  async castVote(payload: CastVoteRequest): Promise<CastVoteResponse> {
    const { data } = await api.post<CastVoteResponse>('/votes', payload, {
      // 15s — this is a user-facing write, keep it shorter than the
      // default 30s so uncertainty (network hang) surfaces faster.
      timeout: 15_000,
    });
    return data;
  },
};