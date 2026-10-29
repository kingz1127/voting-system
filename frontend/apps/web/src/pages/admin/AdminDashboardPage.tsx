import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { useAuthStore } from '../../store/authStore';
import { voterApi } from '../../api/voterApi';
import { electionApi } from '../../api/electionApi';
import { normalizeApiError } from '../../api/client';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';
import { Disclaimer } from '../../components/Disclaimer';

/**
 * Scoped admin dashboard. The frontend cannot enforce scope beyond what
 * the backend exposes — `/voters/pending-review` is scope-filtered on
 * the server (ADMIN sees their scope only). We show what the backend
 * gives us and route to the support queue for the actual work.
 *
 * Known backend gap (api-reference.md): `/admin/assignments/{adminId}`
 * is documented but the shape is not — we don't display the assignment
 * list here, only the queue count. Add the assignment list in Phase 4.5
 * once you can inspect the live response.
 */
export function AdminDashboardPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);

  const queueQuery = useQuery({
    queryKey: ['admin', 'queue-count'],
    queryFn: () => voterApi.listPendingReview(0, 1),
    refetchInterval: 30_000,
  });

  const cyclesQuery = useQuery({
    queryKey: ['admin', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  if (!user) return <p>Not signed in.</p>;

  const activeCycle = cyclesQuery.data?.find((c) => c.status === 'ACTIVE');

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      style={shellStyle}
    >
      <header style={{ marginBottom: spacing[4] }}>
        <p style={{ margin: 0, color: colors.primary, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
          Admin dashboard
        </p>
        <h1 style={h1Style}>Welcome, {user.role === 'SUPER_ADMIN' ? 'Super Admin' : 'Admin'}</h1>
      </header>

      <Disclaimer compact />

      <section style={{ marginTop: spacing[6], display: 'grid', gridTemplateColumns: 'repeat(auto-fit, minmax(220px, 1fr))', gap: spacing[3] }}>
        <Card title="Pending verification">
          {queueQuery.isPending ? (
            <Skel />
          ) : queueQuery.isError ? (
            <Err error={queueQuery.error} />
          ) : (
            <>
              <p style={{ margin: 0, fontSize: typography.size['3xl'], fontWeight: 700 }}>
                {queueQuery.data?.totalElements ?? '—'}
              </p>
              <Link to="/support/pending" style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
                Open review queue →
              </Link>
            </>
          )}
        </Card>

        <Card title="Active election">
          {cyclesQuery.isPending ? (
            <Skel />
          ) : cyclesQuery.isError ? (
            <Err error={cyclesQuery.error} />
          ) : activeCycle ? (
            <>
              <p style={{ margin: 0, fontSize: typography.size.lg, fontWeight: 700 }}>
                {activeCycle.year}
              </p>
              <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
                Ends {new Date(activeCycle.endDateTime).toLocaleString()}
              </p>
            </>
          ) : (
            <p style={{ margin: 0, color: colors.textMuted }}>
              No election is currently active.
            </p>
          )}
        </Card>

                <Card title="Register candidate">
          <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
            Add a candidate to a race within your assigned scope.
          </p>
          <Link to="/admin/candidates/register" style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
            Register a candidate →
          </Link>
        </Card>

        <Card title="Candidates">
          <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
            {user.role === 'SUPER_ADMIN'
              ? 'Approve or reject pending candidates.'
              : 'View candidates in your scope.'}
          </p>
          <Link to="/admin/candidates" style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
            Open candidate list →
          </Link>
        </Card>

                <Card title="My assignments">
          <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
            See which offices and jurisdictions you can act on.
          </p>
          <Link to="/admin/assignments" style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
            View my scope →
          </Link>
        </Card>

        <Card title="Live results">
          <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
            Aggregate counts only — no individual votes.
          </p>
          <Link to="/results" style={{ color: colors.primary, fontWeight: 600, fontSize: typography.size.sm }}>
            View live results →
          </Link>
        </Card>
      </section>

      <p style={{ marginTop: spacing[6], fontSize: typography.size.xs, color: colors.textMuted }}>
        Need help? {config.supportEmail}
      </p>
    </motion.main>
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

function Skel() {
  return <div style={{ height: 32, background: colors.surface, borderRadius: radius.sm }} />;
}

function Err({ error }: { error: unknown }) {
  return (
    <p style={{ margin: 0, color: colors.danger, fontSize: typography.size.sm }}>
      {normalizeApiError(error).message}
    </p>
  );
}

const shellStyle: React.CSSProperties = {
  maxWidth: 960,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};

const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };