

import { useEffect, useState } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { Candidate } from '@nv/shared';
import { electionApi } from '../../api/electionApi';
import { candidatesAdminApi } from '../../api/candidatesAdminApi';
import { candidateApi } from '../../api/candidateApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

import { partyApi } from '../../api/partyApi';

type StatusFilter = 'PENDING' | 'APPROVED' | 'REJECTED' | 'ALL';

export function PendingCandidatesPage() {
  const reduce = useReducedMotion();
  const qc = useQueryClient();
  const [cycleId, setCycleId] = useState('');
  const [officeId, setOfficeId] = useState('');
  const [statusFilter, setStatusFilter] = useState<StatusFilter>('PENDING');
  const [rejectId, setRejectId] = useState<string | null>(null);
  const [rejectReason, setRejectReason] = useState('');
  const [formError, setFormError] = useState<string | null>(null);

  const [previewId, setPreviewId] = useState<string | null>(null);

  const cyclesQuery = useQuery({
    queryKey: ['super', 'elections'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 10_000,
  });

  useEffect(() => {
    if (cycleId || !cyclesQuery.data?.length) return;
    const active =
      cyclesQuery.data.find((c) => c.status === 'ACTIVE') ??
      cyclesQuery.data.find((c) => c.status !== 'CLOSED') ??
      cyclesQuery.data[0];
    if (active) setCycleId(active.id);
  }, [cyclesQuery.data, cycleId]);

  const officesQuery = useQuery({
    queryKey: ['super', 'offices', cycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: cycleId }),
    enabled: !!cycleId,
    staleTime: 10_000,
  });

  useEffect(() => {
    if (!cycleId || !officesQuery.data?.length) return;
    if (officeId && officesQuery.data.some((o) => o.id === officeId)) return;
    setOfficeId(officesQuery.data[0].id);
  }, [cycleId, officesQuery.data, officeId]);

  const candidatesQuery = useQuery({
    queryKey: ['super', 'candidates', officeId, statusFilter],
    queryFn: async () => {
      if (statusFilter === 'ALL') {
        return candidateApi.listForOffice(officeId);
      }
      return candidatesAdminApi.listByStatus(officeId, statusFilter);
    },
    enabled: !!officeId,
    staleTime: 5_000,
  });

  const partiesQuery = useQuery({
    queryKey: ['parties'],
    queryFn: () => partyApi.list(),
    staleTime: 5 * 60_000,
  });

  // Moved up so previewCandidate below can reference it safely (fixes TDZ bug).
  const candidates: Candidate[] = candidatesQuery.data ?? [];

  const previewCandidate = candidates.find((c) => c.id === previewId) ?? null;
  const previewParty = partiesQuery.data?.find((p) => p.id === previewCandidate?.partyId);
  const previewOffice = officesQuery.data?.find((o) => o.id === previewCandidate?.officeId);

  const approveMutation = useMutation({
    mutationFn: (id: string) => candidatesAdminApi.approve(id),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ['super', 'candidates'] });
      await qc.invalidateQueries({ queryKey: ['candidates'] });
      setFormError(null);
      setPreviewId(null);
    },
    onError: async (e) => {
      const norm = normalizeApiError(e);
      if (norm.status === 409 && (norm.message || '').toLowerCase().includes('approved')) {
        await qc.invalidateQueries({ queryKey: ['super', 'candidates'] });
        await qc.invalidateQueries({ queryKey: ['candidates'] });
        setFormError('Already approved — list refreshed.');
        return;
      }
      setFormError(norm.message);
    },
  });

  const rejectMutation = useMutation({
    mutationFn: () => candidatesAdminApi.reject(rejectId!, rejectReason.trim()),
    onSuccess: async () => {
      await qc.invalidateQueries({ queryKey: ['super', 'candidates'] });
      await qc.invalidateQueries({ queryKey: ['candidates'] });
      setRejectId(null);
      setRejectReason('');
      setFormError(null);
    },
    onError: (e) => setFormError(normalizeApiError(e).message),
  });

  function statusColor(status: string) {
    const s = status.toUpperCase();
    if (s === 'APPROVED') return colors.success;
    if (s === 'REJECTED') return colors.danger;
    return colors.warning;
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
        <p style={{ margin: 0, color: colors.primary, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5 }}>
          Super Admin · Candidates
        </p>
        <h1 style={h1Style}>Candidate reviews</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          Approve or reject candidates. Use status filter to see pending, approved, rejected, or all.
        </p>
      </header>

      <Disclaimer compact />

      <div style={{ marginTop: spacing[4], display: 'flex', gap: spacing[3], flexWrap: 'wrap' }}>
        <div style={{ flex: '1 1 200px' }}>
          <label htmlFor="cycle-select" style={labelStyle}>Election Cycle</label>
          <select
            id="cycle-select"
            value={cycleId}
            onChange={(e) => {
              setCycleId(e.target.value);
              setOfficeId('');
            }}
            style={selectStyle}
          >
            <option value="">Choose election cycle…</option>
            {cyclesQuery.data?.map((c) => (
              <option key={c.id} value={c.id}>
                {c.year} ({c.status})
              </option>
            ))}
          </select>
        </div>

        <div style={{ flex: '1 1 200px' }}>
          <label htmlFor="office-select" style={labelStyle}>Office</label>
          <select
            id="office-select"
            value={officeId}
            onChange={(e) => setOfficeId(e.target.value)}
            disabled={!cycleId || officesQuery.isPending}
            style={selectStyle}
          >
            <option value="">{cycleId ? 'Choose office…' : 'Select cycle first'}</option>
            {officesQuery.data?.map((o) => (
              <option key={o.id} value={o.id}>
                {o.type} — {o.jurisdictionValue}
              </option>
            ))}
          </select>
        </div>

        <div style={{ flex: '1 1 160px' }}>
          <label htmlFor="status-select" style={labelStyle}>Status</label>
          <select
            id="status-select"
            value={statusFilter}
            onChange={(e) => setStatusFilter(e.target.value as StatusFilter)}
            style={selectStyle}
          >
            <option value="PENDING">Pending only</option>
            <option value="APPROVED">Approved only</option>
            <option value="REJECTED">Rejected only</option>
            <option value="ALL">All statuses</option>
          </select>
        </div>
      </div>

      {formError && (
        <div role="alert" style={{ marginTop: spacing[3], background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, padding: spacing[3], borderRadius: radius.md, fontSize: typography.size.sm }}>
          {formError}
        </div>
      )}

      <section style={{ marginTop: spacing[5] }}>
        {!officeId ? (
          <p style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
            Select a cycle and an office above to view candidates.
          </p>
        ) : candidatesQuery.isPending ? (
          <p style={{ color: colors.textMuted, fontSize: typography.size.sm }}>Loading candidates…</p>
        ) : candidatesQuery.isError ? (
          <div role="alert" style={{ padding: spacing[3], background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, borderRadius: radius.md, fontSize: typography.size.sm }}>
            {normalizeApiError(candidatesQuery.error).message}
          </div>
        ) : candidates.length === 0 ? (
          <div style={{ padding: spacing[5], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised, textAlign: 'center', color: colors.textMuted }}>
            {statusFilter === 'PENDING'
              ? 'No pending candidates for this office.'
              : `No candidates with status “${statusFilter}” for this office.`}
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[3] }}>
            {candidates.map((c) => (
              <div
                key={c.id}
                style={{
                  padding: spacing[4],
                  border: `1px solid ${colors.border}`,
                  borderRadius: radius.md,
                  background: colors.surfaceRaised,
                  display: 'flex',
                  justifyContent: 'space-between',
                  alignItems: 'center',
                  flexWrap: 'wrap',
                  gap: spacing[3],
                }}
              >
                <div>
                  <h3 style={{ margin: 0, fontSize: typography.size.lg }}>{c.name}</h3>
                  <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.sm, color: colors.textMuted }}>
                    Jurisdiction: <strong>{c.jurisdictionValue}</strong> · Status:{' '}
                    <span style={{ color: statusColor(String(c.status)), fontWeight: 600 }}>{c.status}</span>
                  </p>
                  {c.manifesto && (
                    <p style={{ margin: `${spacing[2]}px 0 0`, fontSize: typography.size.xs, color: colors.textMuted, maxWidth: 500 }}>
                      "{c.manifesto}"
                    </p>
                  )}
                </div>

                <div style={{ display: 'flex', gap: spacing[2] }}>
                  <Button variant="secondary" onClick={() => setPreviewId(c.id)}>
                    Preview
                  </Button>
                  {String(c.status).toUpperCase() === 'PENDING' && (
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
                          setRejectId(c.id);
                          setRejectReason('');
                        }}
                        disabled={approveMutation.isPending || rejectMutation.isPending}
                      >
                        Reject
                      </Button>
                    </>
                  )}
                </div>
              </div>
            ))}
          </div>
        )}
      </section>

      {previewCandidate && (
        <div style={modalBackdropStyle} onClick={() => setPreviewId(null)}>
          <div
            role="dialog"
            aria-modal="true"
            aria-label={`Preview of ${previewCandidate.name}`}
            style={{ ...modalStyle, maxWidth: 560, maxHeight: '90vh', overflowY: 'auto' }}
            onClick={(e) => e.stopPropagation()}
          >
            <p style={{ margin: 0, fontSize: typography.size.xs, fontWeight: 600, textTransform: 'uppercase', letterSpacing: 0.5, color: colors.primary }}>
              Ballot preview
            </p>

            <div style={{ display: 'flex', gap: spacing[4], alignItems: 'center', flexWrap: 'wrap' }}>
              <PreviewPhoto key={previewCandidate.id} src={previewCandidate.photoRef} name={previewCandidate.name} />
              <div style={{ flex: '1 1 200px' }}>
                <h2 style={{ margin: 0, fontSize: typography.size.xl }}>{previewCandidate.name}</h2>
                <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.md, fontWeight: 600 }}>
                  {previewParty
                    ? `${previewParty.name}${(previewParty as any).abbreviation ? ` (${(previewParty as any).abbreviation})` : ''}`
                    : 'Party unavailable'}
                </p>
                <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.sm, color: colors.textMuted }}>
                  {previewOffice ? `${previewOffice.type} · ` : ''}
                  {previewCandidate.jurisdictionValue}
                </p>
                <p style={{ margin: `${spacing[2]}px 0 0`, fontSize: typography.size.sm }}>
                  Status:{' '}
                  <span style={{ color: statusColor(String(previewCandidate.status)), fontWeight: 600 }}>
                    {previewCandidate.status}
                  </span>
                </p>
              </div>
            </div>

            <div>
              <h3 style={{ margin: 0, fontSize: typography.size.sm, color: colors.textMuted }}>Manifesto</h3>
              <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.sm, whiteSpace: 'pre-wrap' }}>
                {previewCandidate.manifesto || 'No manifesto provided.'}
              </p>
            </div>

            {previewCandidate.rejectionReason && (
              <div style={{ background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, padding: spacing[3], borderRadius: radius.md, fontSize: typography.size.sm }}>
                Rejected: {previewCandidate.rejectionReason}
              </div>
            )}

            <div style={{ display: 'flex', gap: spacing[2], marginTop: spacing[2], flexWrap: 'wrap' }}>
              {String(previewCandidate.status).toUpperCase() === 'PENDING' && (
                <>
                  <Button
                    onClick={() => approveMutation.mutate(previewCandidate.id)}
                    loading={approveMutation.isPending && approveMutation.variables === previewCandidate.id}
                    disabled={approveMutation.isPending || rejectMutation.isPending}
                  >
                    Approve
                  </Button>
                  <Button
                    variant="danger"
                    onClick={() => {
                      setRejectId(previewCandidate.id);
                      setRejectReason('');
                      setPreviewId(null);
                    }}
                    disabled={approveMutation.isPending || rejectMutation.isPending}
                  >
                    Reject
                  </Button>
                </>
              )}
              <Button variant="secondary" onClick={() => setPreviewId(null)}>
                Close
              </Button>
            </div>
          </div>
        </div>
      )}

      {rejectId && (
        <div style={modalBackdropStyle} onClick={() => setRejectId(null)}>
          <div style={modalStyle} onClick={(e) => e.stopPropagation()}>
            <h2 style={{ margin: 0, fontSize: typography.size.lg, color: colors.danger }}>Reject Candidate</h2>
            <p style={{ margin: 0, color: colors.textMuted, fontSize: typography.size.sm }}>
              Provide a clear reason for the rejection. This action is terminal and logged to the audit system.
            </p>
            <TextInput
              label="Rejection Reason (required)"
              value={rejectReason}
              onChange={(e) => setRejectReason(e.target.value)}
              disabled={rejectMutation.isPending}
              required
            />
            <div style={{ display: 'flex', gap: spacing[2], marginTop: spacing[2] }}>
              <Button
                variant="danger"
                onClick={() => {
                  if (!rejectReason.trim()) {
                    setFormError('A reason is required to reject a candidate.');
                    return;
                  }
                  rejectMutation.mutate();
                }}
                loading={rejectMutation.isPending}
                disabled={!rejectReason.trim() || rejectMutation.isPending}
              >
                Confirm Rejection
              </Button>
              <Button variant="secondary" onClick={() => setRejectId(null)}>
                Cancel
              </Button>
            </div>
          </div>
        </div>
      )}

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3] }}>
        <Link to="/super-admin" style={{ color: colors.primary }}>← Back to dashboard</Link>
        <span style={{ color: colors.textMuted, fontSize: typography.size.xs }}>Support: {config.supportEmail}</span>
      </footer>
    </motion.main>
  );
}

const shellStyle: React.CSSProperties = { maxWidth: 960, margin: '0 auto', padding: spacing[6], fontFamily: typography.fontFamily.regular, color: colors.text };
const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };
const labelStyle: React.CSSProperties = { display: 'block', fontSize: typography.size.sm, fontWeight: 500, color: colors.text, marginBottom: 4 };
const selectStyle: React.CSSProperties = { width: '100%', minHeight: 44, padding: `${spacing[2]}px ${spacing[3]}px`, borderRadius: radius.md, border: `1px solid ${colors.border}`, background: colors.surfaceRaised, color: colors.text, fontSize: typography.size.md };
const modalBackdropStyle: React.CSSProperties = { position: 'fixed', inset: 0, background: 'rgba(17,24,39,0.5)', display: 'grid', placeItems: 'center', zIndex: 50, padding: spacing[4] };
const modalStyle: React.CSSProperties = { background: colors.surfaceRaised, padding: spacing[5], borderRadius: radius.lg, maxWidth: 480, width: '100%', display: 'flex', flexDirection: 'column', gap: spacing[3] };

function PreviewPhoto({ src, name }: { src?: string | null; name: string }) {
  const [failed, setFailed] = useState(false);
  const box: React.CSSProperties = {
    width: 120,
    height: 120,
    borderRadius: '50%',
    flexShrink: 0,
    border: `2px solid ${colors.border}`,
    overflow: 'hidden',
    display: 'grid',
    placeItems: 'center',
    background: colors.surfaceRaised,
  };

  if (!src || failed) {
    return (
      <div style={{ ...box, textAlign: 'center', color: colors.textMuted, fontSize: typography.size.xs, padding: spacing[2] }}>
        Photo not available
      </div>
    );
  }
  return (
    <div style={box}>
      <img
        src={src}
        alt={`Portrait of ${name}`}
        onError={() => setFailed(true)}
        style={{ width: '100%', height: '100%', objectFit: 'cover' }}
      />
    </div>
  );
}