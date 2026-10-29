import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { AdminAssignment } from '@nv/shared';
import { adminApi } from '../../api/adminApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

/**
 * Any admin sees their own scope. Read-only — assignments are managed
 * by a Super Admin from /super-admin/admins.
 *
 * The adminId comes from the JWT sub claim (via useAuthStore). No extra
 * API call needed to identify the caller.
 */
export function AssignmentsPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);

  const assignmentsQuery = useQuery({
    queryKey: ['admin', 'assignments', user?.id],
    queryFn: () => adminApi.assignmentsFor(user!.id),
    enabled: !!user,
    staleTime: 30_000,
  });

  if (!user) {
    return (
      <main id="main" style={shellStyle}>
        <h1 style={h1Style}>Not signed in</h1>
        <Link to="/login" style={{ color: colors.primary }}>
          Sign in
        </Link>
      </main>
    );
  }

  return (
    <motion.main
      id="main"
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
            textTransform: 'uppercase',
            letterSpacing: 0.5,
          }}
        >
          Admin · My scope
        </p>
        <h1 style={h1Style}>My assignments</h1>
        <p style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
          These are the offices and jurisdictions you can act on. A Super
          Admin manages this list.
        </p>
      </header>

      <Disclaimer compact />

      {assignmentsQuery.isPending ? (
        <p style={{ marginTop: spacing[4], color: colors.textMuted }}>Loading…</p>
      ) : assignmentsQuery.isError ? (
        <div
          role="alert"
          style={{
            marginTop: spacing[4],
            background: colors.dangerSubtle,
            border: `1px solid ${colors.danger}`,
            color: colors.danger,
            padding: spacing[3],
            borderRadius: radius.md,
            fontSize: typography.size.sm,
          }}
        >
          {normalizeApiError(assignmentsQuery.error).message}
        </div>
      ) : assignmentsQuery.data.length === 0 ? (
        <div
          style={{
            marginTop: spacing[4],
            padding: spacing[6],
            border: `1px solid ${colors.warning}`,
            background: colors.warningSubtle,
            borderRadius: radius.md,
            color: colors.text,
            fontSize: typography.size.sm,
          }}
        >
          <strong>You have no assignments yet.</strong> Your account can view
          this page but cannot act on candidates or voters until a Super Admin
          assigns you to at least one office or jurisdiction. Contact{' '}
          {config.supportEmail} if you were expecting to be assigned.
        </div>
      ) : (
        <ul
          style={{
            listStyle: 'none',
            padding: 0,
            margin: `${spacing[4]}px 0 0`,
            display: 'flex',
            flexDirection: 'column',
            gap: spacing[2],
          }}
        >
          {assignmentsQuery.data.map((a: AdminAssignment) => (
            <li
              key={a.id}
              style={{
                padding: spacing[3],
                border: `1px solid ${colors.border}`,
                borderRadius: radius.md,
                background: colors.surfaceRaised,
              }}
            >
              <p style={{ margin: 0, fontWeight: 600, color: colors.text }}>
                {a.scopeType === 'OFFICE' ? 'Office' : 'Jurisdiction'}
              </p>
              <p style={{ margin: `${spacing[1]}px 0 0`, fontFamily: 'monospace', fontSize: typography.size.sm, color: colors.textMuted }}>
                {a.scopeValue}
              </p>
            </li>
          ))}
        </ul>
      )}

      <footer style={{ marginTop: spacing[6] }}>
        <Link to="/admin" style={{ color: colors.primary }}>
          ← Back to dashboard
        </Link>
      </footer>
    </motion.main>
  );
}

const shellStyle: React.CSSProperties = {
  maxWidth: 720,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};
const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };