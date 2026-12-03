import * as Keychain from 'react-native-keychain';

const SERVICE = 'ng.nv.tokens';
const DEVICE_ID_SERVICE = 'ng.nv.deviceId';

export interface StoredTokens {
  accessToken: string;
  refreshToken: string;
  /** Required by POST /auth/refresh and POST /auth/logout. */
  sessionId: string;
}

export const secureStorage = {
  async setTokens(t: StoredTokens): Promise<void> {
    await Keychain.setGenericPassword('tokens', JSON.stringify(t), {
      service: SERVICE,
      accessible: Keychain.ACCESSIBLE.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
    });
  },

  async getTokens(): Promise<StoredTokens | null> {
    const creds = await Keychain.getGenericPassword({ service: SERVICE });
    if (!creds) return null;
    try {
      const p = JSON.parse(creds.password) as Partial<StoredTokens>;
      if (!p.accessToken || !p.refreshToken || !p.sessionId) return null;
      return p as StoredTokens;
    } catch {
      return null;
    }
  },

  async clearTokens(): Promise<void> {
    await Keychain.resetGenericPassword({ service: SERVICE });
  },

  async getOrCreateDeviceId(): Promise<string> {
    const existing = await Keychain.getGenericPassword({ service: DEVICE_ID_SERVICE });
    if (existing) return existing.password;
    const id = randomUuid();
    await Keychain.setGenericPassword('device', id, {
      service: DEVICE_ID_SERVICE,
      accessible: Keychain.ACCESSIBLE.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
    });
    return id;
  },
};

function randomUuid(): string {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}

/** One-time onboarding flag (kept in Keychain so no AsyncStorage dependency is needed). */
const ONBOARD_SERVICE = 'ng.nv.onboarded';
export const onboardingFlag = {
  async isSeen(): Promise<boolean> {
    return !!(await Keychain.getGenericPassword({ service: ONBOARD_SERVICE }));
  },
  async markSeen(): Promise<void> {
    await Keychain.setGenericPassword('onboarded', '1', { service: ONBOARD_SERVICE });
  },
};

/**
 * Resume point for an in-progress account recovery. The cooling-off lasts
 * ~24h, so the user must be able to close the app and come back.
 * Holds no secrets: only the recoveryId, the email and the current step.
 */
const RECOVERY_SERVICE = 'ng.nv.recovery';
export interface PendingRecovery {
  recoveryId: string;
  email: string;
  step: 'OTP' | 'BIOMETRIC' | 'COMPLETE';
  /** epoch ms when the device was confirmed (cooling-off starts then) */
  deviceConfirmedAt?: number;
}
export const recoveryStore = {
  async get(): Promise<PendingRecovery | null> {
    const c = await Keychain.getGenericPassword({ service: RECOVERY_SERVICE });
    if (!c) return null;
    try {
      const p = JSON.parse(c.password) as PendingRecovery;
      return p.recoveryId && p.step ? p : null;
    } catch {
      return null;
    }
  },
  async set(p: PendingRecovery): Promise<void> {
    await Keychain.setGenericPassword('recovery', JSON.stringify(p), { service: RECOVERY_SERVICE });
  },
  async clear(): Promise<void> {
    await Keychain.resetGenericPassword({ service: RECOVERY_SERVICE });
  },
};

/**
 * In-progress registration. Identity is created first, then the voter
 * profile, then the email code is verified. If the app closes (or the voter
 * step fails) between those, the user resumes here instead of re-registering
 * (which would fail with "email already exists").
 * Never stores the password.
 */
const REGISTRATION_SERVICE = 'ng.nv.registration';
export interface PendingRegistration {
  identityId: string;
  appIdentityNumber: string;
  /** Login account id returned by POST /identity/register. */
  userId?: string;
  email: string;
  fullName: string;
  selfieRef: string;
  registeredState: string;
  registeredLga: string;
  registeredWard: string;
  dateOfBirth: string;
  /** VOTER = identity created, voter profile not yet submitted. */
  stage: 'VOTER' | 'VERIFY_EMAIL';
}
export const registrationStore = {
  async get(): Promise<PendingRegistration | null> {
    const c = await Keychain.getGenericPassword({ service: REGISTRATION_SERVICE });
    if (!c) return null;
    try {
      const p = JSON.parse(c.password) as PendingRegistration;
      return p.appIdentityNumber && p.stage ? p : null;
    } catch {
      return null;
    }
  },
  async set(p: PendingRegistration): Promise<void> {
    await Keychain.setGenericPassword('registration', JSON.stringify(p), { service: REGISTRATION_SERVICE });
  },
  async clear(): Promise<void> {
    await Keychain.resetGenericPassword({ service: REGISTRATION_SERVICE });
  },
};

/**
 * Vote receipts, kept per voter profile so a shared phone never shows another
 * voter's tokens. Deliberately holds NO candidate: the backend makes the ballot
 * token unlinkable to the choice (coercion resistance), so the app must not
 * store or display who was voted for.
 */
export interface StoredReceipt {
  electionCycleId: string;
  officeId: string;
  officeType: string;
  jurisdictionValue: string;
  ballotToken: string;
  castAt: string;
}
const receiptService = (profileId: string) => `ng.nv.receipts.${profileId}`;
export const receiptStore = {
  async list(profileId: string, electionCycleId: string): Promise<StoredReceipt[]> {
    const c = await Keychain.getGenericPassword({ service: receiptService(profileId) });
    if (!c) return [];
    try {
      const all = JSON.parse(c.password) as StoredReceipt[];
      return all.filter((r) => r.electionCycleId === electionCycleId);
    } catch {
      return [];
    }
  },
  async add(profileId: string, r: StoredReceipt): Promise<void> {
    const c = await Keychain.getGenericPassword({ service: receiptService(profileId) });
    let all: StoredReceipt[] = [];
    try {
      all = c ? (JSON.parse(c.password) as StoredReceipt[]) : [];
    } catch {
      all = [];
    }
    all = [...all.filter((x) => !(x.electionCycleId === r.electionCycleId && x.officeId === r.officeId)), r].slice(-40);
    await Keychain.setGenericPassword('receipts', JSON.stringify(all), { service: receiptService(profileId) });
  },
};

/** The voter agreed to the location check explanation once; kept so the sheet is not shown on every vote. */
const GEO_CONSENT_SERVICE = 'ng.nv.geoConsent';
export const geoConsent = {
  async isGiven(): Promise<boolean> {
    return !!(await Keychain.getGenericPassword({ service: GEO_CONSENT_SERVICE }));
  },
  async give(): Promise<void> {
    await Keychain.setGenericPassword('geo', '1', { service: GEO_CONSENT_SERVICE });
  },
};
