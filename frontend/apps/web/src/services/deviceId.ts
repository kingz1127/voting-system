/**
 * Persistent device ID for the web app.
 *
 * Stored in localStorage — this is NOT a secret, so localStorage is
 * acceptable (unlike tokens, per §3.6). Backend uses it for single-
 * active-device enforcement. If localStorage is cleared, the backend
 * will see a "new device" and may invalidate the existing session —
 * which is the intended behavior.
 */
const KEY = 'ng.nv.deviceId';

export function getDeviceId(): string {
  let id = localStorage.getItem(KEY);
  if (!id) {
    id = crypto.randomUUID();
    localStorage.setItem(KEY, id);
  }
  return id;
}