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
 * Includes a `hasSelfie` flag so the support reviewer can load the voter's
 * selfie for face-matching during manual verification.
 *
 * SUPPORT role owns this queue. ADMIN / SUPER_ADMIN are intentionally
 * excluded from the support review page.
 */
export interface PendingReviewItem {
  id: string;
  appIdentityNumber: string;
  fullName?: string;
  registeredState: string;
  registeredLga?: string;
  verificationStatus: 'PENDING_VERIFICATION';
  hasSelfie: boolean;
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