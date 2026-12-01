/**
 * Per api-reference.md GET /voters/me (Batch 11.3).
 * Only VOTER role has a /me endpoint documented today. Admins/Super
 * Admins have no documented profile endpoint — Phase 2 blocker to
 * confirm with the backend team.
 */
export interface VoterProfile {
  id: string;
  appIdentityNumber: string;
  fullName?: string;
  voterId?: string;
  registeredState: string;
  registeredLga: string;
  registeredWard: string;
  verificationStatus: 'PENDING_VERIFICATION' | 'APPROVED' | 'REJECTED';
  verifiedAt: string | null;
}

/**
 * Row shape in GET /voters/pending-review (api-reference.md, Batch 11.3).
 * Backend does NOT include email, selfie, or full name in this list —
 * only the queue-level summary. The detail view uses the same row.
 *
 * NOTE: the api-reference has no GET /voters/{id} endpoint. If the
 * reviewer needs more fields than this row provides (e.g. selfie for
 * manual comparison), that is a backend gap to raise.
 */
export interface PendingReviewItem {
  id: string;
  appIdentityNumber: string;
  registeredState: string;
  verificationStatus: 'PENDING_VERIFICATION';
  submittedAt: string; // ISO 8601
}

/**
 * POST /voters/{id}/decision (api-reference.md).
 * `reason` is REQUIRED for REJECTED, ignored for APPROVED.
 * The frontend enforces this; the backend does not, per the doc.
 */
export interface ReviewDecisionRequest {
  decision: 'APPROVED' | 'REJECTED';
  reason?: string | null;
}