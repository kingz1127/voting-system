import type { AdminAssignment } from '@nv/shared';
import { api } from './client';

export const adminApi = {
  async assignmentsFor(adminId: string): Promise<AdminAssignment[]> {
    const { data } = await api.get<AdminAssignment[]>(
      `/admin/assignments/${adminId}`,
    );
    return data;
  },
};