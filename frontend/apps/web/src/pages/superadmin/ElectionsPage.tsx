import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { ElectionCycle } from '@nv/shared';
import { electionApi } from '../../api/electionApi';
import { electionsAdminApi } from '../../api/electionsAdminApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

export function ElectionsPage() {
  const reduce = useReducedMotion();
  const qc = useQueryClient();
  const [showCreate, setShowCreate] = useState(false);
  const [year, setYear] = useState(String(new Date().getFullYear() + 1));
  const [startDateTime, setStartDateTime] = useState('');
  const [endDateTime, setEndDateTime] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const [forceCloseId, setForceCloseId] = useState<string | null>(null);
  const [closeReason, setCloseReason] = useState('');

  const cyclesQuery = useQuery({
    queryKey: ['super', 'elections'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 10_000,
  });

  const createMutation = useMutation({
    mutationFn: () =>
      electionsAdminApi.create({
        year: Number(year),
        startDateTime: new Date(startDateTime).toISOString(),
        endDateTime: new Date(endDateTime).toISOString(),
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['super', 'elections'] });
      qc.invalidateQueries({ queryKey: ['super', 'cycles'] });
      setShowCreate(false);
      setStartDateTime('');
      setEndDateTime('');
      setFormError(null);
    },
    onError: (e) => setFormError(normalizeApiError(e).message),
  });

  const closeMutation = useMutation({
    mutationFn: () => electionsAdminApi.forceClose(forceCloseId!, closeReason),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['super', 'elections'] });
      setForceCloseId(null);
      setCloseReason('');
    },
    onError: (e) => setFormError(normalizeApiError(e).message),
  });

  function onCreate(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!startDateTime || !endDateTime) {
      setFormError('Start and end datetimes are required.');
      return;
    }
    if (new Date(endDateTime) <= new Date(startDateTime)) {
      setFormError('End must be after start.');
      return;
    }
    createMutation.mutate();
  }

  return (
    <motion.main
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      style={shellStyle}
    >
      <header style={{ marginBottom: spacing[4] }}>
        <p style={kickerStyle}>Super Admin · Elections</p>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', gap: spacing[3], flexWrap: 'wrap' }}>
          <h1 style={h1Style}>Election cycles</h1>
          <Button onClick={() => setShowCreate((v) => !v)}>
            {showCreate ? 'Cancel' : '+ Create cycle'}
          </Button>
        </div>
      </header>

      <Disclaimer compact />

      {showCreate && (
        <section style={cardStyle}>
          <h2 style={h2Style}>Create cycle</h2>
          <form onSubmit={onCreate} style={{ display: 'flex', flexDirection: 'column', gap: spacing[3], marginTop: spacing[3] }}>
            <TextInput
              label="Year"
              type="number"
              value={year}
              onChange={(e) => setYear(e.target.value)}
              disabled={createMutation.isPending}
              required
            />
            <TextInput
              label="Start date & time"
              type="datetime-local"
              value={startDateTime}
              onChange={(e) => setStartDateTime(e.target.value)}
              disabled={createMutation.isPending}
              required
            />
            <TextInput
              label="End date & time"
              type="datetime-local"
              value={endDateTime}
              onChange={(e) => setEndDateTime(e.target.value)}
              disabled={createMutation.isPending}
              required
            />
            {formError && <Alert>{formError}</Alert>}
            <div>
              <Button type="submit" loading={createMutation.isPending}>
                Create
              </Button>
            </div>
          </form>
        </section>
      )}

      <section style={{ marginTop: spacing[4] }}>
        {cyclesQuery.isPending ? (
          <p style={mutedStyle}>Loading…</p>
        ) : cyclesQuery.isError ? (
          <Alert>{normalizeApiError(cyclesQuery.error).message}</Alert>
        ) : !cyclesQuery.data?.length ? (
          <p style={mutedStyle}>No election cycles yet. Create one above.</p>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
            {cyclesQuery.data.map((c) => (
              <CycleRow
                key={c.id}
                cycle={c}
                onForceClose={() => {
                  setForceCloseId(c.id);
                  setCloseReason('');
                }}
              />
            ))}
          </div>
        )}
      </section>

      {forceCloseId && (
        <div style={modalBackdropStyle} onClick={() => setForceCloseId(null)}>
          <div style={modalStyle} onClick={(e) => e.stopPropagation()}>
            <h2 style={h2Style}>Force-close cycle</h2>
            <p style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
              This is permanent. A closed cycle cannot be reopened.
            </p>
            <TextInput
              label="Reason (required)"
              value={closeReason}
              onChange={(e) => setCloseReason(e.target.value)}
              disabled={closeMutation.isPending}
            />
            <div style={{ marginTop: spacing[3], display: 'flex', gap: spacing[2] }}>
              <Button
                variant="danger"
                onClick={() => closeMutation.mutate()}
                loading={closeMutation.isPending}
                disabled={!closeReason.trim()}
              >
                Force-close
              </Button>
              <Button variant="secondary" onClick={() => setForceCloseId(null)}>
                Cancel
              </Button>
            </div>
          </div>
        </div>
      )}

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3] }}>
        <Link to="/super-admin" style={{ color: colors.primary }}>← Back to dashboard</Link>
        <span style={mutedXSStyle}>Support: {config.supportEmail}</span>
      </footer>
    </motion.main>
  );
}

function CycleRow({ cycle, onForceClose }: { cycle: ElectionCycle; onForceClose: () => void }) {
  return (
    <div style={rowStyle}>
      <div>
        <p style={{ margin: 0, fontWeight: 600 }}>{cycle.year}</p>
        <p style={{ margin: 0, fontSize: typography.size.xs, color: colors.textMuted }}>
          {new Date(cycle.startDateTime).toLocaleString()} → {new Date(cycle.endDateTime).toLocaleString()}
        </p>
      </div>
      <StatusBadge status={cycle.status} />
      {cycle.status !== 'CLOSED' && (
        <Button variant="danger" onClick={onForceClose}>Force-close</Button>
      )}
    </div>
  );
}

function StatusBadge({ status }: { status: string }) {
  const bg =
    status === 'ACTIVE' ? colors.successSubtle :
    status === 'CLOSED' ? colors.surface :
    colors.warningSubtle;
  const fg =
    status === 'ACTIVE' ? colors.success :
    status === 'CLOSED' ? colors.textMuted :
    colors.warning;
  return (
    <span style={{ padding: `${spacing[1]}px ${spacing[2]}px`, borderRadius: radius.sm, background: bg, color: fg, fontSize: typography.size.xs, fontWeight: 600 }}>
      {status}
    </span>
  );
}

function Alert({ children }: { children: React.ReactNode }) {
  return (
    <div role="alert" style={{ padding: spacing[2], background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, borderRadius: radius.sm, fontSize: typography.size.sm }}>
      {children}
    </div>
  );
}

const shellStyle: React.CSSProperties = { maxWidth: 960, margin: '0 auto', padding: spacing[6], fontFamily: typography.fontFamily.regular, color: colors.text };
const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };
const h2Style: React.CSSProperties = { margin: 0, fontSize: typography.size.lg };
const kickerStyle: React.CSSProperties = { margin: 0, color: colors.primary, fontWeight: 600, fontSize: typography.size.xs, textTransform: 'uppercase', letterSpacing: 0.5 };
const mutedStyle: React.CSSProperties = { color: colors.textMuted, fontSize: typography.size.sm };
const mutedXSStyle: React.CSSProperties = { color: colors.textMuted, fontSize: typography.size.xs };
const cardStyle: React.CSSProperties = { marginTop: spacing[4], padding: spacing[4], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised };
const rowStyle: React.CSSProperties = { display: 'grid', gridTemplateColumns: '1fr auto auto', gap: spacing[3], alignItems: 'center', padding: spacing[3], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised };
const modalBackdropStyle: React.CSSProperties = { position: 'fixed', inset: 0, background: 'rgba(17,24,39,0.5)', display: 'grid', placeItems: 'center', zIndex: 50, padding: spacing[4] };
const modalStyle: React.CSSProperties = { background: colors.surfaceRaised, padding: spacing[5], borderRadius: radius.lg, maxWidth: 480, width: '100%', display: 'flex', flexDirection: 'column', gap: spacing[3] };