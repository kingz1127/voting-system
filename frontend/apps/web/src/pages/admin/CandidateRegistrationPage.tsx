import { useState, useRef, type FormEvent, type ChangeEvent } from 'react';
import { Link, useNavigate } from 'react-router-dom';
import { useMutation, useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type { Office } from '@nv/shared';
import { candidateApi } from '../../api/candidateApi';
import { electionApi } from '../../api/electionApi';
import { partyApi } from '../../api/partyApi';
import { api, normalizeApiError } from '../../api/client';
import { useAuthStore } from '../../store/authStore';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';


// Upload helper. Adjust the endpoint/response shape to match your backend.
// If you don't have an upload endpoint yet, keep UPLOADS_ENABLED = false and
// the form will submit `photoRef: null` instead of a broken URL.
const UPLOADS_ENABLED = true;

const storageApi = {
  async uploadCandidatePhoto(file: File): Promise<{ url: string }> {
    const fd = new FormData();
    fd.append('file', file);
    const { data } = await api.post<{ url: string }>('/uploads/candidate-photo', fd, {
      headers: { 'Content-Type': undefined },
    });
    return data;
  },
};


export function CandidateRegistrationPage() {
  const reduce = useReducedMotion();
  const navigate = useNavigate();
  const user = useAuthStore((s) => s.user);
  const fileInputRef = useRef<HTMLInputElement | null>(null);

  // Load Parties
  const partiesQuery = useQuery({
    queryKey: ['parties'],
    queryFn: () => partyApi.list(),
    staleTime: 5 * 60_000,
  });

  // Load Cycles
  const cyclesQuery = useQuery({
    queryKey: ['elections', 'all-cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  const availableCycles = cyclesQuery.data?.filter((c) => c.status !== 'CLOSED') ?? [];
  const defaultCycleId =
    availableCycles.find((c) => c.status === 'ACTIVE')?.id ?? availableCycles[0]?.id ?? '';

  const [selectedCycleId, setSelectedCycleId] = useState('');
  const effectiveCycleId = selectedCycleId || defaultCycleId;

  // Load Offices for the selected cycle
  const officesQuery = useQuery({
    queryKey: ['offices', effectiveCycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: effectiveCycleId }),
    enabled: !!effectiveCycleId,
    staleTime: 60_000,
  });

  const [officeId, setOfficeId] = useState('');
  const [partyId, setPartyId] = useState('');
  const [name, setName] = useState('');
  const [manifesto, setManifesto] = useState('');
  const [photoPreview, setPhotoPreview] = useState<string | null>(null);
  const [photoFile, setPhotoFile] = useState<File | null>(null);
  const [isUploading, setIsUploading] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  const selectedOffice = officesQuery.data?.find((o) => o.id === officeId);
  const effectiveJurisdiction = selectedOffice?.jurisdictionValue ?? '';

  function handleImageChange(e: ChangeEvent<HTMLInputElement>) {
    const file = e.target.files?.[0];
    if (!file) return;

    if (file.size > 3 * 1024 * 1024) {
      setFormError('Image size must be under 3MB.');
      return;
    }

    setPhotoFile(file);
    const reader = new FileReader();
    reader.onloadend = () => {
      setPhotoPreview(reader.result as string);
      setFormError(null);
    };
    reader.readAsDataURL(file);
  }

  function removePhoto() {
    setPhotoPreview(null);
    setPhotoFile(null);
    if (fileInputRef.current) {
      fileInputRef.current.value = '';
    }
  }

  const mutation = useMutation({
    mutationFn: (payload: any) => candidateApi.register(payload),
    onSuccess: () => {
      navigate('/admin/candidates', { replace: true });
    },
    onError: (err) => {
      const norm = normalizeApiError(err);
      if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
      // Give clear actionable feedback if it's a 409 conflict
      if (norm.status === 409) {
        setFormError(
          norm.message ||
            'Scope or duplicate conflict: Your admin account is not scoped to this office/jurisdiction, or this party already has a candidate for this office.'
        );
      } else {
        setFormError(norm.message);
      }
    },
  });

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!effectiveCycleId) errs.cycleId = 'Please select an election cycle.';
    if (!officeId) errs.officeId = 'Select an office.';
    if (!partyId) errs.partyId = 'Select a party.';
    if (!name.trim()) errs.name = 'Enter the candidate name.';
    if (!effectiveJurisdiction) errs.jurisdiction = 'Select an office to determine jurisdiction.';
    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  }

  async function onSubmit(e: FormEvent) {
    e.preventDefault();
    if (mutation.isPending || isUploading) return;
    setFormError(null);
    if (!validate()) return;

    // Pre-check for an existing candidate for this party + office + cycle
    try {
      const existing = await candidateApi.listForOffice(officeId, true);
      const clash = existing.find(
        (c) =>
          c.status !== 'REJECTED' &&
          c.partyId === partyId &&
          c.electionCycleId === effectiveCycleId,
      );
      if (clash) {
        setFormError(
          `This party already has a ${clash.status} candidate (${clash.name}) for this office.`,
        );
        return;
      }
    } catch {
      // If the pre-check fails, fall through and let the server decide
    }

    // Upload the photo first, if one was selected and uploads are enabled.
    let uploadedUrl: string | null = null;
    if (photoFile) {
      if (!UPLOADS_ENABLED) {
        // No upload endpoint available — submit null rather than a broken URL.
        uploadedUrl = null;
      } else {
        try {
          setIsUploading(true);
          const { url } = await storageApi.uploadCandidatePhoto(photoFile);
          uploadedUrl = url;
        } catch (err) {
          setFormError(
            normalizeApiError(err).message || 'Photo upload failed. Please try again.',
          );
          return;
        } finally {
          setIsUploading(false);
        }
      }
    }

    mutation.mutate({
      name: name.trim(),
      partyId,
      officeId,
      electionCycleId: effectiveCycleId,
      jurisdictionValue: effectiveJurisdiction,
      manifesto: manifesto.trim() || null,
      photoRef: uploadedUrl,
    });
  }

  if (!user || (user.role !== 'ADMIN' && user.role !== 'SUPER_ADMIN')) {
    return (
      <div className="p-6 text-center">
        <h1 className="text-xl font-bold">Access denied</h1>
        <Link to="/" className="text-primary mt-2 inline-block">← Home</Link>
      </div>
    );
  }

  return (
    <motion.div
      initial={reduce ? false : { opacity: 0, y: 8 }}
      animate={{ opacity: 1, y: 0 }}
      transition={{ duration: 0.25 }}
      className="max-w-3xl mx-auto space-y-6"
    >
      <header>
        <p className="text-xs uppercase font-bold text-primary tracking-wider">
          Electoral Administration
        </p>
        <h1 className="text-3xl font-extrabold text-text dark:text-white tracking-tight mt-1">
          Register a Candidate
        </h1>
        <p className="text-sm text-text-muted dark:text-gray-400 mt-1">
          Candidates start as <strong>PENDING</strong> and must be approved by a Super Admin before appearing on citizen ballots.
        </p>
      </header>

      <Disclaimer compact />

      {availableCycles.length === 0 && !cyclesQuery.isPending && (
        <div className="p-4 rounded-md bg-warning-subtle border border-warning text-sm text-text dark:text-amber-200">
          <strong>No open election cycle found.</strong> A Super Administrator must create an election cycle first.
        </div>
      )}

      <form onSubmit={onSubmit} noValidate className="space-y-5 bg-white dark:bg-surface-raisedDark p-6 sm:p-8 rounded-lg border border-border dark:border-surface-borderDark shadow-sm">
        {/* Election Cycle */}
        <div>
          <label htmlFor="cycle-select" className="label">Election Cycle</label>
          <select
            id="cycle-select"
            value={effectiveCycleId}
            onChange={(e) => {
              setSelectedCycleId(e.target.value);
              setOfficeId('');
            }}
            disabled={mutation.isPending || isUploading || cyclesQuery.isPending}
            className="input"
          >
            {availableCycles.map((c) => (
              <option key={c.id} value={c.id}>
                {c.year} Election Cycle ({c.status})
              </option>
            ))}
          </select>
        </div>

        {/* Office */}
        <div>
          <label htmlFor="office-select" className="label">Electoral Office</label>
          {officesQuery.isPending ? (
            <p className="text-xs text-text-muted">Loading offices…</p>
          ) : !officesQuery.data?.length ? (
            <div className="p-3 rounded-md bg-surface dark:bg-surface-dark border border-border dark:border-surface-borderDark text-xs text-amber-600 dark:text-amber-400">
              No offices created for this cycle yet. Create an office under <strong>Offices</strong> first.
            </div>
          ) : (
            <select
              id="office-select"
              value={officeId}
              onChange={(e) => setOfficeId(e.target.value)}
              disabled={mutation.isPending || isUploading || officesQuery.isPending}
              className="input"
            >
              <option value="">Select an office in your scope…</option>
              {officesQuery.data.map((o) => (
                <option key={o.id} value={o.id}>
                  {officeTitle(o)} — {o.jurisdictionValue} ({o.jurisdictionLevel})
                </option>
              ))}
            </select>
          )}
          {fieldErrors.officeId && <span className="field-error">{fieldErrors.officeId}</span>}
          {selectedOffice && (
            <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
              Office Jurisdiction: <strong className="text-text dark:text-white">{selectedOffice.jurisdictionValue}</strong> ({selectedOffice.jurisdictionLevel})
            </p>
          )}
        </div>

        {/* Party */}
        <div>
          <label htmlFor="party-select" className="label">Political Party</label>
          <select
            id="party-select"
            value={partyId}
            onChange={(e) => setPartyId(e.target.value)}
            disabled={mutation.isPending || isUploading || partiesQuery.isPending}
            className="input"
          >
            <option value="">{partiesQuery.isPending ? 'Loading parties…' : 'Select a party…'}</option>
            {partiesQuery.data?.map((p) => (
              <option key={p.id} value={p.id}>
                {p.name} {(p as any).abbreviation ? `(${(p as any).abbreviation})` : ''}
              </option>
            ))}
          </select>
          {fieldErrors.partyId && <span className="field-error">{fieldErrors.partyId}</span>}
        </div>

        {/* Name */}
        <TextInput
          label="Candidate Full Legal Name"
          name="name"
          value={name}
          onChange={(e) => setName(e.target.value)}
          placeholder="e.g. Dr. Ngozi Balogun"
          error={fieldErrors.name}
          disabled={mutation.isPending || isUploading}
          required
        />

        {/* Image Upload */}
        <div className="space-y-2">
          <label className="label">Official Candidate Portrait (Photo)</label>
          <input
            ref={fileInputRef}
            type="file"
            accept="image/png, image/jpeg, image/jpg, image/webp"
            onChange={handleImageChange}
            className="hidden"
            id="candidate-photo-input"
          />

          {photoPreview ? (
            <div className="flex items-center gap-4 p-4 border border-border dark:border-surface-borderDark rounded-md bg-surface dark:bg-surface-dark">
              <img
                src={photoPreview}
                alt="Candidate Preview"
                className="w-20 h-20 rounded-full object-cover border-2 border-primary shadow-sm"
              />
              <div className="space-y-1">
                <p className="text-xs font-bold text-success">✓ Photo Selected</p>
                {isUploading && (
                  <p className="text-xs text-text-muted">Uploading photo…</p>
                )}
                <div className="flex gap-2">
                  <button
                    type="button"
                    onClick={() => fileInputRef.current?.click()}
                    disabled={mutation.isPending || isUploading}
                    className="text-xs font-semibold text-primary hover:underline disabled:opacity-50"
                  >
                    Change photo
                  </button>
                  <span className="text-xs text-text-muted">·</span>
                  <button
                    type="button"
                    onClick={removePhoto}
                    disabled={mutation.isPending || isUploading}
                    className="text-xs font-semibold text-danger hover:underline disabled:opacity-50"
                  >
                    Remove
                  </button>
                </div>
              </div>
            </div>
          ) : (
            <div
              onClick={() => {
                if (mutation.isPending || isUploading) return;
                fileInputRef.current?.click();
              }}
              className="border-2 border-dashed border-border dark:border-surface-borderDark rounded-md p-6 text-center cursor-pointer hover:border-primary hover:bg-gray-50 dark:hover:bg-gray-800/50 transition-colors"
            >
              <span className="text-3xl block mb-2">📸</span>
              <p className="text-sm font-semibold text-text dark:text-gray-200">
                Click to browse candidate photograph
              </p>
              <p className="text-xs text-text-muted dark:text-gray-400 mt-1">
                PNG, JPG, or WEBP up to 3MB
              </p>
            </div>
          )}
        </div>

        {/* Manifesto */}
        <div>
          <label htmlFor="manifesto-area" className="label">Electoral Manifesto / Platform (Optional)</label>
          <textarea
            id="manifesto-area"
            value={manifesto}
            onChange={(e) => setManifesto(e.target.value)}
            disabled={mutation.isPending || isUploading}
            rows={4}
            placeholder="Key policies, priorities, and platform summary..."
            className="input"
          />
        </div>

        {formError && (
          <div role="alert" className="p-3.5 rounded-md bg-danger-subtle border border-danger text-danger text-sm">
            <p className="font-bold">{formError}</p>
          </div>
        )}

        <div className="flex items-center gap-3 pt-2">
          <Button
            type="submit"
            loading={mutation.isPending || isUploading}
            disabled={mutation.isPending || isUploading || !availableCycles.length}
          >
            {mutation.isPending
              ? 'Registering…'
              : isUploading
                ? 'Uploading photo…'
                : 'Register Candidate'}
          </Button>
          <Link to="/admin/candidates" className="btn-secondary">
            Cancel
          </Link>
        </div>
      </form>
    </motion.div>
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
    default: return o.type;
  }
}