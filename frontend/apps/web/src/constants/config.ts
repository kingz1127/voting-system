/**
 * Base URLs for the web app.
 *
 * In dev, `VITE_API_BASE_URL` is empty so axios uses relative paths —
 * Vite's proxy (in vite.config.ts) forwards them to the gateway. This
 * means no CORS in development, without any backend change.
 *
 * In production, `VITE_API_BASE_URL` must be set to the real gateway
 * origin (e.g. https://api.example.com), and that origin must send
 * proper CORS headers. This is a deployment concern.
 */
const rawApiBaseUrl = import.meta.env.VITE_API_BASE_URL ?? '';
const rawWsBaseUrl = import.meta.env.VITE_WS_BASE_URL ?? 'ws://localhost:8089';

export const config = {
  apiBaseUrl: rawApiBaseUrl,
  wsBaseUrl: rawWsBaseUrl,
  appName: 'Nigerian Political Voting System — Demo',
  disclaimer:
    'This is a personal/portfolio project. It is not affiliated with INEC and is not an official election platform.',
  supportEmail: 'support@example.com',
  mobileRecoveryDeepLink: 'nvoting://recovery?recoveryId={recoveryId}',
} as const;