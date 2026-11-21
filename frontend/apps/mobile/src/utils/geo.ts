import type { GeoCode } from '../api/geoApi';

/** The phone's GPS timestamp, corrected by how far the phone's clock is from the server's. */
export function capturedAtIso(fixTimestampMs: number, clockOffsetMs: number): string {
  return new Date(fixTimestampMs + clockOffsetMs).toISOString();
}

/** Local expiry of a pass, with a safety margin so we never send one that is about to expire. */
export function passExpiresAtMs(nowMs: number, ttlSeconds: number, marginMs = 20_000): number {
  return nowMs + ttlSeconds * 1000 - marginMs;
}

/** What to tell the voter. Server messages are generic; these add the next step. */
export function adviceFor(code: GeoCode | string): string | null {
  switch (code) {
    case 'VPN_DEVICE':
    case 'VPN_IP':
      return 'Turn off any VPN or proxy and use your normal mobile data or home Wi-Fi.';
    case 'MOCK_LOCATION':
      return 'Turn off any "mock location" or GPS-spoofing app in your phone settings.';
    case 'GPS_WEAK':
    case 'GPS_MISSING':
      return 'Step outside or next to a window, wait a few seconds, then try again.';
    case 'GPS_STALE':
      return 'Check that your phone date and time are set automatically, then try again.';
    case 'IP_UNKNOWN':
      return 'Switch between mobile data and Wi-Fi, then try again.';
    case 'OUTSIDE_LGA':
    case 'OUTSIDE_STATE':
      return 'You can only vote from inside the area you registered in.';
    case 'IP_COUNTRY':
    case 'GPS_COUNTRY':
      return 'Voting is only possible from inside Nigeria.';
    default:
      return null;
  }
}

/** Codes where holding the button again can help; the rest need the voter to change something. */
export function isRetryable(code: GeoCode | string, serverSaysRetryable: boolean): boolean {
  return serverSaysRetryable || code === 'NETWORK' || code === 'PERMISSION_DENIED' || code === 'LOCATION_OFF';
}
