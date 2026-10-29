import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { AuditEntry } from '@nv/shared';
import { auditApi } from '../../api/auditApi';
import { electionApi } from '../../api/electionApi';
import { voterApi } from '../../api/voterApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

export function SuperAdminDashboardPage() {
  const reduce = useReducedMotion();
  const [auditPage, setAuditPage] = useState(0);

  const cyclesQuery = useQuery({
    queryKey: ['super', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 30_000,
  });

  const queueQuery = useQuery({
    queryKey: ['super', 'queue-count'],
    queryFn: () => voterApi.listPendingReview(0, 1),
    refetchInterval: 30_000,
  });

  const auditQuery = useQuery({
    queryKey: ['super', 'audit', auditPage],
    queryFn: () => auditApi.list({ page: auditPage, size: 10 }),
    staleTime: 10_000,
  });

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      style={shellStyle}
    >
      <header style={{ marginBottom: spacing[4] }}>
        <p style={{ margin: 0, color: colors.primary, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
          Super Admin dashboard
        </p>
        <h1 style={h1Style}>System overview</h1>
      </header>

      <Disclaimer compact />

      <section style={{ marginTop: spacing[6], display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: spacing[3] }}>
        <Card title="Elections">
          {cyclesQuery.isPending ? (
            <Skel />
          ) : cyclesQuery.isError ? (
            <Err error={cyclesQuery.error} />
          ) : (
            <>
              <p style={{ margin: 0, fontSize: typography.size['3xl'], fontWeight: 700 }}>
                {cyclesQuery.data?.length ?? 0}
              </p>
              <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
                {cyclesQuery.data?.filter((c) => c.status === 'ACTIVE').length ?? 0} active
              </p>
            </>
          )}
        </Card>

        <Card title="Pending voters">
          {queueQuery.isPending ? (
            <Skel />
          ) : queueQuery.isError ? (
            <Err error={queueQuery.error} />
          ) : (
            <>
              <p style={{ margin: 0, fontSize: typography.size['3xl'], fontWeight: 700 }}>
                {queueQuery.data?.totalElements ?? 0}
              </p>
              <Link to="/support/pending" style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
                Review queue →
              </Link>
            </>
          )}
        </Card>

        <Card title="Turnout">
          {/* backend gap: /voters/stats votedCount is always 0 (documented
              in api-reference.md). Do NOT render 0 — it would lie. */}
          <p style={{ margin: 0, fontSize: typography.size.sm, color: colors.textMuted }}>
            Not available. <code>/voters/stats</code> <code>votedCount</code>{' '}
            is not yet implemented in the backend.
          </p>
        </Card>
      </section>

      <section style={{ marginTop: spacing[6] }}>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline' }}>
          <h2 style={{ fontSize: typography.size.lg, margin: 0 }}>Recent audit events</h2>
          <Link to="/results" style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
            View live results →
          </Link>
        </div>
        {auditQuery.isPending ? (
          <Skel />
        ) : auditQuery.isError ? (
          <Err error={auditQuery.error} />
        ) : auditQuery.data.content.length === 0 ? (
          <p style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
            No audit events yet.
          </p>
        ) : (
          <>
            <div style={{ marginTop: spacing[2], border: `1px solid ${colors.border}`, borderRadius: radius.md, overflow: 'hidden' }}>
              {auditQuery.data.content.map((e) => (
                <AuditRow key={e.eventId} entry={e} />
              ))}
            </div>
            {auditQuery.data.totalPages > 1 && (
              <div style={{ display: 'flex', justifyContent: 'space-between', marginTop: spacing[2] }}>
                <button
                  onClick={() => setAuditPage((p) => Math.max(0, p - 1))}
                  disabled={auditPage === 0}
                  style={pageBtnStyle}
                >
                  ← Previous
                </button>
                <span style={{ fontSize: typography.size.xs, color: colors.textMuted, alignSelf: 'center' }}>
                  Page {auditPage + 1} of {auditQuery.data.totalPages}
                </span>
                <button
                  onClick={() => setAuditPage((p) => p + 1)}
                  disabled={auditPage >= auditQuery.data.totalPages - 1}
                  style={pageBtnStyle}
                >
                  Next →
                </button>
              </div>
            )}
          </>
        )}
      </section>

      <p style={{ marginTop: spacing[6], fontSize: typography.size.xs, color: colors.textMuted }}>
        Need help? {config.supportEmail}
      </p>
    </motion.main>
  );
}

function AuditRow({ entry }: { entry: AuditEntry }) {
  return (
    <div
      style={{
        padding: spacing[2],
        borderTop: `1px solid ${colors.border}`,
        display: 'grid',
        gridTemplateColumns: '140px 1fr auto',
        gap: spacing[2],
        fontSize: typography.size.xs,
        alignItems: 'center',
      }}
    >
      <span style={{ fontFamily: 'monospace' }}>{entry.actionType}</span>
      <span style={{ color: colors.textMuted }}>
        {entry.actorRole} → {entry.targetId.slice(0, 8)}…
        {entry.reason ? ` · ${entry.reason}` : ''}
      </span>
      <span style={{ color: colors.textMuted }}>{new Date(entry.occurredAt).toLocaleString()}</span>
    </div>
  );
}

function Card({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <div
      style={{
        border: `1px solid ${colors.border}`,
        borderRadius: radius.md,
        padding: spacing[4],
        background: colors.surfaceRaised,
        display: 'flex',
        flexDirection: 'column',
        gap: spacing[2],
      }}
    >
      <h2 style={{ margin: 0, fontSize: typography.size.sm, color: colors.textMuted, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
        {title}
      </h2>
      {children}
    </div>
  );
}

function Skel() { return <div style={{ height: 32, background: colors.surface, borderRadius: radius.sm }} />; }
function Err({ error }: { error: unknown }) {
  return <p style={{ margin: 0, color: colors.danger, fontSize: typography.size.sm }}>{normalizeApiError(error).message}</p>;
}

const pageBtnStyle: React.CSSProperties = {
  padding: `${spacing[1]}px ${spacing[3]}px`,
  border: `1px solid ${colors.border}`,
  borderRadius: radius.sm,
  background: colors.surfaceRaised,
  cursor: 'pointer',
  fontSize: typography.size.sm,
};

const shellStyle: React.CSSProperties = {
  maxWidth: 1080,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};

const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };