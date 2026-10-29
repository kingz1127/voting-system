import { useMemo, useState, type FormEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type {
  CandidateRegistrationRequest,
  Office,
} from '@nv/shared';
import { candidateApi } from '../../api/candidateApi';
import { electionApi } from '../../api/electionApi';
import { partyApi } from '../../api/partyApi';
import { normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../../../../src/theme';
import { config } from '../../constants/config';

/**
 * Candidate registration form.
 *
 * The api-reference documents POST /candidates as taking a full payload
 * including photoRef (an S3 URI). The frontend has NO upload endpoint,
 * so the form does not attempt to fabricate an S3 URI. Instead:
 *
 *   - If the user has a photoRef from an external upload (unlikely but
 *     possible), they can paste it.
 *   - If left blank, the candidate is created with `photoRef: null`.
 *     The backend accepts this per the DTO (photoRef is optional in
 *     the api-reference's example payload).
 *
 * This is documented as a Phase 4.5 limitation, not a bug: the full
 * photo upload flow requires a backend endpoint the frontend cannot
 * invent.
 */
export function CandidateRegistrationPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);

  const partiesQuery = useQuery({
    queryKey: ['parties'],
    queryFn: () => partyApi.list(),
    staleTime: 5 * 60_000,
  });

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

  const [officeId, setOfficeId] = useState('');
  const [partyId, setPartyId] = useState('');
  const [name, setName] = useState('');
  const [manifesto, setManifesto] = useState('');
  const [photoRef, setPhotoRef] = useState('');
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  const selectedOffice = officesQuery.data?.find((o) => o.id === officeId);

  // Auto-fill jurisdiction from the selected office — the office already
  // encodes its jurisdiction, so the candidate's must match.
    const effectiveJurisdiction = selectedOffice?.jurisdictionValue ?? '';

  const mutation = useMutation({
    mutationFn: (payload: CandidateRegistrationRequest) => candidateApi.register(payload),
    onSuccess: () => {
      navigate('/admin', { replace: true });
    },
    onError: (err) => {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      // 403 from the backend when the admin's scope doesn't cover this
      // office's jurisdiction is shown verbatim — the backend's detail
      // explains which scope is missing.
      setFormError(norm.message);
    },
  });

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!officeId) errs.officeId = 'Select an office.';
    if (!partyId) errs.partyId = 'Select a party.';
    if (!name.trim()) errs.name = 'Enter the candidate name.';
    if (!effectiveJurisdiction) errs.jurisdiction = 'Select an office to determine jurisdiction.';
    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  }

  function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (mutation.isPending) return;
    setFormError(null);
    if (!validate()) return;
    mutation.mutate({
      name: name.trim(),
      partyId,
      officeId,
      jurisdictionValue: effectiveJurisdiction,
      manifesto: manifesto.trim() || null,
      photoRef: photoRef.trim() || null,
    });
  }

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
          Admin · Candidate registration
        </p>
        <h1 style={h1Style}>Register a candidate</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          The candidate will be created as <strong>PENDING</strong> and must be
          approved by a Super Admin before appearing on ballots.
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
          <strong>No active election.</strong> Candidates can only be
          registered during an ACTIVE election cycle.
        </div>
      )}

      <form onSubmit={onSubmit} noValidate style={{ marginTop: spacing[6], display: 'flex', flexDirection: 'column', gap: spacing[4] }}>
        <Select
          label="Office"
          value={officeId}
          onChange={setOfficeId}
          options={(officesQuery.data ?? []).map((o) => ({
            value: o.id,
            label: `${officeTitle(o)} — ${o.jurisdictionValue}`,
          }))}
          placeholder={officesQuery.isPending ? 'Loading offices…' : 'Select an office'}
          error={fieldErrors.officeId}
          disabled={mutation.isPending || officesQuery.isPending || !activeCycle}
        />

        {selectedOffice && (
          <div style={{ fontSize: typography.size.sm, color: colors.textMuted }}>
            Jurisdiction: <strong style={{ color: colors.text }}>{selectedOffice.jurisdictionValue}</strong>{' '}
            <span style={{ color: colors.textMuted }}>({selectedOffice.jurisdictionLevel})</span>
          </div>
        )}

        <Select
          label="Party"
          value={partyId}
          onChange={setPartyId}
          options={(partiesQuery.data ?? []).map((p) => ({ value: p.id, label: p.name }))}
          placeholder={partiesQuery.isPending ? 'Loading parties…' : 'Select a party'}
          error={fieldErrors.partyId}
          disabled={mutation.isPending || partiesQuery.isPending}
        />

        <TextInput
          label="Candidate name"
          name="name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          error={fieldErrors.name}
          disabled={mutation.isPending}
          required
        />

        <TextArea
          label="Manifesto (optional)"
          value={manifesto}
          onChange={setManifesto}
          disabled={mutation.isPending}
        />

        <TextInput
          label="Photo reference (optional)"
          name="photoRef"
          value={photoRef}
          onChange={(e) => setPhotoRef(e.target.value)}
          hint="The backend stores an S3 URI. Without an upload endpoint, leave blank to create the candidate without a photo."
          disabled={mutation.isPending}
        />

        {formError && (
          <div role="alert" style={{ background: colors.dangerSubtle, border: `1px solid ${colors.danger}`, color: colors.danger, padding: spacing[3], borderRadius: radius.md, fontSize: typography.size.sm }}>
            {formError}
            <p style={{ margin: `${spacing[2]}px 0 0`, fontSize: typography.size.xs }}>
              If this is a scope error, ask a Super Admin to assign you to this
              office's jurisdiction. Support: {config.supportEmail}.
            </p>
          </div>
        )}

        <div style={{ display: 'flex', gap: spacing[2], flexWrap: 'wrap' }}>
          <Button type="submit" loading={mutation.isPending} disabled={mutation.isPending || !activeCycle}>
            {mutation.isPending ? 'Registering…' : 'Register candidate'}
          </Button>
          <Link
            to="/admin"
            style={{
              display: 'inline-flex',
              alignItems: 'center',
              padding: `${spacing[2]}px ${spacing[4]}px`,
              color: colors.text,
              textDecoration: 'none',
              border: `1px solid ${colors.border}`,
              borderRadius: radius.md,
              fontSize: typography.size.md,
              fontWeight: 600,
            }}
          >
            Cancel
          </Link>
        </div>
      </form>
    </motion.main>
  );
}

function Select({
  label,
  value,
  onChange,
  options,
  placeholder,
  error,
  disabled,
}: {
  label: string;
  value: string;
  onChange: (v: string) => void;
  options: { value: string; label: string }[];
  placeholder: string;
  error?: string;
  disabled?: boolean;
}) {
  const id = `select-${label.replace(/\s+/g, '-').toLowerCase()}`;
  return (
    <div>
      <label htmlFor={id} style={{ display: 'block', fontSize: typography.size.sm, fontWeight: 500, color: colors.text, marginBottom: 4 }}>
        {label}
      </label>
      <select
        id={id}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        disabled={disabled}
        aria-invalid={error ? true : undefined}
        style={{
          width: '100%',
          minHeight: 44,
          padding: `${spacing[2]}px ${spacing[3]}px`,
          borderRadius: radius.md,
          border: `1px solid ${error ? colors.danger : colors.border}`,
          fontSize: typography.size.md,
          background: colors.surfaceRaised,
          color: colors.text,
        }}
      >
        <option value="">{placeholder}</option>
        {options.map((o) => (
          <option key={o.value} value={o.value}>
            {o.label}
          </option>
        ))}
      </select>
      {error && (
        <p role="alert" style={{ margin: `${spacing[1]}px 0 0`, color: colors.danger, fontSize: typography.size.xs }}>
          {error}
        </p>
      )}
    </div>
  );
}

function TextArea({
  label,
  value,
  onChange,
  disabled,
}: {
  label: string;
  value: string;
  onChange: (v: string) => void;
  disabled?: boolean;
}) {
  const id = `ta-${label.replace(/\s+/g, '-').toLowerCase()}`;
  return (
    <div>
      <label htmlFor={id} style={{ display: 'block', fontSize: typography.size.sm, fontWeight: 500, color: colors.text, marginBottom: 4 }}>
        {label}
      </label>
      <textarea
        id={id}
        value={value}
        onChange={(e) => onChange(e.target.value)}
        disabled={disabled}
        rows={4}
        style={{
          width: '100%',
          padding: `${spacing[2]}px ${spacing[3]}px`,
          borderRadius: radius.md,
          border: `1px solid ${colors.border}`,
          fontSize: typography.size.md,
          fontFamily: typography.fontFamily.regular,
          background: colors.surfaceRaised,
          color: colors.text,
          resize: 'vertical',
        }}
      />
    </div>
  );
}

function officeTitle(o: Office): string {
  switch (o.type) {
    case 'PRESIDENT': return 'President';
    case 'GOVERNOR': return 'Governor';
    case 'SENATOR': return 'Senator';
    case 'HOUSE_OF_REPS': return 'House of Representatives';
    case 'CHAIRMAN': return 'Chairman';
    case 'COUNCILLOR': return 'Councillor';
  }
}

const shellStyle: React.CSSProperties = {
  maxWidth: 720,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};

const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };