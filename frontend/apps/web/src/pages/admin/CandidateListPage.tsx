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
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

/**
 * Candidate list for the active election. Admin sees candidates and can
 * approve/reject only if they are SUPER_ADMIN. A plain ADMIN sees the
 * list (matching their scoped visibility from the backend), but the
 * approve/reject buttons are disabled with a clear "Super Admin only"
 * tooltip — the backend enforces this either way; the UI just reflects it.
 */
export function CandidateListPage() {
  const reduce = useReducedMotion();
  const user = useAuthStore((s) => s.user);
  const qc = useQueryClient();
  const [rejecting, setRejecting] = useState<Candidate | null>(null);
  const [rejectionReason, setRejectionReason] = useState('');
  const [actionError, setActionError] = useState<string | null>(null);

  const cyclesQuery = useQuery({
    queryKey: ['elections', 'active'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  const activeCycle = useMemo(
    () => cyclesQuery.data?.find((c) => c.status === 'ACTIVE') ?? null,
    [cyclesQuery.data],
  );

  const officesQuery = useQuery({
    queryKey: ['offices', activeCycle?.id],
    queryFn: () => electionApi.listOffices({ electionCycleId: activeCycle!.id }),
    enabled: !!activeCycle,
    staleTime: 60_000,
  });

  const [selectedOfficeId, setSelectedOfficeId] = useState<string>('');
  const effectiveOfficeId = selectedOfficeId || officesQuery.data?.[0]?.id || '';

  const candidatesQuery = useQuery({
    queryKey: ['candidates', effectiveOfficeId, 'admin-view'],
    queryFn: () => candidateApi.listForOffice(effectiveOfficeId, true),
    enabled: !!effectiveOfficeId,
    staleTime: 10_000,
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => candidateApi.approve(id),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['candidates', effectiveOfficeId, 'admin-view'] });
      setActionError(null);
    },
    onError: (err) => {
      const norm = normalizeApiError(err);
      setActionError(norm.message);
    },
  });

  const rejectMutation = useMutation({
    mutationFn: (args: { id: string; reason: string }) =>
      candidateApi.reject(args.id, { reason: args.reason }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['candidates', effectiveOfficeId, 'admin-view'] });
      setRejecting(null);
      setRejectionReason('');
      setActionError(null);
    },
    onError: (err) => {
      const norm = normalizeApiError(err);
      setActionError(norm.message);
    },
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
          Admin · Candidates
        </p>
        <h1 style={h1Style}>Candidates</h1>
        <p style={{ color: colors.textMuted, fontSize: typography.size.sm, marginTop: spacing[1] }}>
          {isSuperAdmin
            ? 'Approve or reject pending candidates.'
            : 'Only a Super Admin can approve or reject candidates.'}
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
          No active election. Candidates can only be managed during an ACTIVE cycle.
        </div>
      )}

      {activeCycle && officesQuery.data && officesQuery.data.length > 0 && (
        <div style={{ marginTop: spacing[4], display: 'flex', gap: spacing[3], flexWrap: 'wrap' }}>
          <div>
            <label htmlFor="office-select" style={{ display: 'block', fontSize: typography.size.sm, color: colors.text, marginBottom: 4 }}>
              Office
            </label>
            <select
              id="office-select"
              value={effectiveOfficeId}
              onChange={(e) => setSelectedOfficeId(e.target.value)}
              style={{ minHeight: 44, padding: `${spacing[2]}px ${spacing[3]}px`, borderRadius: radius.md, border: `1px solid ${colors.border}`, fontSize: typography.size.sm, background: colors.surfaceRaised }}
            >
              {officesQuery.data.map((o) => (
                <option key={o.id} value={o.id}>
                  {officeTitle(o)} — {o.jurisdictionValue}
                </option>
              ))}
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
      ) : candidatesQuery.data.length === 0 ? (
        <div style={{ marginTop: spacing[4], padding: spacing[4], border: `1px solid ${colors.border}`, borderRadius: radius.md, color: colors.textMuted }}>
          No candidates registered for this office yet.
        </div>
      ) : (
        <div style={{ marginTop: spacing[4], display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
          {candidatesQuery.data.map((c) => (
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
                <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.xs, color: colors.textMuted }}>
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
        <div role="alert" style={{ marginTop: spacing[3], padding: spacing[3], background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, borderRadius: radius.md, fontSize: typography.size.sm }}>
          {actionError}
        </div>
      )}

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3] }}>
        <Link to="/admin" style={{ color: colors.primary }}>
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
  const s = map[status];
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