import { api } from './client';

/** Mirrors ballot-service geo DTOs (GeoCheckRequest / GeoCheckResponse / GeoPolicyResponse / LgaListResponse). */
export interface GeoPolicy {
  enforced: boolean;
  passTtlSeconds: number;
  maxAccuracyMeters: number;
}

export interface GeoCheckRequest {
  electionCycleId: string;
  latitude: number;
  longitude: number;
  accuracyMeters: number;
  /** ISO instant, already corrected to the SERVER's clock (see geoApi.policy). */
  capturedAt: string;
  mockLocation: boolean | null;
  vpnActive: boolean | null;
}

export type GeoCode =
  | 'OK' | 'GPS_MISSING' | 'GPS_STALE' | 'GPS_WEAK' | 'MOCK_LOCATION' | 'VPN_DEVICE' | 'VPN_IP'
  | 'IP_COUNTRY' | 'IP_UNKNOWN' | 'GPS_COUNTRY' | 'OUTSIDE_LGA' | 'OUTSIDE_STATE';

export interface GeoCheckResponse {
  allowed: boolean;
  code: GeoCode;
  retryable: boolean;
  level: 'LGA' | 'STATE' | 'COUNTRY' | 'OFF' | null;
  message: string;
  geoPass: string | null;
  expiresAt: string | null;
}

export interface LgaList {
  state: string;
  source: 'boundaries' | 'none';
  lgas: string[];
}

export const geoApi = {
  /**
   * GET /votes/geo-policy. Also returns how far the phone's clock is from the
   * server's (from the HTTP Date header), so a phone with the wrong time is not
   * rejected as "GPS_STALE" forever.
   */
  async policy(): Promise<{ policy: GeoPolicy; clockOffsetMs: number }> {
    const sent = Date.now();
    const res = await api.get<GeoPolicy>('/votes/geo-policy');
    const serverDate = res.headers?.date ? Date.parse(String(res.headers.date)) : NaN;
    const mid = (sent + Date.now()) / 2;
    return { policy: res.data, clockOffsetMs: Number.isFinite(serverDate) ? serverDate - mid : 0 };
  },

  /** Always HTTP 200: read `allowed` / `code`. Network and 5xx errors still throw. */
  async check(body: GeoCheckRequest): Promise<GeoCheckResponse> {
    const { data } = await api.post<GeoCheckResponse>('/votes/geo-check', body, { timeout: 20_000 });
    return data;
  },

  /** Public (registration is pre-login). source "none" = no LGA boundary file installed on the server. */
  async lgas(state: string): Promise<LgaList> {
    const { data } = await api.get<LgaList>('/geo/lgas', { params: { state } });
    return data;
  },
};
