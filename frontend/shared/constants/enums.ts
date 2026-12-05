/**
 * BACKEND-CONTRACT: mirrors com.votingapp.common.enums.*
 * Phase 5 will add a generator script. Until then, keep in sync manually.
 */

export const UserRole = {
  SUPER_ADMIN: 'SUPER_ADMIN',
  ADMIN: 'ADMIN',
  SUPPORT: 'SUPPORT',
  VOTER: 'VOTER',
} as const;
export type UserRole = (typeof UserRole)[keyof typeof UserRole];

export const AccountStatus = {
  PENDING_VERIFICATION: 'PENDING_VERIFICATION',
  ACTIVE: 'ACTIVE',
  SUSPENDED: 'SUSPENDED',
  LOCKED: 'LOCKED',
} as const;
export type AccountStatus = (typeof AccountStatus)[keyof typeof AccountStatus];

export const OfficeType = {
  PRESIDENT: 'PRESIDENT',
  GOVERNOR: 'GOVERNOR',
  SENATOR: 'SENATOR',
  HOUSE_OF_REPS: 'HOUSE_OF_REPS',
  CHAIRMAN: 'CHAIRMAN',
  COUNCILLOR: 'COUNCILLOR',
} as const;
export type OfficeType = (typeof OfficeType)[keyof typeof OfficeType];

export const ElectionStatus = {
  SCHEDULED: 'SCHEDULED',
  ACTIVE: 'ACTIVE',
  CLOSED: 'CLOSED',
} as const;
export type ElectionStatus = (typeof ElectionStatus)[keyof typeof ElectionStatus];

export const VerificationStatus = {
  PENDING_VERIFICATION: 'PENDING_VERIFICATION',
  APPROVED: 'APPROVED',
  REJECTED: 'REJECTED',
} as const;
export type VerificationStatus =
  (typeof VerificationStatus)[keyof typeof VerificationStatus];