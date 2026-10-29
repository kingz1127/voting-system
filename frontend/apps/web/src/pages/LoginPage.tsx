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
 * Voter login only. Admin/Super Admin login is at /admin/login.
 *
 * Both pages call the same POST /auth/login, but this one ALWAYS sends
 * `voterId`, never `username`. Backend must accept either field on the
 * same endpoint (per docs/api-reference.md), which it does.
 */
export function LoginPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const applyAuthResponse = useAuthStore((s) => s.applyAuthResponse);
  const storeError = useAuthStore((s) => s.error);

  const [voterId, setVoterId] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!voterId.trim()) errs.voterId = 'Enter your Voter ID.';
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
        voterId: voterId.trim(),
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
              color: colors.textMuted,
              fontSize: typography.size.xs,
              letterSpacing: 0.5,
              textTransform: 'uppercase',
            }}
          >
            Voter
          </p>
          <h1 style={{ margin: 0, fontSize: typography.size['2xl'], color: colors.text }}>
            Sign in
          </h1>
          <p
            style={{
              margin: `${spacing[1]}px 0 0`,
              color: colors.textMuted,
              fontSize: typography.size.sm,
            }}
          >
            {config.appName}
          </p>
        </header>

        <Disclaimer compact />

        <form
          onSubmit={onSubmit}
          noValidate
          style={{ display: 'flex', flexDirection: 'column', gap: spacing[3] }}
        >
          <TextInput
            label="Voter ID"
            name="voterId"
            autoComplete="username"
            autoCapitalize="none"
            autoCorrect="off"
            spellCheck={false}
            value={voterId}
            onChange={(e) => setVoterId(e.target.value)}
            error={fieldErrors.voterId}
            hint="Issued to you by email after your identity was verified (e.g. VTR-2026-X1Y2Z3)."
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
            {submitting ? 'Signing in…' : 'Sign in as voter'}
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
            Administrator?{' '}
            <Link to="/admin/login" style={{ color: colors.primary, fontWeight: 500 }}>
              Sign in here
            </Link>
          </p>
          <p style={{ margin: 0, fontSize: typography.size.xs }}>
            Trouble signing in? Contact support at{' '}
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