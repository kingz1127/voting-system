import type { AdminAssignment } from '@nv/shared';
import { api } from './client';

export const adminApi = {
  async assignmentsFor(adminId: string): Promise<AdminAssignment[]> {
    const { data } = await api.get<AdminAssignment[]>(
      `/admin/assignments/${adminId}`,
    );
    return data;
  },

  async createAssignment(payload: {
    adminId: string;
    scopeType: 'OFFICE' | 'JURISDICTION';
    scopeValue: string;
  }): Promise<AdminAssignment> {
    const { data } = await api.post<AdminAssignment>(
      '/admin/assignments',
      payload,
    );
    return data;
  },

  async deleteAssignment(id: string): Promise<void> {
    await api.delete(`/admin/assignments/${id}`);
  },
};