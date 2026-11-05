import { useMemo, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { Candidate } from '@nv/shared';
import { candidateApi } from '../../api/candidateApi';
import { electionApi } from '../../api/electionApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';
import { candidatesAdminApi } from '../../api/candidatesAdminApi';

type StatusFilter = 'ALL' | 'PENDING' | 'APPROVED' | 'REJECTED';

/**
 * Admin / Super Admin candidate list.
 * - Lists by office for the active cycle
 * - Status filter: ALL | PENDING | APPROVED | REJECTED
 * - Approve / reject only for SUPER_ADMIN on PENDING rows
 */
export function CandidateListPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);
  const qc = useQueryClient();
  const [rejecting, setRejecting] = useState<Candidate | null>(null);
  const [rejectionReason, setRejectionReason] = useState('');
  const [actionError, setActionError] = useState<string | null>(null);
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('ALL');
  const [selectedOfficeId, setSelectedOfficeId] = useState('');

  const cyclesQuery = useQuery({
    queryKey: ['elections', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  const activeCycle = useMemo(
    () =>
      cyclesQuery.data?.find((c) => c.status === 'ACTIVE') ??
      cyclesQuery.data?.find((c) => c.status !== 'CLOSED') ??
      null,
    [cyclesQuery.data],
  );

  const officesQuery = useQuery({
    queryKey: ['offices', activeCycle?.id],
    queryFn: () => electionApi.listOffices({ electionCycleId: activeCycle!.id }),
    enabled: !!activeCycle,
    staleTime: 60_000,
  });

  const effectiveOfficeId = selectedOfficeId || officesQuery.data?.[0]?.id || '';

  const candidatesQuery = useQuery({
    queryKey: ['candidates', effectiveOfficeId, statusFilter, 'admin-view'],
    queryFn: () =>
      statusFilter === 'ALL'
        ? candidateApi.listForOffice(effectiveOfficeId, true)
        : candidatesAdminApi.listByStatus(effectiveOfficeId, statusFilter),
    enabled: !!effectiveOfficeId,
    staleTime: 10_000,
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => candidateApi.approve(id),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['candidates'] });
      setActionError(null);
    },
    onError: (err) => {
      const norm = normalizeApiError(err);
      if (norm.status === 409 && (norm.message || '').toLowerCase().includes('approved')) {
        void qc.invalidateQueries({ queryKey: ['candidates'] });
        setActionError('Already approved — list refreshed.');
        return;
      }
      setActionError(norm.message);
    },
  });

  const rejectMutation = useMutation({
    mutationFn: (args: { id: string; reason: string }) =>
      candidateApi.reject(args.id, { reason: args.reason }),
    onSuccess: () => {
      void qc.invalidateQueries({ queryKey: ['candidates'] });
      setRejecting(null);
      setRejectionReason('');
      setActionError(null);
    },
    onError: (err) => setActionError(normalizeApiError(err).message),
  });

  if (!user || (user.role !== 'ADMIN' && user.role !== 'SUPER_ADMIN')) {
    return (
      <main style={shellStyle}>
        <h1 style={h1Style}>Access denied</h1>
        <Link to="/" style={{ color: colors.primary }}>
          ← Home
        </Link>
      </main>
    );
  }

  const isSuperAdmin = user.role === 'SUPER_ADMIN';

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
            textTransform: 'uppercase',
            letterSpacing: 0.5,
          }}
        >
          {isSuperAdmin ? 'Super Admin' : 'Admin'} · Candidates
        </p>
        <h1 style={h1Style}>Candidates</h1>
        <p style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
          {isSuperAdmin
            ? 'View all statuses. Approve or reject pending candidates.'
            : 'View candidates for offices. Only Super Admin can approve or reject.'}
        </p>
      </header>

      <Disclaimer compact />

      {!activeCycle && (
        <div
          role="note"
          style={{
            marginTop: spacing[4],
            padding: spacing[3],
            background: colors.warningSubtle,
            border: `1px solid ${colors.warning}`,
            borderRadius: radius.md,
            fontSize: typography.size.sm,
          }}
        >
          No open election cycle. Create or activate a cycle first.
        </div>
      )}

      {activeCycle && officesQuery.data && officesQuery.data.length > 0 && (
        <div style={{ marginTop: spacing[4], display: 'flex', gap: spacing[3], flexWrap: 'wrap' }}>
          <div>
            <label
              htmlFor="office-select"
              style={{ display: 'block', fontSize: typography.size.sm, color: colors.text, marginBottom: 4 }}
            >
              Office
            </label>
            <select
              id="office-select"
              value={effectiveOfficeId}
              onChange={(e) => setSelectedOfficeId(e.target.value)}
              style={selectStyle}
            >
              {officesQuery.data.map((o) => (
                <option key={o.id} value={o.id}>
                  {officeTitle(o)} — {o.jurisdictionValue}
                </option>
              ))}
            </select>
          </div>
          <div>
            <label
              htmlFor="status-select"
              style={{ display: 'block', fontSize: typography.size.sm, color: colors.text, marginBottom: 4 }}
            >
              Status
            </label>
            <select
              id="status-select"
              value={statusFilter}
              onChange={(e) => setStatusFilter(e.target.value as StatusFilter)}
              style={selectStyle}
            >
              <option value="ALL">All</option>
              <option value="PENDING">Pending</option>
              <option value="APPROVED">Approved</option>
              <option value="REJECTED">Rejected</option>
            </select>
          </div>
        </div>
      )}

      {candidatesQuery.isPending ? (
        <p style={{ marginTop: spacing[4], color: colors.textMuted }}>Loading candidates…</p>
      ) : candidatesQuery.isError ? (
        <div role="alert" style={{ marginTop: spacing[4], color: colors.danger }}>
          {normalizeApiError(candidatesQuery.error).message}
        </div>
      ) : (candidatesQuery.data?.length ?? 0) === 0 ? (
        <div
          style={{
            marginTop: spacing[4],
            padding: spacing[4],
            border: `1px solid ${colors.border}`,
            borderRadius: radius.md,
            color: colors.textMuted,
          }}
        >
          No candidates for this office
          {statusFilter !== 'ALL' ? ` with status ${statusFilter}` : ''}.
        </div>
      ) : (
        <div style={{ marginTop: spacing[4], display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
          {candidatesQuery.data!.map((c) => (
            <div
              key={c.id}
              style={{
                padding: spacing[3],
                border: `1px solid ${colors.border}`,
                borderRadius: radius.md,
                background: colors.surfaceRaised,
                display: 'grid',
                gridTemplateColumns: '1fr auto',
                gap: spacing[3],
                alignItems: 'center',
              }}
            >
              <div>
                <p style={{ margin: 0, fontWeight: 600 }}>{c.name}</p>
                <p
                  style={{
                    margin: `${spacing[1]}px 0 0`,
                    fontSize: typography.size.xs,
                    color: colors.textMuted,
                  }}
                >
                  Jurisdiction: {c.jurisdictionValue} · <StatusBadge status={c.status} />
                </p>
              </div>
              <div style={{ display: 'flex', gap: spacing[2], flexWrap: 'wrap' }}>
                {c.status === 'PENDING' && isSuperAdmin && (
                  <>
                    <Button
                      onClick={() => approveMutation.mutate(c.id)}
                      loading={approveMutation.isPending && approveMutation.variables === c.id}
                      disabled={approveMutation.isPending || rejectMutation.isPending}
                    >
                      Approve
                    </Button>
                    <Button
                      variant="danger"
                      onClick={() => {
                        setRejecting(c);
                        setRejectionReason('');
                        setActionError(null);
                      }}
                      disabled={approveMutation.isPending || rejectMutation.isPending}
                    >
                      Reject
                    </Button>
                  </>
                )}
                {c.status === 'PENDING' && !isSuperAdmin && (
                  <span style={{ fontSize: typography.size.xs, color: colors.textMuted }}>
                    Awaiting Super Admin review
                  </span>
                )}
              </div>
            </div>
          ))}
        </div>
      )}

      {rejecting && (
        <div
          role="dialog"
          aria-labelledby="reject-title"
          style={{
            marginTop: spacing[4],
            padding: spacing[4],
            border: `1px solid ${colors.danger}`,
            borderRadius: radius.md,
            background: colors.dangerSubtle,
          }}
        >
          <h2 id="reject-title" style={{ margin: 0, fontSize: typography.size.md, color: colors.danger }}>
            Reject candidate: {rejecting.name}
          </h2>
          <div style={{ marginTop: spacing[3], display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
            <TextInput
              label="Reason (required)"
              name="rejection-reason"
              value={rejectionReason}
              onChange={(e) => setRejectionReason(e.target.value)}
              disabled={rejectMutation.isPending}
              required
            />
            <div style={{ display: 'flex', gap: spacing[2] }}>
              <Button
                variant="danger"
                onClick={() => {
                  if (!rejectionReason.trim()) {
                    setActionError('A reason is required.');
                    return;
                  }
                  rejectMutation.mutate({ id: rejecting.id, reason: rejectionReason.trim() });
                }}
                loading={rejectMutation.isPending}
                disabled={rejectMutation.isPending}
              >
                Confirm rejection
              </Button>
              <Button
                variant="secondary"
                onClick={() => {
                  setRejecting(null);
                  setRejectionReason('');
                  setActionError(null);
                }}
                disabled={rejectMutation.isPending}
              >
                Cancel
              </Button>
            </div>
          </div>
        </div>
      )}

      {actionError && (
        <div
          role="alert"
          style={{
            marginTop: spacing[3],
            padding: spacing[3],
            background: colors.dangerSubtle,
            border: `1px solid ${colors.danger}`,
            color: colors.danger,
            borderRadius: radius.md,
            fontSize: typography.size.sm,
          }}
        >
          {actionError}
        </div>
      )}

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3] }}>
        <Link to={isSuperAdmin ? '/super-admin' : '/admin'} style={{ color: colors.primary }}>
          ← Back to dashboard
        </Link>
        <span style={{ color: colors.textMuted, fontSize: typography.size.xs }}>
          Support: {config.supportEmail}
        </span>
      </footer>
    </motion.main>
  );
}

function StatusBadge({ status }: { status: 'PENDING' | 'APPROVED' | 'REJECTED' }) {
  const map = {
    PENDING: { bg: colors.warningSubtle, fg: colors.warning, label: 'PENDING' },
    APPROVED: { bg: colors.successSubtle, fg: colors.success, label: 'APPROVED' },
    REJECTED: { bg: colors.dangerSubtle, fg: colors.danger, label: 'REJECTED' },
  } as const;
  const s = map[status] ?? map.PENDING;
  return (
    <span
      style={{
        display: 'inline-block',
        padding: '2px 6px',
        borderRadius: 4,
        background: s.bg,
        color: s.fg,
        fontSize: typography.size.xs,
        fontWeight: 600,
      }}
    >
      {s.label}
    </span>
  );
}

function officeTitle(o: { type: string }): string {
  switch (o.type) {
    case 'PRESIDENT':
      return 'President';
    case 'GOVERNOR':
      return 'Governor';
    case 'SENATOR':
      return 'Senator';
    case 'HOUSE_OF_REPS':
      return 'House of Representatives';
    case 'CHAIRMAN':
      return 'Chairman';
    case 'COUNCILLOR':
      return 'Councillor';
    default:
      return o.type;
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

const selectStyle: React.CSSProperties = {
  minHeight: 44,
  padding: `${spacing[2]}px ${spacing[3]}px`,
  borderRadius: radius.md,
  border: `1px solid ${colors.border}`,
  fontSize: typography.size.sm,
  background: colors.surfaceRaised,
  color: colors.text,
};