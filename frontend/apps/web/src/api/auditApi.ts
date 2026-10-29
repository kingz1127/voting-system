import type { AuditEntry, PageResponse } from '@nv/shared';
import { api } from './client';

export const auditApi = {
  async list(params: {
    page?: number;
    size?: number;
    actionType?: string;
    actorId?: string;
  }): Promise<PageResponse<AuditEntry>> {
    const { data } = await api.get<PageResponse<AuditEntry>>('/audit', { params });
    return data;
  },
};