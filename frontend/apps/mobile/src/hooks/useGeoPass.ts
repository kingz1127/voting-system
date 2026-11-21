import { useCallback, useRef, useState } from 'react';
import { geoApi, type GeoCode, type GeoPolicy } from '../api/geoApi';
import { normalizeApiError } from '../api/client';
import { isVpnActive } from '../services/deviceSignals';
import { LocationError, requestFix } from '../services/location';
import { geoConsent } from '../services/secureStorage';
import { adviceFor, capturedAtIso, isRetryable, passExpiresAtMs } from '../utils/geo';

export type GeoErrorCode = GeoCode | 'CONSENT_DECLINED' | 'PERMISSION_DENIED' | 'PERMISSION_BLOCKED' | 'LOCATION_OFF' | 'GPS_TIMEOUT' | 'NETWORK';

export class GeoError extends Error {
  constructor(
    public readonly code: GeoErrorCode,
    message: string,
    public readonly retryable: boolean,
    /** Show an "Open settings" button. */
    public readonly canOpenSettings = false,
  ) {
    super(message);
    this.name = 'GeoError';
  }
}

interface PolicyCache {
  policy: GeoPolicy;
  clockOffsetMs: number;
  at: number;
}
interface PassCache {
  token: string;
  cycleId: string;
  expiresAt: number;
}

const POLICY_MAX_AGE_MS = 5 * 60_000;

/**
 * Gets (and caches) the short-lived location pass needed to cast a vote.
 * ensurePass() resolves to null when the server does not enforce location checks.
 */
export function useGeoPass() {
  const policyRef = useRef<PolicyCache | null>(null);
  const passRef = useRef<PassCache | null>(null);
  const consentResolver = useRef<((ok: boolean) => void) | null>(null);
  const [consentOpen, setConsentOpen] = useState(false);
  const [step, setStep] = useState<'idle' | 'locating' | 'checking'>('idle');
  const [level, setLevel] = useState<string | null>(null);

  const getPolicy = useCallback(async (): Promise<PolicyCache> => {
    const cached = policyRef.current;
    if (cached && Date.now() - cached.at < POLICY_MAX_AGE_MS) return cached;
    const { policy, clockOffsetMs } = await geoApi.policy();
    policyRef.current = { policy, clockOffsetMs, at: Date.now() };
    return policyRef.current;
  }, []);

  const askConsent = useCallback(async (): Promise<boolean> => {
    if (await geoConsent.isGiven().catch(() => false)) return true;
    return new Promise<boolean>((resolve) => {
      consentResolver.current = resolve;
      setConsentOpen(true);
    });
  }, []);

  const answerConsent = useCallback((ok: boolean) => {
    setConsentOpen(false);
    if (ok) void geoConsent.give().catch(() => undefined);
    consentResolver.current?.(ok);
    consentResolver.current = null;
  }, []);

  const clearPass = useCallback(() => {
    passRef.current = null;
    setLevel(null);
  }, []);

  const ensurePass = useCallback(
    async (cycleId: string): Promise<string | null> => {
      let pol: PolicyCache;
      try {
        pol = await getPolicy();
      } catch (e) {
        throw new GeoError('NETWORK', normalizeApiError(e).message, true);
      }
      if (!pol.policy.enforced) return null;

      const cached = passRef.current;
      if (cached && cached.cycleId === cycleId && cached.expiresAt > Date.now()) return cached.token;

      if (!(await askConsent())) {
        throw new GeoError('CONSENT_DECLINED', 'The location check is needed to vote. You can allow it and try again.', true);
      }

      try {
        setStep('locating');
        const fix = await requestFix();
        const vpn = await isVpnActive();
        setStep('checking');
        const res = await geoApi.check({
          electionCycleId: cycleId,
          latitude: fix.latitude,
          longitude: fix.longitude,
          accuracyMeters: fix.accuracy,
          capturedAt: capturedAtIso(fix.timestamp, pol.clockOffsetMs),
          mockLocation: fix.mocked,
          vpnActive: vpn,
        });
        if (!res.allowed || !res.geoPass) {
          const advice = adviceFor(res.code);
          throw new GeoError(res.code, advice ? `${res.message} ${advice}` : res.message, isRetryable(res.code, res.retryable));
        }
        passRef.current = { token: res.geoPass, cycleId, expiresAt: passExpiresAtMs(Date.now(), pol.policy.passTtlSeconds) };
        setLevel(res.level);
        return res.geoPass;
      } catch (e) {
        if (e instanceof GeoError) throw e;
        if (e instanceof LocationError) {
          switch (e.problem) {
            case 'blocked':
              throw new GeoError('PERMISSION_BLOCKED', 'Location access is turned off for this app. Allow it in Settings to vote.', true, true);
            case 'denied':
              throw new GeoError('PERMISSION_DENIED', 'Location permission is needed to vote. Hold to cast again and choose Allow.', true);
            case 'off':
              throw new GeoError('LOCATION_OFF', "Turn on your phone's location (GPS) and try again.", true, true);
            case 'timeout':
              throw new GeoError('GPS_TIMEOUT', `We could not get a GPS fix. ${adviceFor('GPS_WEAK')}`, true);
            default:
              throw new GeoError('GPS_MISSING', 'Your location is not available right now. Try again in a moment.', true);
          }
        }
        throw new GeoError('NETWORK', normalizeApiError(e).message, true);
      } finally {
        setStep('idle');
      }
    },
    [askConsent, getPolicy],
  );

  return { ensurePass, clearPass, step, level, consentOpen, answerConsent };
}
