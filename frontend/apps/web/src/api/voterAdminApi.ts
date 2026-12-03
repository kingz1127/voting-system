import { api } from './client';

export interface VoterProfileRecord {
  id: string;
  appIdentityNumber: string;
  voterId?: string;
  fullName: string;
  registeredState: string;
  registeredLga: string;
  registeredWard: string;
  senatorialDistrict?: string;
  federalConstituency?: string;
  verificationStatus: 'PENDING_VERIFICATION' | 'APPROVED' | 'REJECTED';
  isDuplicateSuspect: boolean;
  duplicateRiskScore?: number;
  suspectedOriginalId?: string;
  suspectedOriginalVoterId?: string;
  duplicateReason?: string;
  verifiedAt?: string;
  rejectionReason?: string;
  createdAt: string;
}

export const voterAdminApi = {
  // Support: Real live pending queue
  listPendingVoters: async (page = 0, size = 100): Promise<VoterProfileRecord[]> => {
    const res = await api.get<VoterProfileRecord[] | { content?: VoterProfileRecord[] }>(
      '/voters/pending-review',
      { params: { page, size } },
    );
    // The endpoint can answer with a page object or a bare array; accept both.
    return Array.isArray(res.data) ? res.data : (res.data?.content ?? []);
  },

  // Support: Inspect single voter profile by UUID
  getPendingVoterById: async (id: string): Promise<VoterProfileRecord> => {
    const res = await api.get<VoterProfileRecord>(`/voters/${id}`);
    return res.data;
  },

  // Support: Real approval (issues Voter ID + sends confirmation email)
  approveVoter: async (id: string): Promise<VoterProfileRecord> => {
    const res = await api.post<VoterProfileRecord>(`/voters/${id}/decision`, {
      decision: 'APPROVE',
    });
    return res.data;
  },

  // Support: Real rejection with audit reason
  rejectVoter: async (id: string, reason: string): Promise<VoterProfileRecord> => {
    const res = await api.post<VoterProfileRecord>(`/voters/${id}/decision`, {
      decision: 'REJECT',
      reason,
    });
    return res.data;
  },

  // Real database query for approved accredited voters
  listApprovedVoters: async (params?: { state?: string; lga?: string; search?: string }): Promise<VoterProfileRecord[]> => {
    const res = await api.get<VoterProfileRecord[]>('/voters', {
      params: {
        status: 'APPROVED',
        state: params?.state && params.state !== 'ALL' ? params.state : undefined,
        lga: params?.lga?.trim() || undefined,
      },
    });

    let data = res.data;
    if (params?.search?.trim()) {
      const q = params.search.trim().toLowerCase();
      data = data.filter(
        (v) =>
          v.fullName.toLowerCase().includes(q) ||
          v.voterId?.toLowerCase().includes(q) ||
          v.appIdentityNumber.toLowerCase().includes(q)
      );
    }
    return data;
  },

  // Real database query for rejected applications
  listRejectedVoters: async (): Promise<VoterProfileRecord[]> => {
    const res = await api.get<VoterProfileRecord[]>('/voters', {
      params: { status: 'REJECTED' },
    });
    return res.data;
  },
};