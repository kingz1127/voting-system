import { config } from '../constants/config';

const LOCAL_HOST = /^https?:\/\/(localhost|127\.0\.0\.1|10\.0\.2\.2)(:\d+)?(\/.*)?$/i;

/**
 * photoRef / logoRef are stored as absolute URLs. The backend default is
 * http://localhost:8080/uploads/..., which a phone cannot reach, so rewrite a
 * local host to the configured API base. Non-http refs (e.g. s3://) return null.
 */
export function resolveAssetUrl(ref?: string | null): string | null {
  if (!ref) return null;
  const r = ref.trim();
  if (!/^https?:\/\//i.test(r)) return null;
  const m = LOCAL_HOST.exec(r);
  if (!m) return r;
  return config.apiBaseUrl.replace(/\/+$/, '') + (m[3] ?? '');
}

export function uuidV4(): string {
  return 'xxxxxxxx-xxxx-4xxx-yxxx-xxxxxxxxxxxx'.replace(/[xy]/g, (c) => {
    const r = (Math.random() * 16) | 0;
    return (c === 'x' ? r : (r & 0x3) | 0x8).toString(16);
  });
}
