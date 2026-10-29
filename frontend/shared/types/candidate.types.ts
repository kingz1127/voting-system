/**
 * Contract: /candidates endpoints (api-reference.md).
 *
 * `photoRef` is a string the backend stores — an S3 URI in the documented
 * setup. The frontend has NO upload endpoint, so registration forms that
 * require a photo cannot be completed end-to-end until the backend adds
 * one. Documented in docs/frontend-guide.md.
 */
export type CandidateStatus = 'PENDING' | 'APPROVED' | 'REJECTED';

export interface Candidate {
  id: string;
  name: string;
  partyId: string;
  officeId: string;
  jurisdictionValue: string;
  photoRef?: string | null;
  manifesto?: string | null;
  status: CandidateStatus;
  registeredByAdminId: string;
}

/**
 * POST /candidates (ADMIN, scoped).
 * Backend enforces that the admin's scope matches the office's jurisdiction
 * (via internal /admin/assignments/{adminId}/has-scope). If it doesn't,
 * the request 403s and the form shows the backend detail verbatim.
 */
export interface CandidateRegistrationRequest {
  name: string;
  partyId: string;
  officeId: string;
  jurisdictionValue: string;
  photoRef?: string | null;
  manifesto?: string | null;
}

export interface CandidateRejectionRequest {
  reason: string;
}