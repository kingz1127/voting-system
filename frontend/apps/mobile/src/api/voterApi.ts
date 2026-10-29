import type {
  PageResponse,
  PendingReviewItem,
  ReviewDecisionRequest,
  VoterProfile,
} from '@nv/shared';
import { api } from './client';

export const voterApi = {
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

  async decide(id: string, payload: ReviewDecisionRequest): Promise<VoterProfile> {
    const { data } = await api.post<VoterProfile>(
      `/voters/${id}/decision`,
      payload,
    );
    return data;
  },

  async me(): Promise<VoterProfile> {
    const { data } = await api.get<VoterProfile>('/voters/me');
    return data;
  },
};