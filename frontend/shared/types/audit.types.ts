/**
 * Contract: GET /audit?actionType=&actorId=&page=&size= (SUPER_ADMIN).
 */
export type AuditActionType =
  | 'ADMIN_ASSIGNED'
  | 'CANDIDATE_APPROVED'
  | 'ELECTION_FORCE_CLOSED'
  | 'VOTER_VERIFIED'
  | 'VOTER_REJECTED'
  | 'RECOVERY_REQUESTED'
  | 'LOGIN_DEVICE_CHANGED'
  | 'IDENTITY_DUPLICATE_FLAGGED';

export interface AuditEntry {
  eventId: string;
  actorId: string;
  actorRole: 'SUPER_ADMIN' | 'ADMIN' | 'VOTER';
  actionType: AuditActionType;
  targetId: string;
  reason: string | null;
  metadata: Record<string, unknown>;
  occurredAt: string; // ISO 8601
}