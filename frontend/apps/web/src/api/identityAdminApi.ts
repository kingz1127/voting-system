import { api } from './client';

export type IdentityStatus =
  | 'PENDING_EMAIL_VERIFICATION'
  | 'EMAIL_VERIFIED'
  | 'ACTIVE'
  | 'FLAGGED_DUPLICATE'
  | 'REVOKED';

export interface AdminIdentity {
  id: string;
  appIdentityNumber: string | null;
  fullName: string;
  dateOfBirth: string;
  email: string;
  stateOfOrigin: string;
  lgaOfOrigin: string;
  stateOfResidence: string;
  status: IdentityStatus;
  createdAt: string;
  emailVerifiedAt: string | null;
  emailVerificationAttempts: number;
  reviewNote: string | null;
  reviewedBy: string | null;
  reviewedAt: string | null;
}

export interface AdminIdentityPage {
  items: AdminIdentity[];
  page: number;
  size: number;
  totalItems: number;
  totalPages: number;
  countsByStatus: Record<IdentityStatus, number>;
}

export type IdentityReviewAction = 'FLAG_DUPLICATE' | 'REVOKE' | 'RESTORE';

export const identityAdminApi = {
  /** GET /admin/identities */
  async list(params: {
    status?: IdentityStatus | 'ALL';
    search?: string;
    page?: number;
    size?: number;
  }): Promise<AdminIdentityPage> {
    const { data } = await api.get<AdminIdentityPage>('/admin/identities', {
      params: {
        status: params.status && params.status !== 'ALL' ? params.status : undefined,
        search: params.search?.trim() || undefined,
        page: params.page ?? 0,
        size: params.size ?? 25,
      },
    });
    return data;
  },

  /** POST /admin/identities/{id}/review */
  async review(id: string, action: IdentityReviewAction, note?: string): Promise<AdminIdentity> {
    const { data } = await api.post<AdminIdentity>(`/admin/identities/${id}/review`, { action, note });
    return data;
  },

  /** POST /admin/identities/{id}/resend-verification */
  async resendVerification(id: string): Promise<{ message: string }> {
    const { data } = await api.post<{ message: string }>(`/admin/identities/${id}/resend-verification`);
    return data;
  },
};
