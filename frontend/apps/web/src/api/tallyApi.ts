import { api } from './client';

export interface TallyCandidate {
  candidateId: string;
  count: number;
}

export interface TallyResponse {
  electionCycleId: string;
  officeId: string;
  candidates: TallyCandidate[];
  generatedAt: string;
}

export interface TallyChainEntry {
  sequenceNumber: number;
  candidateId: string;
  aggregateCount: number;
  previousHash: string;
  currentHash: string;
  updatedAt: string;
}

export interface TallyExportResponse {
  electionCycleId: string;
  officeId: string;
  entries: TallyChainEntry[];
  exportedAt: string;
}

export const tallyApi = {
  /** GET /tally/{officeId}?electionCycleId=<uuid> */
  async getTally(officeId: string, electionCycleId: string): Promise<TallyResponse> {
    const { data } = await api.get<TallyResponse>(`/tally/${officeId}`, {
      params: { electionCycleId },
    });
    return data;
  },

  /** GET /tally/{officeId}/export?electionCycleId=<uuid> */
  async exportChain(officeId: string, electionCycleId: string): Promise<TallyExportResponse> {
    const { data } = await api.get<TallyExportResponse>(`/tally/${officeId}/export`, {
      params: { electionCycleId },
    });
    return data;
  },
};