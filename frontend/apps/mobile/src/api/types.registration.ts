/** Exact mirrors of backend DTOs. Source: auth/identity/dto/*, voter/dto/* */
import type { NigerianState } from '../constants/nigeria';

// POST /identity/register (201)
export interface IdentityRegistrationRequest {
  fullName: string;
  dateOfBirth: string; // yyyy-MM-dd
  stateOfOrigin: NigerianState;
  lgaOfOrigin: string;
  stateOfResidence: NigerianState;
  email: string;
  selfieRef: string;
  password: string;
}
export interface IdentityRegistrationResponse {
  id: string; // UUID (needed for resend)
  appIdentityNumber: string;
  status: string; // PENDING_EMAIL_VERIFICATION
  issuedAt: string;
  /** Login account id; must be sent to POST /voters/register so /voters/me can find the profile. */
  userId?: string;
}

// POST /identity/verify-email (200)
export interface IdentityEmailVerificationRequest {
  appIdentityNumber: string;
  otp: string;
}
export interface IdentityEmailVerificationResponse {
  identityId: string;
  appIdentityNumber: string;
  status: string; // EMAIL_VERIFIED
  emailVerifiedAt: string;
}

// POST /identity/{id}/resend-verification (200)
export interface IdentityEmailResendResponse {
  message: string;
}

// POST /voters/register (201)
export interface VoterRegistrationRequest {
  userId?: string;
  appIdentityNumber: string;
  fullName: string;
  registeredState: NigerianState;
  registeredLga: string;
  registeredWard: string;
  email?: string;
  dateOfBirth?: string;
}
export type VerificationStatus = 'PENDING_VERIFICATION' | 'APPROVED' | 'REJECTED';
export interface VoterProfileResponse {
  id: string;
  appIdentityNumber: string;
  voterId: string | null;
  fullName: string;
  dateOfBirth: string | null;
  registeredState: NigerianState;
  registeredLga: string;
  registeredWard: string;
  senatorialDistrict: string | null;
  federalConstituency: string | null;
  verificationStatus: VerificationStatus;
  isDuplicateSuspect: boolean;
  duplicateRiskScore: number | null;
  suspectedOriginalId: string | null;
  suspectedOriginalVoterId: string | null;
  duplicateReason: string | null;
  verifiedAt: string | null;
  rejectionReason: string | null;
  createdAt: string;
  /** True when a face photo is stored. Fetch it from GET /voters/{id}/selfie. */
  hasSelfie: boolean;
}