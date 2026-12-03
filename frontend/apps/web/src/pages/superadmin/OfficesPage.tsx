import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { electionApi } from '../../api/electionApi';
import { officesAdminApi } from '../../api/officesAdminApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

const OFFICE_TO_LEVEL: Record<string, string> = {
  PRESIDENT: 'NATIONAL',
  GOVERNOR: 'STATE',
  SENATOR: 'SENATORIAL_DISTRICT',
  HOUSE_OF_REPS: 'FEDERAL_CONSTITUENCY',
  CHAIRMAN: 'LGA',
  COUNCILLOR: 'WARD',
};

// The ballot service matches these values exactly (case-insensitive), so the
// form must produce them in this format. PRESIDENT is always "NG".
const JURISDICTION_HINT: Record<string, string> = {
  PRESIDENT: 'Fixed: NG',
  GOVERNOR: 'NG/LAGOS',
  SENATOR: 'Lagos West',
  HOUSE_OF_REPS: 'Ikeja',
  CHAIRMAN: 'NG/LAGOS/Ikeja',
  COUNCILLOR: 'NG/LAGOS/Ikeja/Ward 2',
};

export function OfficesPage() {
  const reduce = useReducedMotion();
  const qc = useQueryClient();
  const [selectedCycleId, setSelectedCycleId] = useState<string>('');
  const [showCreate, setShowCreate] = useState(false);
  const [officeType, setOfficeType] = useState<keyof typeof OFFICE_TO_LEVEL>('PRESIDENT');
  const [jurisdictionValue, setJurisdictionValue] = useState('');
  const [formError, setFormError] = useState<string | null>(null);
  const effectiveValue = officeType === 'PRESIDENT' ? 'NG' : jurisdictionValue.trim();

  const cyclesQuery = useQuery({
    queryKey: ['super', 'elections'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 10_000,
  });

  const officesQuery = useQuery({
    queryKey: ['super', 'offices', selectedCycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: selectedCycleId }),
    enabled: !!selectedCycleId,
    staleTime: 10_000,
  });

  const createMutation = useMutation({
    mutationFn: () =>
      officesAdminApi.create({
        electionCycleId: selectedCycleId,
        type: officeType as any,
        jurisdictionLevel: OFFICE_TO_LEVEL[officeType] as never,
        jurisdictionValue: effectiveValue,
      }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['super', 'offices', selectedCycleId] });
      setShowCreate(false);
      setJurisdictionValue('');
      setFormError(null);
    },
    onError: (e) => setFormError(normalizeApiError(e).message),
  });

  function onCreate(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!effectiveValue) {
      setFormError('Jurisdiction value is required.');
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
        <p style={kickerStyle}>Super Admin · Offices</p>
        <h1 style={h1Style}>Offices</h1>
        <p style={mutedStyle}>
          Offices belong to an election cycle. Pick a cycle first.
        </p>
      </header>

      <Disclaimer compact />

      <div style={{ marginTop: spacing[4], display: 'flex', gap: spacing[3], flexWrap: 'wrap', alignItems: 'flex-end' }}>
        <label style={{ display: 'flex', flexDirection: 'column', gap: 4, flex: '1 1 300px' }}>
          <span style={labelStyle}>Election cycle</span>
          <select
            value={selectedCycleId}
            onChange={(e) => { setSelectedCycleId(e.target.value); setShowCreate(false); }}
            style={selectStyle}
          >
            <option value="">Choose a cycle…</option>
            {cyclesQuery.data?.map((c) => (
              <option key={c.id} value={c.id}>{c.year} — {c.status}</option>
            ))}
          </select>
        </label>
        {selectedCycleId && (
          <Button onClick={() => setShowCreate((v) => !v)}>
            {showCreate ? 'Cancel' : '+ Create office'}
          </Button>
        )}
      </div>

      {showCreate && selectedCycleId && (
        <section style={cardStyle}>
          <h2 style={h2Style}>Create office</h2>
          <form onSubmit={onCreate} style={{ display: 'flex', flexDirection: 'column', gap: spacing[3], marginTop: spacing[3] }}>
            <label style={{ display: 'flex', flexDirection: 'column', gap: 4 }}>
              <span style={labelStyle}>Office type</span>
              <select value={officeType} onChange={(e) => setOfficeType(e.target.value as keyof typeof OFFICE_TO_LEVEL)} style={selectStyle} disabled={createMutation.isPending}>
                {Object.keys(OFFICE_TO_LEVEL).map((t) => <option key={t} value={t}>{t}</option>)}
              </select>
            </label>
            <p style={mutedXSStyle}>
              Jurisdiction level (auto): <strong>{OFFICE_TO_LEVEL[officeType]}</strong>
            </p>
            <TextInput
              label="Jurisdiction value"
              value={officeType === 'PRESIDENT' ? 'NG' : jurisdictionValue}
              onChange={(e) => setJurisdictionValue(e.target.value)}
              hint={`Format for ${officeType}: ${JURISDICTION_HINT[officeType]}`}
              disabled={createMutation.isPending || officeType === 'PRESIDENT'}
              required={officeType !== 'PRESIDENT'}
            />
            {formError && <Alert>{formError}</Alert>}
            <div><Button type="submit" loading={createMutation.isPending}>Create</Button></div>
          </form>
        </section>
      )}

      <section style={{ marginTop: spacing[4] }}>
        {!selectedCycleId ? (
          <p style={mutedStyle}>Select a cycle to see offices.</p>
        ) : officesQuery.isPending ? (
          <p style={mutedStyle}>Loading…</p>
        ) : officesQuery.isError ? (
          <Alert>{normalizeApiError(officesQuery.error).message}</Alert>
        ) : !officesQuery.data?.length ? (
          <p style={mutedStyle}>No offices for this cycle yet.</p>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
            {officesQuery.data.map((o) => (
              <div key={o.id} style={rowStyle}>
                <div>
                  <p style={{ margin: 0, fontWeight: 600 }}>{o.type}</p>
                  <p style={{ margin: 0, fontSize: typography.size.xs, color: colors.textMuted }}>
                    {o.jurisdictionLevel} · {o.jurisdictionValue}
                  </p>
                </div>
                <code style={{ fontSize: typography.size.xs, color: colors.textMuted }}>{o.id.slice(0, 8)}…</code>
              </div>
            ))}
          </div>
        )}
      </section>

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3] }}>
        <Link to="/super-admin" style={{ color: colors.primary }}>← Back to dashboard</Link>
        <span style={mutedXSStyle}>Support: {config.supportEmail}</span>
      </footer>
    </motion.main>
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
const mutedStyle: React.CSSProperties = { marginTop: spacing[1], color: colors.textMuted, fontSize: typography.size.sm };
const mutedXSStyle: React.CSSProperties = { color: colors.textMuted, fontSize: typography.size.xs };
const labelStyle: React.CSSProperties = { fontSize: typography.size.sm, fontWeight: 500, color: colors.text };
const selectStyle: React.CSSProperties = { minHeight: 44, padding: `${spacing[2]}px ${spacing[3]}px`, borderRadius: radius.md, border: `1px solid ${colors.border}`, background: colors.surfaceRaised, color: colors.text, fontSize: typography.size.md };
const cardStyle: React.CSSProperties = { marginTop: spacing[4], padding: spacing[4], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised };
const rowStyle: React.CSSProperties = { display: 'grid', gridTemplateColumns: '1fr auto', gap: spacing[3], alignItems: 'center', padding: spacing[3], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised };