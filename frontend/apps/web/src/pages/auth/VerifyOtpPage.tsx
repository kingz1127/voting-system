import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { authApi } from '../../api/authApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

type Purpose = 'REGISTRATION' | 'LOGIN' | 'RECOVERY';

/**
 * Generic OTP verification page. Reachable as:
 *   /auth/verify-otp?identifier=user@example.com&purpose=REGISTRATION
 *
 * The identifier and purpose arrive via query string because the OTP
 * flow is entered from three different contexts (registration, login,
 * recovery) with no shared in-app state yet. Phase 2 uses query params;
 * Phase 3 may move to sessionStorage once the surrounding flows exist.
 */
export function VerifyOtpPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const [params] = useSearchParams();

  const initialIdentifier = params.get('identifier') ?? '';
  const initialPurpose = (params.get('purpose') as Purpose | null) ?? 'REGISTRATION';

  const [code, setCode] = useState('');
  const [identifier, setIdentifier] = useState(initialIdentifier);
  const [purpose] = useState<Purpose>(initialPurpose);
  const [submitting, setSubmitting] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const [remaining, setRemaining] = useState<number | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setError(null);

    const errs: Record<string, string> = {};
    if (!identifier.trim()) errs.identifier = 'Enter the email address the code was sent to.';
    if (!/^\d{6}$/.test(code)) errs.code = 'Enter the 6-digit code.';
    setFieldErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSubmitting(true);
    try {
      const res = await authApi.verifyOtp({
        identifier: identifier.trim(),
        code,
        purpose,
      });
      if (!res.verified) {
        setRemaining(res.remainingAttempts ?? null);
        setError(
          res.remainingAttempts !== undefined
            ? `That code is incorrect. ${res.remainingAttempts} attempt${
                res.remainingAttempts === 1 ? '' : 's'
              } remaining.`
            : 'That code is incorrect.',
        );
        return;
      }
      // Success — Phase 2 uses a simple confirmation page. Real flows
      // (registration → voter-registration, recovery → biometric
      // reenroll) arrive in Phase 3.
      navigate('/dashboard', { replace: true });
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setError(norm.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
      style={shellStyle}
    >
      <div style={{ width: '100%', maxWidth: 420, display: 'flex', flexDirection: 'column', gap: spacing[4] }}>
        <header>
          <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.xs, textTransform: 'uppercase', letterSpacing: 0.5 }}>
            {purpose === 'RECOVERY' ? 'Account recovery' : purpose === 'LOGIN' ? 'Login verification' : 'Registration'}
          </p>
          <h1 style={{ margin: 0, fontSize: typography.size['2xl'] }}>Enter your code</h1>
          <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
            We sent a 6-digit code to your email. It expires in a few minutes.
          </p>
        </header>

        <Disclaimer compact />

        <form onSubmit={onSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
          <TextInput
            label="Email address"
            name="identifier"
            type="email"
            autoComplete="email"
            value={identifier}
            onChange={(e) => setIdentifier(e.target.value)}
            error={fieldErrors.identifier}
            disabled={submitting}
            required
          />
          <TextInput
            label="6-digit code"
            name="code"
            inputMode="numeric"
            pattern="\d{6}"
            maxLength={6}
            autoComplete="one-time-code"
            value={code}
            onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))}
            error={fieldErrors.code}
            disabled={submitting}
            required
          />

          {error && (
            <div role="alert" style={{ background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, padding: spacing[2], borderRadius: 8, fontSize: typography.size.sm }}>
              {error}
              {remaining !== null && remaining <= 0 && (
                <p style={{ margin: `${spacing[1]}px 0 0` }}>
                  Too many attempts. Request a new code or contact {config.supportEmail}.
                </p>
              )}
            </div>
          )}

          <Button type="submit" loading={submitting} fullWidth>
            {submitting ? 'Verifying…' : 'Verify code'}
          </Button>
        </form>

        <div style={{ textAlign: 'center', fontSize: typography.size.sm, color: colors.textMuted }}>
          <p style={{ margin: 0 }}>
            Didn't get the code?{' '}
            <Link to="/login" style={{ color: colors.primary }}>Go back and try again</Link>
          </p>
          <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.xs }}>
            Still stuck? Contact {config.supportEmail}.
          </p>
        </div>
      </div>
    </motion.main>
  );
}

const shellStyle: React.CSSProperties = {
  minHeight: '100vh',
  display: 'grid',
  placeItems: 'center',
  padding: spacing[4],
  background: colors.background,
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};