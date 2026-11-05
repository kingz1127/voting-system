import { api } from './client';

export interface AdminScope {
  assignmentId: string;
  scopeType: 'OFFICE' | 'JURISDICTION';
  scopeValue: string;
  assignedAt: string;
  notes?: string;
}

export interface AdminUser {
  userId: string;
  loginId: string;
  email: string;
  status: string;
  firstLoginCompleted: boolean;
  activeScopes: AdminScope[];
  createdAt: string;
  updatedAt: string;
}

export interface InviteAdminRequest {
  email: string;
  scopeType: 'OFFICE' | 'JURISDICTION';
  scopeValue: string;
  notes?: string;
}

export interface InviteAdminResponse {
  userId: string;
  email: string;
  scopeType: string;
  scopeValue: string;
  createdAt: string;
  tempPasswordExpiresAt: string;
  message: string;
}

export const adminUsersApi = {
  async list(): Promise<AdminUser[]> {
    const { data } = await api.get<AdminUser[]>('/admin/users');
    return data;
  },

  async get(userId: string): Promise<AdminUser> {
    const { data } = await api.get<AdminUser>(`/admin/users/${userId}`);
    return data;
  },

  async invite(payload: InviteAdminRequest): Promise<InviteAdminResponse> {
    const { data } = await api.post<InviteAdminResponse>(
      '/admin/users/invite',
      payload,
    );
    return data;
  },

  async suspend(userId: string): Promise<void> {
    await api.delete(`/admin/users/${userId}`);
  },

  async reactivate(userId: string): Promise<void> {
    await api.post(`/admin/users/${userId}/reactivate`);
  },
};