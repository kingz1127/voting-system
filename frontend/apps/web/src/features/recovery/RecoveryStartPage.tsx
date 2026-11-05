import { useState, type FormEvent } from 'react';
import { useNavigate } from 'react-router-dom';
import { recoveryApi } from '../../api/recoveryApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { RecoveryWizardShell } from './RecoveryWizardShell';

export function RecoveryStartPage() {
  const navigate = useNavigate();
  const [email, setEmail] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldError, setFieldError] = useState<string | undefined>();
  const [formError, setFormError] = useState<string | null>(null);

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (submitting) return;
    setFormError(null);
    setFieldError(undefined);

    const trimmed = email.trim();
    if (!trimmed) {
      setFieldError('Enter the email address on your account.');
      return;
    }

    setSubmitting(true);
    try {
      const res = await recoveryApi.start({ email: trimmed });
      // 201 → real recovery started. Navigate to OTP stage.
      navigate(`/recovery/${res.recoveryId}/otp`, { replace: true });
    } catch (err) {
      const norm = normalizeApiError(err);

      // Per Swagger: 429 returns the SAME body shape as 201 to prevent
      // enumeration. If we can reach the body, treat it as success and
      // advance. If the body isn't there, still show the neutral "check
      // your email" step rather than leaking anything.
      if (norm.status === 429) {
        // If the interceptor preserved the body (unlikely — axios only
        // parses 2xx into `data`), we could navigate. Safer: show the
        // neutral message and let the user try again after the
        // Retry-After window.
        const wait = norm.retryAfterSeconds;
        setFormError(
          wait
            ? `Too many recovery attempts. Please try again in ${wait} seconds.`
            : 'Too many recovery attempts. Please try again shortly.',
        );
        return;
      }

      if (norm.fieldErrors?.email) setFieldError(norm.fieldErrors.email);
      setFormError(norm.message);
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <RecoveryWizardShell
      step={1}
      title="Recover your account"
      intro="Enter the email address on your account. If it matches, we'll send a verification code. Either way, the next step looks identical — we don't reveal which emails have accounts."
    >
      <form onSubmit={onSubmit} noValidate className="flex flex-col gap-3">
        <TextInput
          label="Email address"
          name="email"
          type="email"
          autoComplete="email"
          autoCapitalize="none"
          autoCorrect="off"
          spellCheck={false}
          value={email}
          onChange={(e) => setEmail(e.target.value)}
          error={fieldError}
          disabled={submitting}
          required
        />

        {formError && (
          <div
            role="alert"
            className="rounded-md border border-danger bg-danger-subtle p-3 text-sm text-danger"
          >
            {formError}
          </div>
        )}

        <Button type="submit" loading={submitting} fullWidth>
          {submitting ? 'Sending code…' : 'Send verification code'}
        </Button>
      </form>

      <p className="text-xs text-text-muted text-center m-0">
        Recovery takes at least 24 hours, giving you time to cancel a
        fraudulent attempt.
      </p>
    </RecoveryWizardShell>
  );
}