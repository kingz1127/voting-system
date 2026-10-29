import { useState } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { voterApi } from '../../api/voterApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { config } from '../../constants/config';
import { colors, radius, spacing, typography } from '../../../../../src/theme';

const PAGE_SIZE = 20;

/**
 * Support dashboard: pending voter verification queue.
 *
 * Endpoint: GET /voters/pending-review?page=&size= (ADMIN or SUPER_ADMIN).
 * Sidebar badge counts use `totalElements` from the same response — no
 * separate endpoint is documented, so no polling here yet. Polling every
 * 30s per Master Frontend Prompt §3.2 will be added in Phase 5 along
 * with the SSE consideration — the doc calls it out as optional.
 */
export function PendingReviewPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);
  const [page, setPage] = useState(0);

  const query = useQuery({
    queryKey: ['pending-review', page],
    queryFn: () => voterApi.listPendingReview(page, PAGE_SIZE),
    // Not polling in Phase 2 — see header comment. Add
    // refetchInterval: 30_000 when you're ready for live badge counts.
  });

  if (!user) {
    return <ForbiddenScreen reason="You must be signed in to view this page." />;
  }
  if (user.role !== 'ADMIN' && user.role !== 'SUPER_ADMIN') {
    return <ForbiddenScreen reason="Only Support (Admin) and Super Admin accounts can review the queue." />;
  }

  if (query.isPending) {
    return <SkeletonTable reduce={!!reduce} />;
  }

  if (query.isError) {
    const norm = normalizeApiError(query.error);
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Verification queue</h1>
        <Disclaimer compact />
        <div
          role="alert"
          style={{
            background: colors.dangerSubtle,
            border: `1px solid ${colors.danger}`,
            color: colors.danger,
            padding: spacing[3],
            borderRadius: 8,
            marginTop: spacing[4],
          }}
        >
          <strong>Could not load the queue.</strong>
          <p style={{ margin: `${spacing[1]}px 0 0` }}>{norm.message}</p>
          {norm.correlationId && (
            <p style={{ margin: `${spacing[2]}px 0 0`, fontSize: typography.size.xs }}>
              Reference: <code>{norm.correlationId}</code>
            </p>
          )}
        </div>
        <div style={{ marginTop: spacing[4] }}>
          <Button onClick={() => query.refetch()}>Try again</Button>
        </div>
        <p style={{ marginTop: spacing[4], fontSize: typography.size.xs, color: colors.textMuted }}>
          If this persists, contact {config.supportEmail}.
        </p>
      </main>
    );
  }

  const { content, totalElements, totalPages } = query.data;

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      style={shellStyle}
    >
      <header style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'flex-end', flexWrap: 'wrap', gap: spacing[3] }}>
        <div>
          <h1 style={h1Style}>Verification queue</h1>
          <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
            {totalElements} pending application{totalElements === 1 ? '' : 's'}
          </p>
        </div>
        <Button variant="secondary" onClick={() => query.refetch()} loading={query.isFetching}>
          Refresh
        </Button>
      </header>

      <div style={{ marginTop: spacing[4] }}>
        <Disclaimer compact />
      </div>

      {content.length === 0 ? (
        <div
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
          No applications pending. Well done — the queue is clear.
        </div>
      ) : (
        <div
          role="table"
          aria-label="Pending voter applications"
          style={{
            marginTop: spacing[4],
            border: `1px solid ${colors.border}`,
            borderRadius: radius.md,
            overflow: 'hidden',
            background: colors.surfaceRaised,
          }}
        >
          <div
            role="row"
            style={{
              display: 'grid',
              gridTemplateColumns: '2fr 1.2fr 1fr 1fr auto',
              gap: spacing[3],
              padding: spacing[3],
              background: colors.surface,
              borderBottom: `1px solid ${colors.border}`,
              fontWeight: 600,
              fontSize: typography.size.sm,
              color: colors.textMuted,
            }}
          >
            <span role="columnheader">App Identity Number</span>
            <span role="columnheader">State</span>
            <span role="columnheader">Status</span>
            <span role="columnheader">Submitted</span>
            <span role="columnheader" aria-label="Actions" />
          </div>
          {content.map((row) => (
            <div
              key={row.id}
              role="row"
              style={{
                display: 'grid',
                gridTemplateColumns: '2fr 1.2fr 1fr 1fr auto',
                gap: spacing[3],
                padding: spacing[3],
                borderTop: `1px solid ${colors.border}`,
                alignItems: 'center',
                fontSize: typography.size.sm,
              }}
            >
              <span role="cell" style={{ fontFamily: 'monospace' }}>
                {row.appIdentityNumber}
              </span>
              <span role="cell">{row.registeredState}</span>
              <span role="cell">
                <span
                  aria-label="Pending verification"
                  style={{
                    display: 'inline-flex',
                    alignItems: 'center',
                    gap: spacing[1],
                    padding: `2px ${spacing[2]}px`,
                    borderRadius: radius.pill,
                    background: colors.warningSubtle,
                    color: colors.warning,
                    fontSize: typography.size.xs,
                    fontWeight: 600,
                  }}
                >
                  <span aria-hidden>●</span> PENDING
                </span>
              </span>
              <span role="cell" style={{ color: colors.textMuted, fontSize: typography.size.xs }}>
                {formatDate(row.submittedAt)}
              </span>
              <span role="cell">
                <Link
                  to={`/support/review/${row.id}`}
                  style={{
                    color: colors.primary,
                    fontWeight: 600,
                    fontSize: typography.size.sm,
                    textDecoration: 'none',
                  }}
                >
                  Review →
                </Link>
              </span>
            </div>
          ))}
        </div>
      )}

      {totalPages > 1 && (
        <nav
          aria-label="Pagination"
          style={{
            display: 'flex',
            justifyContent: 'space-between',
            alignItems: 'center',
            marginTop: spacing[4],
          }}
        >
          <Button
            variant="secondary"
            onClick={() => setPage((p) => Math.max(0, p - 1))}
            disabled={page === 0 || query.isFetching}
          >
            ← Previous
          </Button>
          <span style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
            Page {page + 1} of {totalPages}
          </span>
          <Button
            variant="secondary"
            onClick={() => setPage((p) => Math.min(totalPages - 1, p + 1))}
            disabled={page >= totalPages - 1 || query.isFetching}
          >
            Next →
          </Button>
        </nav>
      )}
    </motion.main>
  );
}

function ForbiddenScreen({ reason }: { reason: string }) {
  return (
    <main style={shellStyle}>
      <h1 style={h1Style}>Access denied</h1>
      <p style={{ color: colors.textMuted }}>{reason}</p>
      <Link to="/" style={{ color: colors.primary }}>
        ← Back to home
      </Link>
    </main>
  );
}

function SkeletonTable({ reduce }: { reduce: boolean }) {
  const row = (
    <div
      key={Math.random()}
      style={{
        height: 44,
        background: colors.surface,
        borderRadius: radius.sm,
        marginBottom: spacing[2],
        opacity: reduce ? 1 : 0.6,
      }}
    />
  );
  return (
    <main style={shellStyle} aria-busy="true" aria-label="Loading verification queue">
      <div style={{ height: 40, width: 240, background: colors.surface, borderRadius: radius.sm }} />
      <div style={{ height: 16, width: 140, background: colors.surface, borderRadius: radius.sm, marginTop: spacing[2] }} />
      <div style={{ marginTop: spacing[6] }}>
        {Array.from({ length: 6 }).map(() => row)}
      </div>
    </main>
  );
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