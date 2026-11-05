import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { config } from '../../constants/config';
import { Button } from '../../components/Button';
import { RecoveryWizardShell } from './RecoveryWizardShell';

/**
 * Stage 3 — Biometric re-enrollment.
 *
 * The biometric challenge is React Native-only. The web app never
 * calls POST /auth/recovery/confirm-biometric. Instead, users open the
 * mobile app via a deep link, complete the biometric there, and then
 * return to this page to continue to the cooling-off completion step.
 *
 * No backend poll exists for biometric state, so "I've completed this
 * on my phone" is a manual advance button. The actual gate is the
 * `complete` endpoint's 409 until cooling-off has elapsed.
 */
export function RecoveryBiometricPage() {
  const { recoveryId } = useParams<{ recoveryId: string }>();
  const navigate = useNavigate();
  const [copied, setCopied] = useState(false);

  if (!recoveryId) {
    return (
      <RecoveryWizardShell
        step={3}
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

  const deepLink = config.mobileRecoveryDeepLink.replace(
    '{recoveryId}',
    recoveryId,
  );

  async function copyLink() {
    try {
      await navigator.clipboard.writeText(deepLink);
      setCopied(true);
      setTimeout(() => setCopied(false), 2000);
    } catch {
      /* clipboard may be blocked — do nothing, the URL is visible */
    }
  }

  return (
    <RecoveryWizardShell
      step={3}
      title="Confirm it's you in the mobile app"
      intro={`For your security, biometric re-enrollment must be completed in the ${config.appName} mobile app. Open the app to finish this step, then return here.`}
      backTo="/recovery"
    >
      <div className="flex flex-col gap-3">
        <div className="rounded-md border border-border bg-surface p-3">
          <p className="m-0 text-xs uppercase tracking-wider text-text-muted">
            Mobile deep link
          </p>
          <code className="block break-all mt-1 text-xs font-mono text-text">
            {deepLink}
          </code>
          <div className="mt-2 flex gap-2">
            <Button
              type="button"
              variant="secondary"
              onClick={copyLink}
              aria-live="polite"
            >
              {copied ? 'Copied' : 'Copy link'}
            </Button>
            <a
              href={deepLink}
              className="btn-primary inline-flex items-center justify-center"
            >
              Open mobile app
            </a>
          </div>
        </div>

        <p className="m-0 text-sm text-text-muted">
          On the same phone? Tap <strong>Open mobile app</strong> above. On a
          desktop? Copy the link and send it to yourself, or open it on your
          phone.
        </p>

        <Button
          type="button"
          fullWidth
          onClick={() => navigate(`/recovery/${recoveryId}/complete`)}
        >
          I've completed this on my phone → Continue
        </Button>

        <p className="m-0 text-xs text-text-muted text-center">
          After biometric confirmation, recovery still requires a 24-hour
          cooling-off period before the password can be reset.
        </p>
      </div>
    </RecoveryWizardShell>
  );
}