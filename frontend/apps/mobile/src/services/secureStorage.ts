import * as Keychain from 'react-native-keychain';

/**
 * Per Master Frontend Prompt §3.6: tokens NEVER go in AsyncStorage.
 * react-native-keychain gives us Keychain on iOS and Keystore-backed
 * encrypted storage on Android.
 */

const SERVICE = 'ng.nv.tokens';
const DEVICE_ID_SERVICE = 'ng.nv.deviceId';

export const secureStorage = {
  async setTokens(accessToken: string, refreshToken: string): Promise<void> {
    await Keychain.setGenericPassword('tokens', JSON.stringify({ accessToken, refreshToken }), {
      service: SERVICE,
      accessible: Keychain.ACCESSIBLE.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
    });
  },

  async getTokens(): Promise<{ accessToken: string; refreshToken: string } | null> {
    const creds = await Keychain.getGenericPassword({ service: SERVICE });
    if (!creds) return null;
    try {
      return JSON.parse(creds.password) as { accessToken: string; refreshToken: string };
    } catch {
      return null;
    }
  },

  async clearTokens(): Promise<void> {
    await Keychain.resetGenericPassword({ service: SERVICE });
  },

  /**
   * Device ID: generated once and persisted. Phase 1 stubs this with a
   * random UUID; Phase 2 will replace with react-native-device-info's
   * getUniqueId() (a stable, non-secret hardware identifier where
   * available). Documented as a Phase 2 task.
   */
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
  // Minimal v4 UUID; deterministic tests can mock this function.
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    const v = c === 'x' ? r : (r & 0x3) | 0x8;
    return v.toString(16);
  });
}