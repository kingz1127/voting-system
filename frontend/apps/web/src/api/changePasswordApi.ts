import { api } from './client';

export const changePasswordApi = {
  async changePassword(payload: {
    currentPassword: string;
    newPassword: string;
  }): Promise<void> {
    // Swagger: POST /auth/change-password → 204 No Content on success.
    // 400 if currentPassword doesn't match.
    await api.post('/auth/change-password', payload);
  },
};