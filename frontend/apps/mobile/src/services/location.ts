import { PermissionsAndroid, Platform } from 'react-native';
// The package ships `declare module` typings with named exports; the JS default export is the same object.
import Geolocation from 'react-native-geolocation-service';

export interface Fix {
  latitude: number;
  longitude: number;
  /** Horizontal accuracy in metres. */
  accuracy: number;
  /** Phone clock, epoch ms. */
  timestamp: number;
  /** Android only: the OS flagged the fix as coming from a mock-location provider. null = unknown (iOS). */
  mocked: boolean | null;
}

export type LocationProblem = 'denied' | 'blocked' | 'off' | 'timeout' | 'unavailable';

export class LocationError extends Error {
  constructor(public readonly problem: LocationProblem, message: string) {
    super(message);
    this.name = 'LocationError';
  }
}

async function ensurePermission(): Promise<void> {
  if (Platform.OS === 'android') {
    const perm = PermissionsAndroid.PERMISSIONS.ACCESS_FINE_LOCATION;
    if (await PermissionsAndroid.check(perm)) return;
    const r = await PermissionsAndroid.request(perm, {
      title: 'Location needed to vote',
      message: 'VoteNaija checks that you are inside the area you registered in.',
      buttonPositive: 'Allow',
      buttonNegative: 'Not now',
    });
    if (r === PermissionsAndroid.RESULTS.GRANTED) return;
    if (r === PermissionsAndroid.RESULTS.NEVER_ASK_AGAIN) {
      throw new LocationError('blocked', 'Location access is turned off for this app.');
    }
    throw new LocationError('denied', 'Location permission was not granted.');
  }
  const r = await Geolocation.requestAuthorization('whenInUse');
  if (r === 'granted') return;
  if (r === 'disabled') throw new LocationError('off', 'Location services are turned off on this phone.');
  throw new LocationError('blocked', 'Location access is turned off for this app.');
}

/**
 * A FRESH high-accuracy fix (maximumAge 0): a cached position would defeat the check.
 * Coordinates are sent once to the server for this single decision and not kept.
 */
export async function requestFix(): Promise<Fix> {
  await ensurePermission();
  return new Promise<Fix>((resolve, reject) => {
    Geolocation.getCurrentPosition(
      (p) =>
        resolve({
          latitude: p.coords.latitude,
          longitude: p.coords.longitude,
          accuracy: p.coords.accuracy,
          timestamp: p.timestamp,
          mocked: typeof p.mocked === 'boolean' ? p.mocked : null,
        }),
      (e) => {
        // 1 permission denied, 2 unavailable, 3 timeout, 4 Play services missing, 5 location settings not satisfied
        if (e.code === 1) reject(new LocationError('blocked', 'Location access is turned off for this app.'));
        else if (e.code === 5) reject(new LocationError('off', 'Location services are turned off on this phone.'));
        else if (e.code === 3) reject(new LocationError('timeout', 'No GPS fix in time.'));
        else reject(new LocationError('unavailable', 'Your location is not available right now.'));
      },
      { enableHighAccuracy: true, timeout: 20_000, maximumAge: 0, forceRequestLocation: true, showLocationDialog: true },
    );
  });
}
