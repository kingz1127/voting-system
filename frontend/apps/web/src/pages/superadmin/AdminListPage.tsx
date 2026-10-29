import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { AdminAssignment } from '@nv/shared';
import { adminApi } from '../../api/adminApi';
import { auditApi } from '../../api/auditApi';
import { electionApi } from '../../api/electionApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

/**
 * Super Admin: manage admin assignments.
 *
 * ── Design decision: how we find admins ──────────────────────────────
 * The api-reference does not document a `GET /admins` or
 * `GET /users?role=ADMIN` endpoint. There is no way to enumerate all
 * admin accounts from the frontend without one.
 *
 * Workaround used here: query `GET /audit?actionType=ADMIN_ASSIGNED`,
 * extract the distinct `actorId` values, and treat each as an admin
 * who has ever been assigned a scope. This is imperfect:
 *   - It misses admins who have never been assigned (no events)
 *   - It includes actors who made the assignment (the Super Admin)
 *   - It relies on the audit log being complete (it should be, per
 *     `api-reference.md`'s "immutable log of all administrative and
 *     security-relevant actions" claim)
 *
 * This is an honest workaround, not a workaround pretending to be
 * complete. The empty-state message explains the limitation.
 *
 * When the backend adds a `GET /admins` endpoint, the `useAdminsFromAudit`
 * hook below is the only thing that needs to change.
 */
export function AdminListPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);
  const qc = useQueryClient();

  const [newAdminId, setNewAdminId] = useState('');
  const [scopeType, setScopeType] = useState<'OFFICE' | 'JURISDICTION'>('OFFICE');
  const [scopeValue, setScopeValue] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [formSuccess, setFormSuccess] = useState<string | null>(null);

  const adminsQuery = useAdminsFromAudit();

  const officesQuery = useQuery({
    queryKey: ['offices', 'all-active'],
    queryFn: () => electionApi.listCycles().then(async (cycles) => {
      const active = cycles.find((c) => c.status === 'ACTIVE');
      if (!active) return [];
      return electionApi.listOffices({ electionCycleId: active.id });
    }),
    staleTime: 60_000,
  });

  const createMutation = useMutation({
    mutationFn: () =>
      adminApi.createAssignment({
        adminId: newAdminId.trim(),
        scopeType,
        scopeValue: scopeValue.trim(),
      }),
    onSuccess: () => {
      setFormSuccess('Assignment created.');
      setFormError(null);
      setNewAdminId('');
      setScopeValue('');
      qc.invalidateQueries({ queryKey: ['audit', 'admins'] });
      qc.invalidateQueries({ queryKey: ['admin', 'assignments'] });
    },
    onError: (err) => {
      setFormSuccess(null);
      setFormError(normalizeApiError(err).message);
    },
  });

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    setFormSuccess(null);
    if (!newAdminId.trim()) {
      setFormError('Admin ID is required.');
      return;
    }
    if (!scopeValue.trim()) {
      setFormError('Scope value is required.');
      return;
    }
    createMutation.mutate();
  }

  if (!user || user.role !== 'SUPER_ADMIN') {
    return (
      <main id="main" style={shellStyle}>
        <h1 style={h1Style}>Access denied</h1>
        <p style={{ color: colors.textMuted }}>Super Admin only.</p>
        <Link to="/super-admin" style={{ color: colors.primary }}>
          ← Back to dashboard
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
          Super Admin · Admin assignments
        </p>
        <h1 style={h1Style}>Admin assignments</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          Assign Admins to offices or jurisdictions. An admin without an
          assignment cannot register candidates.
        </p>
      </header>

      <Disclaimer compact />

      {/* === Create form === */}
      <section
        aria-labelledby="create-heading"
        style={{
          marginTop: spacing[6],
          border: `1px solid ${colors.border}`,
          borderRadius: radius.md,
          padding: spacing[4],
          background: colors.surfaceRaised,
        }}
      >
        <h2
          id="create-heading"
          style={{ margin: 0, fontSize: typography.size.lg }}
        >
          Assign an admin
        </h2>
        <form
          onSubmit={onSubmit}
          noValidate
          style={{
            marginTop: spacing[3],
            display: 'flex',
            flexDirection: 'column',
            gap: spacing[3],
          }}
        >
          <TextInput
            label="Admin user ID (UUID)"
            name="adminId"
            value={newAdminId}
            onChange={(e) => setNewAdminId(e.target.value)}
            hint="From the admin's profile. Paste from a support message or audit entry."
            disabled={createMutation.isPending}
            required
          />

          <div>
            <label
              htmlFor="scope-type"
              style={{
                display: 'block',
                fontSize: typography.size.sm,
                fontWeight: 500,
                color: colors.text,
                marginBottom: 4,
              }}
            >
              Scope type
            </label>
            <select
              id="scope-type"
              value={scopeType}
              onChange={(e) => setScopeType(e.target.value as 'OFFICE' | 'JURISDICTION')}
              disabled={createMutation.isPending}
              style={{
                width: '100%',
                minHeight: 44,
                padding: `${spacing[2]}px ${spacing[3]}px`,
                borderRadius: radius.md,
                border: `1px solid ${colors.border}`,
                fontSize: typography.size.md,
                background: colors.surfaceRaised,
                color: colors.text,
              }}
            >
              <option value="OFFICE">Office</option>
              <option value="JURISDICTION">Jurisdiction</option>
            </select>
          </div>

          {scopeType === 'OFFICE' && officesQuery.data && officesQuery.data.length > 0 ? (
            <div>
              <label
                htmlFor="scope-value"
                style={{
                  display: 'block',
                  fontSize: typography.size.sm,
                  fontWeight: 500,
                  color: colors.text,
                  marginBottom: 4,
                }}
              >
                Office
              </label>
              <select
                id="scope-value"
                value={scopeValue}
                onChange={(e) => setScopeValue(e.target.value)}
                disabled={createMutation.isPending}
                style={{
                  width: '100%',
                  minHeight: 44,
                  padding: `${spacing[2]}px ${spacing[3]}px`,
                  borderRadius: radius.md,
                  border: `1px solid ${colors.border}`,
                  fontSize: typography.size.md,
                  background: colors.surfaceRaised,
                  color: colors.text,
                }}
              >
                <option value="">Select an office…</option>
                {officesQuery.data.map((o) => (
                  <option key={o.id} value={o.id}>
                    {officeLabel(o)} — {o.jurisdictionValue}
                  </option>
                ))}
              </select>
            </div>
          ) : (
            <TextInput
              label={scopeType === 'JURISDICTION' ? 'Jurisdiction (e.g. LAGOS:IKEJA)' : 'Office UUID'}
              name="scopeValue"
              value={scopeValue}
              onChange={(e) => setScopeValue(e.target.value)}
              hint={
                scopeType === 'JURISDICTION'
                  ? 'Use the format STATE:LGA, uppercase.'
                  : 'No active election offices available — paste the office UUID directly.'
              }
              disabled={createMutation.isPending}
              required
            />
          )}

          {formError && (
            <div
              role="alert"
              style={{
                background: colors.dangerSubtle,
                border: `1px solid ${colors.danger}`,
                color: colors.danger,
                padding: spacing[2],
                borderRadius: 8,
                fontSize: typography.size.sm,
              }}
            >
              {formError}
            </div>
          )}
          {formSuccess && (
            <div
              role="status"
              style={{
                background: colors.successSubtle,
                border: `1px solid ${colors.success}`,
                color: colors.success,
                padding: spacing[2],
                borderRadius: 8,
                fontSize: typography.size.sm,
              }}
            >
              {formSuccess}
            </div>
          )}

          <div>
            <Button
              type="submit"
              loading={createMutation.isPending}
              disabled={createMutation.isPending}
            >
              {createMutation.isPending ? 'Assigning…' : 'Assign'}
            </Button>
          </div>
        </form>
      </section>

      {/* === Existing admins from audit log === */}
      <section
        aria-labelledby="list-heading"
        style={{ marginTop: spacing[6] }}
      >
        <h2 id="list-heading" style={{ fontSize: typography.size.lg, margin: 0 }}>
          Admins known to the system
        </h2>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          Derived from <code>ADMIN_ASSIGNED</code> audit events. The backend has
          no <code>GET /admins</code> endpoint yet, so this list may be
          incomplete — an admin who was never assigned won't appear here.
        </p>

        {adminsQuery.isPending ? (
          <p style={{ color: colors.textMuted }}>Loading admins…</p>
        ) : adminsQuery.isError ? (
          <div
            role="alert"
            style={{
              color: colors.danger,
              background: colors.dangerSubtle,
              padding: spacing[2],
              borderRadius: 8,
              fontSize: typography.size.sm,
              marginTop: spacing[2],
            }}
          >
            {normalizeApiError(adminsQuery.error).message}
          </div>
        ) : adminsQuery.data.length === 0 ? (
          <p style={{ color: colors.textMuted, marginTop: spacing[2] }}>
            No admins have been assigned yet. Use the form above to create the
            first assignment.
          </p>
        ) : (
          <div
            style={{
              marginTop: spacing[3],
              display: 'flex',
              flexDirection: 'column',
              gap: spacing[2],
            }}
          >
            {adminsQuery.data.map((admin) => (
              <AdminRow key={admin.adminId} adminId={admin.adminId} />
            ))}
          </div>
        )}
      </section>

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3] }}>
        <Link to="/super-admin" style={{ color: colors.primary }}>
          ← Back to dashboard
        </Link>
        <span style={{ color: colors.textMuted, fontSize: typography.size.xs }}>
          Support: {config.supportEmail}
        </span>
      </footer>
    </motion.main>
  );
}

function AdminRow({ adminId }: { adminId: string }) {
  const qc = useQueryClient();
  const assignmentsQuery = useQuery({
    queryKey: ['admin', 'assignments', adminId],
    queryFn: () => adminApi.assignmentsFor(adminId),
    staleTime: 10_000,
  });

  const deleteMutation = useMutation({
    mutationFn: (id: string) => adminApi.deleteAssignment(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['admin', 'assignments', adminId] });
      qc.invalidateQueries({ queryKey: ['audit', 'admins'] });
    },
  });

  return (
    <div
      style={{
        border: `1px solid ${colors.border}`,
        borderRadius: radius.md,
        padding: spacing[3],
        background: colors.surfaceRaised,
      }}
    >
      <p style={{ margin: 0, fontFamily: 'monospace', fontSize: typography.size.sm }}>
        {adminId}
      </p>
      {assignmentsQuery.isPending ? (
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.xs }}>
          Loading assignments…
        </p>
      ) : assignmentsQuery.isError ? (
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.danger, fontSize: typography.size.xs }}>
          {normalizeApiError(assignmentsQuery.error).message}
        </p>
      ) : assignmentsQuery.data.length === 0 ? (
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.xs }}>
          No assignments.
        </p>
      ) : (
        <ul style={{ margin: `${spacing[2]}px 0 0`, padding: 0, listStyle: 'none', display: 'flex', flexDirection: 'column', gap: spacing[1] }}>
          {assignmentsQuery.data.map((a: AdminAssignment) => (
            <li
              key={a.id}
              style={{
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                fontSize: typography.size.sm,
                padding: `${spacing[1]}px ${spacing[2]}px`,
                background: colors.surface,
                borderRadius: radius.sm,
                gap: spacing[2],
              }}
            >
              <span>
                <strong>{a.scopeType}</strong> · {a.scopeValue}
              </span>
              <button
                type="button"
                onClick={() => deleteMutation.mutate(a.id)}
                disabled={deleteMutation.isPending}
                style={{
                  background: 'transparent',
                  border: `1px solid ${colors.danger}`,
                  color: colors.danger,
                  borderRadius: radius.sm,
                  padding: `2px ${spacing[2]}px`,
                  cursor: deleteMutation.isPending ? 'not-allowed' : 'pointer',
                  fontSize: typography.size.xs,
                }}
              >
                Remove
              </button>
            </li>
          ))}
        </ul>
      )}
    </div>
  );
}

function useAdminsFromAudit() {
  return useQuery({
    queryKey: ['audit', 'admins'],
    queryFn: async () => {
      const page = await auditApi.list({ actionType: 'ADMIN_ASSIGNED', page: 0, size: 100 });
      const ids = new Map<string, true>();
      for (const entry of page.content) {
        // The actor is either the Super Admin who made the assignment or,
        // for older events, an admin whose scope was changed. We don't
        // have a clean way to distinguish, so include both and let the
        // user filter mentally. The empty-state message on the page
        // explains the limitation.
        if (entry.actorRole === 'ADMIN') ids.set(entry.actorId, true);
        if (entry.targetId) ids.set(entry.targetId, true);
      }
      return Array.from(ids.keys()).map((adminId) => ({ adminId }));
    },
    staleTime: 30_000,
  });
}

function officeLabel(o: { type: string }): string {
  switch (o.type) {
    case 'PRESIDENT': return 'President';
    case 'GOVERNOR': return 'Governor';
    case 'SENATOR': return 'Senator';
    case 'HOUSE_OF_REPS': return 'House of Representatives';
    case 'CHAIRMAN': return 'Chairman';
    case 'COUNCILLOR': return 'Councillor';
    default: return o.type;
  }
}

const shellStyle: React.CSSProperties = {
  maxWidth: 960,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};
const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };