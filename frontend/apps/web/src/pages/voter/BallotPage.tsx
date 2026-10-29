import { useMemo } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { Ballot, BallotOffice, ElectionCycle } from '@nv/shared';
import { electionApi } from '../../api/electionApi';
import { ballotApi } from '../../api/ballotApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

/**
 * Ballot page. Two-step query:
 *   1. GET /elections → first cycle with status ACTIVE
 *   2. GET /ballot/me?electionCycleId=<id> → offices + candidates
 *
 * No geolocation capture. The documented POST /votes body has no
 * location field; adding UI that claims otherwise would be misleading.
 * Flagged in docs/frontend-guide.md.
 */
export function BallotPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);

  const cycleQuery = useQuery({
    queryKey: ['elections', 'active'],
    queryFn: async (): Promise<ElectionCycle | null> => {
      const cycles = await electionApi.listCycles();
      return cycles.find((c) => c.status === 'ACTIVE') ?? null;
    },
    staleTime: 30_000,
  });

  const ballotQuery = useQuery({
    queryKey: ['ballot', cycleQuery.data?.id],
    queryFn: () => ballotApi.myBallot(cycleQuery.data!.id),
    enabled: !!cycleQuery.data?.id,
    staleTime: 10_000,
  });

  // ---- Guards ---------------------------------------------------------
  if (!user || user.role !== 'VOTER') {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Access denied</h1>
        <p style={{ color: colors.textMuted }}>
          Only voters can view a ballot.
        </p>
        <Link to="/dashboard" style={{ color: colors.primary }}>
          ← Back to dashboard
        </Link>
      </main>
    );
  }

  if (cycleQuery.isPending) return <LoadingScreen message="Loading active election…" />;

  if (cycleQuery.isError) {
    return <ErrorScreen error={cycleQuery.error} onRetry={cycleQuery.refetch} />;
  }

  if (cycleQuery.data === null) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>No active election</h1>
        <p style={{ color: colors.textMuted }}>
          There is no election currently open for voting. Check back when
          a Super Admin activates one.
        </p>
        <Link to="/dashboard" style={{ color: colors.primary }}>
          ← Back to dashboard
        </Link>
      </main>
    );
  }

  if (ballotQuery.isPending) return <LoadingScreen message="Loading your ballot…" />;

  if (ballotQuery.isError) {
    return <ErrorScreen error={ballotQuery.error} onRetry={ballotQuery.refetch} />;
  }

  const ballot = ballotQuery.data;
  const cycle = cycleQuery.data;

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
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
          {cycle.year} election · Active
        </p>
        <h1 style={h1Style}>Your ballot</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          You can vote once per office. Your ballot only shows races in your
          registered jurisdiction.
        </p>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.xs }}>
          Voting closes {formatDate(cycle.endDateTime)}.
        </p>
      </header>

      <Disclaimer compact />

      {ballot.offices.length === 0 ? (
        <EmptyBallot />
      ) : (
        <div style={{ marginTop: spacing[6], display: 'flex', flexDirection: 'column', gap: spacing[4] }}>
          {ballot.offices.map((office) => (
            <OfficeCard key={office.officeId} office={office} cycleId={cycle.id} />
          ))}
        </div>
      )}

      <footer style={{ marginTop: spacing[6], display: 'flex', justifyContent: 'space-between', flexWrap: 'wrap', gap: spacing[2] }}>
        <Link to="/dashboard" style={{ color: colors.primary }}>
          ← Back to dashboard
        </Link>
        <span style={{ color: colors.textMuted, fontSize: typography.size.xs }}>
          Need help? {config.supportEmail}
        </span>
      </footer>
    </motion.main>
  );
}

function OfficeCard({ office, cycleId }: { office: BallotOffice; cycleId: string }) {
  const hasCandidates = office.candidates.length > 0;
  const canVote = hasCandidates && !office.hasVoted;

  return (
    <section
      aria-labelledby={`office-${office.officeId}`}
      style={{
        border: `1px solid ${colors.border}`,
        borderRadius: radius.md,
        background: colors.surfaceRaised,
        overflow: 'hidden',
      }}
    >
      <header
        style={{
          padding: spacing[3],
          background: colors.surface,
          borderBottom: `1px solid ${colors.border}`,
          display: 'flex',
          justifyContent: 'space-between',
          alignItems: 'center',
          flexWrap: 'wrap',
          gap: spacing[2],
        }}
      >
        <div>
          <h2
            id={`office-${office.officeId}`}
            style={{ margin: 0, fontSize: typography.size.lg }}
          >
            {officeTitle(office.officeType)} — {office.jurisdictionValue}
          </h2>
          <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.xs, color: colors.textMuted }}>
            {office.candidates.length} candidate{office.candidates.length === 1 ? '' : 's'}
          </p>
        </div>
        {office.hasVoted ? (
          <span
            aria-label="You have already voted for this office"
            style={{
              padding: `4px ${spacing[3]}px`,
              borderRadius: radius.pill,
              background: colors.successSubtle,
              color: colors.success,
              fontSize: typography.size.xs,
              fontWeight: 600,
            }}
          >
            ✓ Voted
          </span>
        ) : null}
      </header>

      <div style={{ padding: spacing[3] }}>
        {!hasCandidates ? (
          <div
            role="note"
            style={{
              padding: spacing[3],
              background: colors.warningSubtle,
              border: `1px solid ${colors.warning}`,
              borderRadius: radius.sm,
              fontSize: typography.size.sm,
              color: colors.text,
            }}
          >
            <strong>No approved candidates yet.</strong> The backend has not
            published candidates for this office. This is a known limitation —
            candidates appear here once they are approved and the
            candidate-service integration is complete.
          </div>
        ) : office.hasVoted ? (
          <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
            Your vote for this office has been recorded. The backend does not
            reveal your choice.
          </p>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
            {office.candidates.map((c) => (
              <Link
                key={c.id}
                to={`/voter/vote/${office.officeId}?cycleId=${encodeURIComponent(cycleId)}&candidateId=${encodeURIComponent(c.id)}`}
                style={{
                  textDecoration: 'none',
                  color: colors.text,
                  padding: spacing[3],
                  borderRadius: radius.sm,
                  border: `1px solid ${colors.border}`,
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  background: colors.surfaceRaised,
                }}
              >
                <div>
                  <div style={{ fontWeight: 600 }}>{c.name}</div>
                  {c.partyName && (
                    <div style={{ fontSize: typography.size.xs, color: colors.textMuted }}>
                      {c.partyName}
                    </div>
                  )}
                </div>
                <span style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
                  Select →
                </span>
              </Link>
            ))}
          </div>
        )}

        {canVote && (
          <p style={{ margin: `${spacing[2]}px 0 0`, color: colors.textMuted, fontSize: typography.size.xs }}>
            You can vote once for this office.
          </p>
        )}
      </div>
    </section>
  );
}

function EmptyBallot() {
  return (
    <div
      role="note"
      style={{
        marginTop: spacing[6],
        padding: spacing[6],
        background: colors.surface,
        border: `1px solid ${colors.border}`,
        borderRadius: radius.md,
        textAlign: 'center',
        color: colors.textMuted,
      }}
    >
      <p style={{ margin: 0, fontWeight: 600, color: colors.text }}>
        No offices in your jurisdiction
      </p>
      <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.sm }}>
        There are no races open for your registered state, LGA, or ward in
        this election cycle. If this looks wrong, contact support at{' '}
        {config.supportEmail}.
      </p>
    </div>
  );
}

function LoadingScreen({ message }: { message: string }) {
  return (
    <main style={shellStyle} aria-busy="true" aria-label={message}>
      <div style={{ height: 32, width: 260, background: colors.surface, borderRadius: radius.sm }} />
      <div style={{ height: 14, width: 380, background: colors.surface, borderRadius: radius.sm, marginTop: spacing[2] }} />
      <div style={{ marginTop: spacing[6], display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
        {[0, 1, 2].map((i) => (
          <div
            key={i}
            style={{
              height: 96,
              background: colors.surface,
              borderRadius: radius.md,
              opacity: 1 - i * 0.15,
            }}
          />
        ))}
      </div>
    </main>
  );
}

function ErrorScreen({
  error,
  onRetry,
}: {
  error: unknown;
  onRetry: () => void;
}) {
  const norm = normalizeApiError(error);
  return (
    <main style={shellStyle}>
      <h1 style={h1Style}>Couldn't load your ballot</h1>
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
        {norm.message}
        {norm.correlationId && (
          <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.xs }}>
            Reference: <code>{norm.correlationId}</code>
          </p>
        )}
      </div>
      <div style={{ marginTop: spacing[4], display: 'flex', gap: spacing[2] }}>
        <Button onClick={onRetry}>Try again</Button>
        <Link to="/dashboard" style={{ color: colors.primary, alignSelf: 'center' }}>
          Back to dashboard
        </Link>
      </div>
    </main>
  );
}

function officeTitle(type: BallotOffice['officeType']): string {
  switch (type) {
    case 'PRESIDENT': return 'President';
    case 'GOVERNOR': return 'Governor';
    case 'SENATOR': return 'Senator';
    case 'HOUSE_OF_REPS': return 'House of Representatives';
    case 'CHAIRMAN': return 'Chairman';
    case 'COUNCILLOR': return 'Councillor';
  }
}

function formatDate(iso: string): string {
  try {
    return new Date(iso).toLocaleString();
  } catch {
    return iso;
  }
}

const shellStyle: React.CSSProperties = {
  maxWidth: 960,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};

const h1Style: React.CSSProperties = {
  margin: 0,
  fontSize: typography.size['2xl'],
};