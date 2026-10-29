import { useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { authApi } from '../api/authApi';
import { normalizeApiError } from '../api/client';
import { useAuthStore } from '../store/authStore';
import { getDeviceId } from '../services/deviceId';
import { Button } from '../components/Button';
import { TextInput } from '../components/TextInput';
import { Disclaimer } from '../components/Disclaimer';
import { colors, spacing, typography } from '../../../../src/theme';
import { config } from '../constants/config';

/**
 * Admin + Super Admin login. Same endpoint as /login, but ALWAYS sends
 * `username`, never `voterId`.
 *
 * Deliberately not linked from the landing page nav — reachable only by
 * direct URL. Obscurity is not a security control; it reduces casual
 * scraping and brute-force surface, nothing more.
 *
 * All real authorization is server-side: this page cannot grant any
 * privilege the backend doesn't grant. If a VOTER were to sign in here,
 * the JWT role would be VOTER and /dashboard would show the voter
 * experience. UX-wise the field is labelled "username" but the backend
 * does not restrict role by endpoint — see note in docs/frontend-guide.md.
 */
export function AdminLoginPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const applyAuthResponse = useAuthStore((s) => s.applyAuthResponse);
  const storeError = useAuthStore((s) => s.error);

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!username.trim()) errs.username = 'Enter your admin username.';
    if (!password) errs.password = 'Enter your password.';
    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setFormError(null);
    if (!validate()) return;

    setSubmitting(true);
    try {
      const res = await authApi.login({
        username: username.trim(),
        password,
        deviceId: getDeviceId(),
      });
      const outcome = applyAuthResponse(res);

      if (outcome === 'BIOMETRIC_REQUIRED') {
        setFormError(
          'Your account requires the device-biometric step, which is not ' +
            'available in this web build yet (Phase 2). Please use the mobile app.',
        );
        return;
      }
      if (outcome === 'ERROR') {
        setFormError(storeError ?? 'Could not start your session.');
        return;
      }
      const target =
  outcome === 'SESSION' &&
  useAuthStore.getState().user?.role === 'SUPER_ADMIN'
    ? '/super-admin'
    : useAuthStore.getState().user?.role === 'ADMIN'
    ? '/admin'
    : '/voter/ballot';
navigate(target, { replace: true });
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setFormError(norm.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <motion.main id="main"
      initial={reduce ? false : { opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
      style={{
        minHeight: '100vh',
        display: 'grid',
        placeItems: 'center',
        padding: spacing[4],
        background: colors.background,
        fontFamily: typography.fontFamily.regular,
      }}
    >
      <div
        style={{
          width: '100%',
          maxWidth: 420,
          display: 'flex',
          flexDirection: 'column',
          gap: spacing[4],
        }}
      >
        <header>
          <p
            style={{
              margin: 0,
              color: colors.primary,
              fontSize: typography.size.xs,
              letterSpacing: 0.5,
              textTransform: 'uppercase',
              fontWeight: 600,
            }}
          >
            Administrator
          </p>
          <h1 style={{ margin: 0, fontSize: typography.size['2xl'], color: colors.text }}>
            Admin sign in
          </h1>
          <p
            style={{
              margin: `${spacing[1]}px 0 0`,
              color: colors.textMuted,
              fontSize: typography.size.sm,
            }}
          >
            For Admin and Super Admin accounts only.
          </p>
        </header>

        <Disclaimer compact />

        <form
          onSubmit={onSubmit}
          noValidate
          style={{ display: 'flex', flexDirection: 'column', gap: spacing[3] }}
        >
          <TextInput
            label="Admin username"
            name="username"
            autoComplete="username"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            value={username}
            onChange={(e) => setUsername(e.target.value)}
            error={fieldErrors.username}
            hint="Provided by a Super Admin when your account was created."
            disabled={submitting}
            required
          />
          <TextInput
            label="Password"
            name="password"
            type="password"
            autoComplete="current-password"
            value={password}
            onChange={(e) => setPassword(e.target.value)}
            error={fieldErrors.password}
            disabled={submitting}
            required
          />

          {formError && (
            <div
              role="alert"
              style={{
                background: colors.dangerSubtle,
                border: `1px solid ${colors.danger}`,
                color: colors.danger,
                padding: spacing[2],
                borderRadius: 8,
                fontSize: typography.size.sm,
              }}
            >
              {formError}
            </div>
          )}

          <Button type="submit" loading={submitting} fullWidth>
            {submitting ? 'Signing in…' : 'Sign in as admin'}
          </Button>
        </form>

        <hr style={{ border: 0, borderTop: `1px solid ${colors.border}`, margin: 0 }} />

        <div
          style={{
            display: 'flex',
            flexDirection: 'column',
            gap: spacing[2],
            fontSize: typography.size.sm,
            color: colors.textMuted,
            textAlign: 'center',
          }}
        >
          <p style={{ margin: 0 }}>
            <Link to="/login" style={{ color: colors.primary, fontWeight: 500 }}>
              ← Back to voter sign in
            </Link>
          </p>
          <p style={{ margin: 0, fontSize: typography.size.xs }}>
            Lost your admin credentials? Contact{' '}
            <a href={`mailto:${config.supportEmail}`} style={{ color: colors.primary }}>
              {config.supportEmail}
            </a>
            .
          </p>
        </div>
      </div>
    </motion.main>
  );
}