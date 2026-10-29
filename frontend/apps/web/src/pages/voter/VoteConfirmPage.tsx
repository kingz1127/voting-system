import { useMemo, useState } from 'react';
import { Link, useNavigate, useParams, useSearchParams } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { CastVoteRequest, CastVoteResponse } from '@nv/shared';
import { ballotApi } from '../../api/ballotApi';
import { voteApi } from '../../api/voteApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

/**
 * Vote confirmation.
 *
 * Notes on correctness:
 *  - Requires an explicit click; does NOT auto-submit on mount.
 *  - Generates a fresh `clientIdempotencyKey` per submit action (not per
 *    render), so accidental double-clicks don't produce two POSTs.
 *  - No auto-retry on network failure. Shows a "we couldn't confirm"
 *    uncertainty screen because the backend does not yet honor
 *    clientIdempotencyKey — see api-reference.md.
 *  - Irreversibility warning is prominent, not buried.
 */
export function VoteConfirmPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const params = useParams<{ officeId: string }>();
  const [query] = useSearchParams();
  const user = useAuthStore((s) => s.user);

  const officeId = params.officeId ?? '';
  const candidateId = query.get('candidateId') ?? '';
  const cycleId = query.get('cycleId') ?? '';

  // Fetch ballot to get the candidate's display name + office title.
  // We could pass these via query string, but a round-trip is safer
  // (defends against a stale or edited URL — the backend is the source
  // of truth for candidates). Cheap: ballot is small and cached.
  const ballotQuery = useQuery({
    queryKey: ['ballot', cycleId],
    queryFn: () => ballotApi.myBallot(cycleId),
    enabled: !!cycleId,
    staleTime: 10_000,
  });

  const office = useMemo(
    () => ballotQuery.data?.offices.find((o) => o.officeId === officeId),
    [ballotQuery.data, officeId],
  );
  const candidate = useMemo(
    () => office?.candidates.find((c) => c.id === candidateId),
    [office, candidateId],
  );

  const [confirmed, setConfirmed] = useState(false);
  const [uncertain, setUncertain] = useState(false);
  const [submitError, setSubmitError] = useState<string | null>(null);

  const mutation = useMutation<CastVoteResponse, unknown, CastVoteRequest>({
    mutationFn: voteApi.castVote,
    onSuccess: (data) => {
      navigate(
        `/voter/receipt?token=${encodeURIComponent(data.ballotToken)}&acceptedAt=${encodeURIComponent(data.acceptedAt)}`,
        { replace: true },
      );
    },
    onError: (err) => {
      const norm = normalizeApiError(err);
      // Distinguish network uncertainty from a definite rejection.
      if (norm.status === 0) {
        setUncertain(true);
        return;
      }
      setSubmitError(norm.message);
    },
  });

  function onSubmit() {
    if (!confirmed || !user || !cycleId || !officeId || !candidateId) return;
    if (mutation.isPending) return; // guard against double-click
    setSubmitError(null);
    setUncertain(false);

    mutation.mutate({
      electionCycleId: cycleId,
      officeId,
      candidateId,
      // Fresh UUID per submit. Do NOT reuse across retries.
      clientIdempotencyKey: crypto.randomUUID(),
    });
  }

  // ---- Guards ---------------------------------------------------------
  if (!user || user.role !== 'VOTER') {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Access denied</h1>
        <Link to="/dashboard" style={{ color: colors.primary }}>
          ← Back to dashboard
        </Link>
      </main>
    );
  }

  if (!cycleId || !officeId || !candidateId) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Invalid link</h1>
        <p style={{ color: colors.textMuted }}>
          This page must be reached from your ballot.
        </p>
        <Link to="/voter/ballot" style={{ color: colors.primary }}>
          ← Back to ballot
        </Link>
      </main>
    );
  }

  if (ballotQuery.isPending) {
    return (
      <main style={shellStyle} aria-busy="true">
        <div style={{ height: 240, background: colors.surface, borderRadius: radius.md }} />
      </main>
    );
  }

  if (ballotQuery.isError) {
    const norm = normalizeApiError(ballotQuery.error);
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Couldn't load ballot details</h1>
        <p style={{ color: colors.danger }}>{norm.message}</p>
        <Link to="/voter/ballot" style={{ color: colors.primary }}>
          ← Back to ballot
        </Link>
      </main>
    );
  }

  if (!office || !candidate) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Candidate not found</h1>
        <p style={{ color: colors.textMuted }}>
          This candidate is no longer on your ballot. Reload your ballot to see
          the current options.
        </p>
        <Link to="/voter/ballot" style={{ color: colors.primary }}>
          ← Back to ballot
        </Link>
      </main>
    );
  }

  // ---- Uncertain outcome ---------------------------------------------
  if (uncertain) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>We couldn't confirm your vote</h1>
        <div
          role="alert"
          style={{
            marginTop: spacing[3],
            background: colors.warningSubtle,
            border: `1px solid ${colors.warning}`,
            color: colors.text,
            padding: spacing[4],
            borderRadius: radius.md,
          }}
        >
          <p style={{ margin: 0, fontWeight: 600 }}>
            Your connection dropped before we heard back from the server.
          </p>
          <p style={{ margin: `${spacing[2]}px 0 0`, fontSize: typography.size.sm }}>
            <strong>Do not submit again automatically.</strong> Your vote may
            have been recorded. Returning to your ballot will show whether this
            office has already accepted your vote.
          </p>
          <p style={{ margin: `${spacing[2]}px 0 0`, fontSize: typography.size.sm }}>
            If the ballot still shows the office as "not voted" and you want to
            try again, you may do so. If it shows "voted", you are done. If you
            are unsure, contact support at {config.supportEmail} — do not keep
            retrying.
          </p>
        </div>
        <div style={{ marginTop: spacing[4] }}>
          <Link
            to="/voter/ballot"
            style={{
              display: 'inline-block',
              padding: `${spacing[2]}px ${spacing[4]}px`,
              borderRadius: radius.md,
              background: colors.primary,
              color: colors.textOnPrimary,
              textDecoration: 'none',
              fontWeight: 600,
            }}
          >
            Return to ballot
          </Link>
        </div>
      </main>
    );
  }

  // ---- Confirm --------------------------------------------------------
  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.2 }}
      style={shellStyle}
    >
      <header style={{ marginBottom: spacing[4] }}>
        <p
          style={{
            margin: 0,
            color: colors.primary,
            fontWeight: 600,
            fontSize: typography.size.xs,
            letterSpacing: 0.5,
            textTransform: 'uppercase',
          }}
        >
          Confirm your vote
        </p>
        <h1 style={h1Style}>{officeTitle(office.officeType)} — {office.jurisdictionValue}</h1>
      </header>

      <Disclaimer compact />

      <section
        style={{
          marginTop: spacing[4],
          border: `1px solid ${colors.border}`,
          borderRadius: radius.md,
          background: colors.surfaceRaised,
          padding: spacing[5],
        }}
      >
        <p style={{ margin: 0, fontSize: typography.size.sm, color: colors.textMuted }}>
          You are about to vote for
        </p>
        <p style={{ margin: `${spacing[2]}px 0 0`, fontSize: typography.size.xl, fontWeight: 700 }}>
          {candidate.name}
        </p>
        {candidate.partyName && (
          <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted }}>
            {candidate.partyName}
          </p>
        )}
      </section>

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
        <strong>This cannot be undone.</strong> Once you submit, your vote for
        this office is final. Your choice will not be shown on your receipt.
      </div>

      <label
        style={{
          display: 'flex',
          alignItems: 'flex-start',
          gap: spacing[2],
          marginTop: spacing[4],
          fontSize: typography.size.sm,
          color: colors.text,
          cursor: 'pointer',
        }}
      >
        <input
          type="checkbox"
          checked={confirmed}
          onChange={(e) => setConfirmed(e.target.checked)}
          disabled={mutation.isPending}
          style={{ marginTop: 2, minWidth: 18, minHeight: 18 }}
        />
        <span>
          I understand that my vote for <strong>{officeTitle(office.officeType)}</strong> is final
          and cannot be changed.
        </span>
      </label>

      {submitError && (
        <div
          role="alert"
          style={{
            marginTop: spacing[3],
            background: colors.dangerSubtle,
            border: `1px solid ${colors.danger}`,
            color: colors.danger,
            padding: spacing[3],
            borderRadius: radius.md,
            fontSize: typography.size.sm,
          }}
        >
          {submitError}
        </div>
      )}

      <div style={{ marginTop: spacing[4], display: 'flex', gap: spacing[2], flexWrap: 'wrap' }}>
        <Button
          onClick={onSubmit}
          loading={mutation.isPending}
          disabled={!confirmed || mutation.isPending}
        >
          {mutation.isPending ? 'Submitting…' : 'Submit my vote'}
        </Button>
        <Link
          to="/voter/ballot"
          style={{
            display: 'inline-flex',
            alignItems: 'center',
            padding: `${spacing[2]}px ${spacing[4]}px`,
            color: colors.text,
            textDecoration: 'none',
            border: `1px solid ${colors.border}`,
            borderRadius: radius.md,
            fontSize: typography.size.md,
            fontWeight: 600,
          }}
        >
          Cancel
        </Link>
      </div>
    </motion.main>
  );
}

function officeTitle(type: string): string {
  switch (type) {
    case 'PRESIDENT': return 'President';
    case 'GOVERNOR': return 'Governor';
    case 'SENATOR': return 'Senator';
    case 'HOUSE_OF_REPS': return 'House of Representatives';
    case 'CHAIRMAN': return 'Chairman';
    case 'COUNCILLOR': return 'Councillor';
    default: return type;
  }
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