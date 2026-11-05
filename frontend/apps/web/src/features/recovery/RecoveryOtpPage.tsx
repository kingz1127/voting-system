import { useState, type FormEvent } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { recoveryApi } from '../../api/recoveryApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { RecoveryWizardShell } from './RecoveryWizardShell';

export function RecoveryOtpPage() {
  const { recoveryId } = useParams<{ recoveryId: string }>();
  const navigate = useNavigate();
  const [otp, setOtp] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldError, setFieldError] = useState<string | undefined>();
  const [formError, setFormError] = useState<string | null>(null);
  const [restart, setRestart] = useState(false);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (!recoveryId || submitting) return;
    setFormError(null);
    setFieldError(undefined);
    setRestart(false);

    const code = otp.replace(/\D/g, '');
    if (code.length !== 6) {
      setFieldError('Enter the 6-digit code from your email.');
      return;
    }

    setSubmitting(true);
    try {
      await recoveryApi.confirmOtp({ recoveryId, otp: code });
      navigate(`/recovery/${recoveryId}/biometric`, { replace: true });
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.status === 400) {
        setFieldError('That code is incorrect or has expired.');
        return;
      }
      if (norm.status === 404) {
        setFormError('This recovery link is no longer valid.');
        setRestart(true);
        return;
      }
      if (norm.status === 409) {
        setFormError(
          'This recovery is not in the OTP stage. Please restart recovery.',
        );
        setRestart(true);
        return;
      }
      setFormError(norm.message);
    } finally {
      setSubmitting(false);
    }
  }

  if (!recoveryId) {
    return (
      <RecoveryWizardShell
        step={2}
        title="Recovery link missing"
        intro="Open the recovery link from your email, or start again."
        backTo="/recovery"
      >
        <p className="m-0 text-sm text-text-muted">
          <Link to="/recovery" className="text-primary">
            Restart recovery →
          </Link>
        </p>
      </RecoveryWizardShell>
    );
  }

  return (
    <RecoveryWizardShell
      step={2}
      title="Enter your verification code"
      intro="We emailed a 6-digit code to the address on file. It expires shortly."
      backTo="/recovery"
    >
      <form onSubmit={onSubmit} noValidate className="flex flex-col gap-3">
        <TextInput
          label="Verification code"
          name="otp"
          type="text"
          inputMode="numeric"
          pattern="[0-9]*"
          maxLength={6}
          autoComplete="one-time-code"
          autoFocus
          value={otp}
          onChange={(e) => setOtp(e.target.value.replace(/\D/g, '').slice(0, 6))}
          error={fieldError}
          hint="6 digits, from the recovery email."
          disabled={submitting}
          required
        />

        {formError && (
          <div
            role="alert"
            className="rounded-md border border-danger bg-danger-subtle p-3 text-sm text-danger"
          >
            {formError}
            {restart && (
              <>
                {' '}
                <Link to="/recovery" className="text-primary underline">
                  Restart recovery →
                </Link>
              </>
            )}
          </div>
        )}

        <Button type="submit" loading={submitting} fullWidth>
          {submitting ? 'Verifying…' : 'Verify code'}
        </Button>
      </form>
    </RecoveryWizardShell>
  );
}