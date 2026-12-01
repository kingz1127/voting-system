/**
 * Contract: GET /admin/assignments/{adminId} (api-reference.md).
 *
 * NOTE: The api-reference describes the response as "Array of
 * assignments" without showing the shape. The two fields below are
 * strongly implied by POST /admin/assignments which takes
 * `{ adminId, scopeType, scopeValue }` — the same three fields must
 * come back. If the live response has a different shape (e.g. wrapped
 * in an object, or fields renamed), this is the ONE file to fix.
 *
 * If the backend rejects GET for VOTER role (it should), this type is
 * unreachable from the voter UI — no concern there.
 */
export type AssignmentScopeType = 'OFFICE' | 'JURISDICTION';

export interface AdminAssignment {
  id: string;
  adminId: string;
  scopeType: AssignmentScopeType;
  scopeValue: string;
  assignedBy?: string;
  assignedAt?: string;
  notes?: string;
}