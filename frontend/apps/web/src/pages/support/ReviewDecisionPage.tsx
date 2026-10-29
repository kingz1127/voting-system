import { useState } from 'react';
import { Link, useNavigate, useParams } from 'react-router-dom';
import { useMutation } from '@tanstack/react-query';
import type { ReviewDecisionRequest } from '@nv/shared';
import { voterApi } from '../../api/voterApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

/**
 * Approve or reject a single pending voter application.
 *
 * NOTE on api-reference.md gap: there is NO GET /voters/{id} endpoint.
 * The reviewer navigated here from /voters/pending-review, so the URL
 * has `id` but the page has no row data to show. This means:
 *   - We cannot display the applicant's name, selfie, or details.
 *   - The reviewer must approve/reject based on the queue row alone.
 *
 * This is a REAL backend limitation, not a frontend omission. The
 * Master Frontend Prompt §3.2/§3.3 asks for facial comparison and
 * identity cross-check on this screen. Neither is possible with the
 * current API. Flagged in docs/frontend-guide.md as a Phase 2 blocker.
 */
export function ReviewDecisionPage() {
  const { id } = useParams<{ id: string }>();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);

  const [reason, setReason] = useState('');
  const [error, setError] = useState<string | null>(null);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});

  const mutation = useMutation({
    mutationFn: (payload: ReviewDecisionRequest) => voterApi.decide(id!, payload),
    onSuccess: () => navigate('/support/pending', { replace: true }),
    onError: (err) => {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      setError(norm.message);
    },
  });

  if (!user || (user.role !== 'ADMIN' && user.role !== 'SUPER_ADMIN')) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Access denied</h1>
        <Link to="/" style={{ color: colors.primary }}>← Back to home</Link>
      </main>
    );
  }
  if (!id) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Invalid link</h1>
        <p style={{ color: colors.textMuted }}>No application ID was provided.</p>
        <Link to="/support/pending" style={{ color: colors.primary }}>← Back to queue</Link>
      </main>
    );
  }

  function approve() {
    setError(null);
    mutation.mutate({ decision: 'APPROVED', reason: null });
  }

  function reject() {
    setError(null);
    if (!reason.trim()) {
      setFieldErrors({ reason: 'A reason is required when rejecting an application.' });
      return;
    }
    setFieldErrors({});
    mutation.mutate({ decision: 'REJECTED', reason: reason.trim() });
  }

  return (
    <main style={shellStyle}>
      <header style={{ marginBottom: spacing[4] }}>
        <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.xs, textTransform: 'uppercase', letterSpacing: 0.5 }}>
          Review application
        </p>
        <h1 style={h1Style}>Decision for {id.slice(0, 8)}…</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          This action is recorded in the immutable audit log.
        </p>
      </header>

      <Disclaimer compact />

      {/* Honest gap banner — see file header comment */}
      <div
        role="note"
        style={{
          marginTop: spacing[4],
          padding: spacing[3],
          background: colors.warningSubtle,
          border: `1px solid ${colors.warning}`,
          borderRadius: radius.md,
          color: colors.text,
          fontSize: typography.size.sm,
        }}
      >
        <strong>Limited review context.</strong> The backend does not currently
        expose a <code>GET /voters/{"{id}"}</code> endpoint, so this page cannot
        show the applicant's name, selfie, or identity cross-check. Review from
        the queue row and your support channels before deciding. This is a
        documented backend gap.
      </div>

      <section style={{ marginTop: spacing[6] }}>
        <h2 style={{ fontSize: typography.size.lg, margin: 0 }}>Approve</h2>
        <p style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
          Approval triggers Voter ID issuance and a credential email to the applicant.
        </p>
        <div style={{ marginTop: spacing[2] }}>
          <Button
            onClick={approve}
            loading={mutation.isPending && mutation.variables?.decision === 'APPROVED'}
            disabled={mutation.isPending}
          >
            Approve application
          </Button>
        </div>
      </section>

      <hr style={{ margin: `${spacing[6]}px 0`, border: 0, borderTop: `1px solid ${colors.border}` }} />

      <section>
        <h2 style={{ fontSize: typography.size.lg, margin: 0 }}>Reject</h2>
        <p style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
          A reason is required. The applicant will see it in the outcome email.
        </p>
        <div style={{ marginTop: spacing[2], display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
          <TextInput
            label="Rejection reason"
            name="reason"
            value={reason}
            onChange={(e) => setReason(e.target.value)}
            error={fieldErrors.reason}
            disabled={mutation.isPending}
            required
          />
          <div>
            <Button
              variant="danger"
              onClick={reject}
              loading={mutation.isPending && mutation.variables?.decision === 'REJECTED'}
              disabled={mutation.isPending}
            >
              Reject application
            </Button>
          </div>
        </div>
      </section>

      {error && (
        <div
          role="alert"
          style={{
            marginTop: spacing[4],
            background: colors.dangerSubtle,
            border: `1px solid ${colors.danger}`,
            color: colors.danger,
            padding: spacing[2],
            borderRadius: 8,
            fontSize: typography.size.sm,
          }}
        >
          {error}
        </div>
      )}

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3] }}>
        <Link to="/support/pending" style={{ color: colors.primary }}>
          ← Back to queue
        </Link>
        <span style={{ color: colors.textMuted, fontSize: typography.size.xs }}>
          Need help? {config.supportEmail}
        </span>
      </footer>
    </main>
  );
}

const shellStyle: React.CSSProperties = {
  maxWidth: 720,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};

const h1Style: React.CSSProperties = {
  margin: 0,
  fontSize: typography.size['2xl'],
};