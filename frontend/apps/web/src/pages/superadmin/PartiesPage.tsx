import { useState, type FormEvent } from 'react';
import { Link } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { partyApi } from '../../api/partyApi';
import { partiesAdminApi } from '../../api/partiesAdminApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

export function PartiesPage() {
  const reduce = useReducedMotion();
  const qc = useQueryClient();
  const [showCreate, setShowCreate] = useState(false);
  const [name, setName] = useState('');
  const [abbreviation, setAbbreviation] = useState('');
  const [formError, setFormError] = useState<string | null>(null);

  const partiesQuery = useQuery({
    queryKey: ['super', 'parties'],
    queryFn: () => partyApi.list(),
    staleTime: 30_000,
  });

  const createMutation = useMutation({
    mutationFn: () => partiesAdminApi.create({ name: name.trim(), abbreviation: abbreviation.trim() }),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['super', 'parties'] });
      setShowCreate(false);
      setName('');
      setAbbreviation('');
      setFormError(null);
    },
    onError: (e) => setFormError(normalizeApiError(e).message),
  });

  function onCreate(e: FormEvent) {
    e.preventDefault();
    setFormError(null);
    if (!name.trim() || !abbreviation.trim()) {
      setFormError('Name and abbreviation are required.');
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
        <p style={kickerStyle}>Super Admin · Parties</p>
        <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', gap: spacing[3], flexWrap: 'wrap' }}>
          <h1 style={h1Style}>Political parties</h1>
          <Button onClick={() => setShowCreate((v) => !v)}>
            {showCreate ? 'Cancel' : '+ Create party'}
          </Button>
        </div>
      </header>

      <Disclaimer compact />

      {showCreate && (
        <section style={cardStyle}>
          <h2 style={h2Style}>Create party</h2>
          <form onSubmit={onCreate} style={{ display: 'flex', flexDirection: 'column', gap: spacing[3], marginTop: spacing[3] }}>
            <TextInput label="Name" value={name} onChange={(e) => setName(e.target.value)} disabled={createMutation.isPending} required />
            <TextInput label="Abbreviation" value={abbreviation} onChange={(e) => setAbbreviation(e.target.value)} disabled={createMutation.isPending} hint="e.g. APC, PDP, LP" required />
            {formError && <Alert>{formError}</Alert>}
            <div><Button type="submit" loading={createMutation.isPending}>Create</Button></div>
          </form>
        </section>
      )}

      <section style={{ marginTop: spacing[4] }}>
        {partiesQuery.isPending ? (
          <p style={mutedStyle}>Loading…</p>
        ) : partiesQuery.isError ? (
          <Alert>{normalizeApiError(partiesQuery.error).message}</Alert>
        ) : !partiesQuery.data?.length ? (
          <p style={mutedStyle}>No parties yet.</p>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
            {partiesQuery.data.map((p) => (
              <div key={p.id} style={rowStyle}>
                <div>
                  <p style={{ margin: 0, fontWeight: 600 }}>{p.name}</p>
                  <p style={{ margin: 0, fontSize: typography.size.xs, color: colors.textMuted }}>
  {(p as any).abbreviation ?? ''}
</p>
                </div>
                <code style={{ fontSize: typography.size.xs, color: colors.textMuted }}>{p.id.slice(0, 8)}…</code>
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
const mutedStyle: React.CSSProperties = { color: colors.textMuted, fontSize: typography.size.sm };
const mutedXSStyle: React.CSSProperties = { color: colors.textMuted, fontSize: typography.size.xs };
const cardStyle: React.CSSProperties = { marginTop: spacing[4], padding: spacing[4], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised };
const rowStyle: React.CSSProperties = { display: 'grid', gridTemplateColumns: '1fr auto', gap: spacing[3], alignItems: 'center', padding: spacing[3], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised };