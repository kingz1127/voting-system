import type {
  PageResponse,
  PendingReviewItem,
  ReviewDecisionRequest,
  VoterProfile,
} from '@nv/shared';
import { api } from './client';

/**
 * Contract: docs/api-reference.md (Batch 11.3).
 *
 * Support dashboard is the only consumer today. All endpoints below
 * are ADMIN or SUPER_ADMIN only — the gateway/JWT enforces that.
 */
export const voterApi = {
  /** GET /voters/pending-review?page=&size= — paginated queue */
  async listPendingReview(
    page = 0,
    size = 20,
  ): Promise<PageResponse<PendingReviewItem>> {
    const { data } = await api.get<PageResponse<PendingReviewItem>>(
      '/voters/pending-review',
      { params: { page, size } },
    );
    return data;
  },

  /** POST /voters/{id}/decision — approve or reject */
  async decide(id: string, payload: ReviewDecisionRequest): Promise<VoterProfile> {
    const { data } = await api.post<VoterProfile>(
      `/voters/${id}/decision`,
      payload,
    );
    return data;
  },

  /** GET /voters/me — caller's own profile (VOTER only) */
  async me(): Promise<VoterProfile> {
    const { data } = await api.get<VoterProfile>('/voters/me');
    return data;
  },
};