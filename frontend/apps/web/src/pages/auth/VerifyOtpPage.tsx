import { useState, useEffect, type FormEvent } from 'react';
import { Link, useNavigate, useSearchParams } from 'react-router-dom';
import { motion, useReducedMotion } from 'framer-motion';
import { authApi } from '../../api/authApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

type Purpose = 'REGISTRATION' | 'LOGIN' | 'RECOVERY';

export function VerifyOtpPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const [params] = useSearchParams();

  const userId = params.get('userId') ?? params.get('identifier') ?? '';
  const initialPurpose = (params.get('purpose') as Purpose | null) ?? 'REGISTRATION';

  const [code, setCode] = useState('');
  const [purpose] = useState<Purpose>(initialPurpose);
  const [submitting, setSubmitting] = useState(false);
  const [resending, setResending] = useState(false);
  const [cooldown, setCooldown] = useState(0);
  const [error, setError] = useState<string | null>(null);
  const [infoMessage, setInfoMessage] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  // Countdown timer for resend cooldown
  useEffect(() => {
    if (cooldown <= 0) return;
    const interval = setInterval(() => {
      setCooldown((prev) => prev - 1);
    }, 1000);
    return () => clearInterval(interval);
  }, [cooldown]);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setError(null);
    setInfoMessage(null);

    const errs: Record<string, string> = {};
    if (!userId.trim()) errs.userId = 'User ID is missing. Please restart authentication.';
    if (!/^\d{6}$/.test(code)) errs.code = 'Enter the 6-digit code.';
    setFieldErrors(errs);
    if (Object.keys(errs).length > 0) return;

    setSubmitting(true);
    try {
      await authApi.verifyOtp({
        userId: userId.trim(),
        code: code.trim(),
        purpose,
      });

      // On successful verification, redirect to dashboard or appropriate step
      navigate('/dashboard', { replace: true });
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setError(norm.message);
    } finally {
      setSubmitting(false);
    }
  }

  async function handleResend() {
    if (cooldown > 0 || resending || !userId) return;
    setError(null);
    setInfoMessage(null);
    setResending(true);

    try {
      const res = await authApi.resendOtp({
        userId: userId.trim(),
        purpose,
      });
      setInfoMessage(res.message || 'A new verification code has been dispatched.');
      setCooldown(60); // 60s cooldown
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.status === 429 && norm.retryAfterSeconds) {
        setCooldown(norm.retryAfterSeconds);
      }
      setError(norm.message);
    } finally {
      setResending(false);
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
            {purpose === 'RECOVERY' ? 'Account recovery' : purpose === 'LOGIN' ? 'Login verification' : 'Registration verification'}
          </p>
          <h1 style={{ margin: 0, fontSize: typography.size['2xl'] }}>Enter verification code</h1>
          <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
            We dispatched a 6-digit one-time code to your contact address on file.
          </p>
        </header>

        <Disclaimer compact />

        <form onSubmit={onSubmit} noValidate style={{ display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
          <TextInput
            label="6-digit verification code"
            name="code"
            inputMode="numeric"
            pattern="\d{6}"
            maxLength={6}
            autoComplete="one-time-code"
            autoFocus
            value={code}
            onChange={(e) => setCode(e.target.value.replace(/\D/g, ''))}
            error={fieldErrors.code}
            disabled={submitting}
            required
          />

          {error && (
            <div role="alert" style={{ background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, padding: spacing[2], borderRadius: 8, fontSize: typography.size.sm }}>
              {error}
            </div>
          )}

          {infoMessage && (
            <div role="status" style={{ background: colors.successSubtle, border: `1px solid ${colors.success}`, color: colors.success, padding: spacing[2], borderRadius: 8, fontSize: typography.size.sm }}>
              {infoMessage}
            </div>
          )}

          <Button type="submit" loading={submitting} fullWidth>
            {submitting ? 'Verifying…' : 'Verify code'}
          </Button>

          <Button
            type="button"
            variant="secondary"
            onClick={handleResend}
            loading={resending}
            disabled={cooldown > 0 || resending}
            fullWidth
          >
            {cooldown > 0 ? `Resend code in ${cooldown}s` : 'Resend code'}
          </Button>
        </form>

        <div style={{ textAlign: 'center', fontSize: typography.size.sm, color: colors.textMuted }}>
          <p style={{ margin: 0 }}>
            Wrong account details?{' '}
            <Link to="/login" style={{ color: colors.primary }}>Return to sign in</Link>
          </p>
          <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.xs }}>
            Support: {config.supportEmail}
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