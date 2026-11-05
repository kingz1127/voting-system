import { useState, useEffect, type FormEvent } from 'react';
import { Link, useSearchParams } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { identityApi, type IdentityVerifyEmailResponse } from '../../api/identityApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

export function VerifyIdentityEmailPage() {
  const reduce = useReducedMotion();
  const [params] = useSearchParams();

  const appIdentityNumber = params.get('ain') ?? '';
  const identityId = params.get('id') ?? '';
  const email = params.get('email') ?? '';

  const [otp, setOtp] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [resending, setResending] = useState(false);
  const [cooldown, setCooldown] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [info, setInfo] = useState<string | null>(null);
  const [result, setResult] = useState<IdentityVerifyEmailResponse | null>(null);

  useEffect(() => {
    if (cooldown <= 0) return;
    const t = setInterval(() => setCooldown((c) => c - 1), 1000);
    return () => clearInterval(t);
  }, [cooldown]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setError(null);
    setInfo(null);

    const cleanOtp = otp.replace(/\D/g, '');
    if (cleanOtp.length !== 6) {
      setError('Please enter the 6-digit verification code.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await identityApi.verifyEmail({
        appIdentityNumber,
        otp: cleanOtp,
      });
      setResult(res);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleResend() {
    if (cooldown > 0 || resending || !identityId) return;
    setError(null);
    setInfo(null);
    setResending(true);

    try {
      const res = await identityApi.resendVerification(identityId);
      setInfo(res.message || 'A fresh code has been sent.');
      setCooldown(60);
    } catch (err) {
      setError(normalizeApiError(err).message);
    } finally {
      setResending(false);
    }
  }

  return (
    <motion.main
      id="main"
      initial={reduce ? false : { opacity: 0, y: 12 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.3, ease: [0.22, 1, 0.36, 1] }}
      style={shellStyle}
    >
      <div style={{ width: '100%', maxWidth: 440, display: 'flex', flexDirection: 'column', gap: spacing[4] }}>
        <header>
          <p style={{ margin: 0, color: colors.primary, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
            Identity Verification · Step 2
          </p>
          <h1 style={{ margin: 0, fontSize: typography.size['2xl'] }}>Confirm Your Email</h1>
          <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
            We emailed a 6-digit code to <strong>{email || 'your email'}</strong> to verify ownership.
          </p>
        </header>

        <Disclaimer compact />

        {result ? (
          <div style={{ background: colors.successSubtle, border: `1px solid ${colors.success}`, borderRadius: radius.md, padding: spacing[4], display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
            <div>
              <p style={{ margin: 0, fontWeight: 700, color: colors.success, fontSize: typography.size.lg }}>
                ✓ Email Confirmed Successfully
              </p>
              <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.sm, color: colors.text }}>
                Your App Identity Number is: <strong style={{ fontFamily: 'monospace' }}>{result.appIdentityNumber}</strong>
              </p>
            </div>

            <div style={{ padding: spacing[3], background: colors.surfaceRaised, borderRadius: radius.sm, border: `1px solid ${colors.border}`, fontSize: typography.size.xs, color: colors.textMuted }}>
              <strong>What happens next?</strong>
              <p style={{ margin: '4px 0 0' }}>
                Your application has moved into the human review queue. An election administrator will verify your jurisdictional details.
                Once approved, your <strong>Voter ID</strong> and login credentials will be issued to your email.
              </p>
            </div>

            <div style={{ display: 'flex', gap: spacing[2] }}>
              <Link to="/lookup" className="btn-primary inline-flex items-center justify-center">
                Track Status on Voter Lookup
              </Link>
            </div>
          </div>
        ) : (
          <form onSubmit={onSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
            <div style={{ padding: spacing[3], background: colors.surfaceRaised, border: `1px solid ${colors.border}`, borderRadius: radius.md }}>
              <p style={{ margin: 0, fontSize: typography.size.xs, color: colors.textMuted }}>Issued App Identity Number</p>
              <code style={{ fontSize: typography.size.md, fontWeight: 700, color: colors.text }}>
                {appIdentityNumber || 'AIN Pending'}
              </code>
            </div>

            <TextInput
              label="6-Digit Verification Code"
              name="otp"
              inputMode="numeric"
              pattern="[0-9]*"
              maxLength={6}
              autoFocus
              value={otp}
              onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
              disabled={submitting}
              required
            />

            {error && (
              <div role="alert" style={{ background: colors.dangerSubtle, color: colors.danger, padding: spacing[2], borderRadius: radius.sm, fontSize: typography.size.sm }}>
                {error}
              </div>
            )}

            {info && (
              <div role="status" style={{ background: colors.successSubtle, color: colors.success, padding: spacing[2], borderRadius: radius.sm, fontSize: typography.size.sm }}>
                {info}
              </div>
            )}

            <Button type="submit" loading={submitting} fullWidth>
              {submitting ? 'Verifying…' : 'Verify Email & Complete Registration'}
            </Button>

            {identityId && (
              <Button
                type="button"
                variant="secondary"
                onClick={handleResend}
                loading={resending}
                disabled={cooldown > 0 || resending}
                fullWidth
              >
                {cooldown > 0 ? `Resend code in ${cooldown}s` : 'Resend Code'}
              </Button>
            )}
          </form>
        )}

        <div style={{ textAlign: 'center', fontSize: typography.size.xs, color: colors.textMuted }}>
          Questions? Contact{' '}
          <a href={`mailto:${config.supportEmail}`} style={{ color: colors.primary }}>
            {config.supportEmail}
          </a>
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