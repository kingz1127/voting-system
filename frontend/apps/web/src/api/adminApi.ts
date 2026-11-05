import type { AdminAssignment } from '@nv/shared';
import { api } from './client';

export interface CreateAssignmentPayload {
  adminId?: string;
  adminLoginId?: string;
  scopeType: 'OFFICE' | 'JURISDICTION';
  scopeValue: string;
  notes?: string;
}

export const adminApi = {
  /** GET /admin/assignments/{adminId} */
  async assignmentsFor(adminId: string): Promise<AdminAssignment[]> {
    const { data } = await api.get<AdminAssignment[]>(
      `/admin/assignments/${adminId}`,
    );
    return data;
  },

  /** POST /admin/assignments */
  async createAssignment(payload: CreateAssignmentPayload): Promise<AdminAssignment> {
    const { data } = await api.post<AdminAssignment>(
      '/admin/assignments',
      payload,
    );
    return data;
  },

  /** DELETE /admin/assignments/{assignmentId} -> 204 No Content */
  async deleteAssignment(assignmentId: string): Promise<void> {
    await api.delete(`/admin/assignments/${assignmentId}`);
  },

  /** GET /admin/assignments/{adminId}/has-scope */
  async checkScope(adminId: string, scopeType: 'OFFICE' | 'JURISDICTION', scopeValue: string): Promise<boolean> {
    const { data } = await api.get<{ hasScope: boolean }>(
      `/admin/assignments/${adminId}/has-scope`,
      { params: { scopeType, scopeValue } }
    );
    return data.hasScope;
  },
};