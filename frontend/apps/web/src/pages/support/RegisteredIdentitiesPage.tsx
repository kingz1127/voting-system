import { useState } from 'react';
import { keepPreviousData, useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import {
  identityAdminApi,
  type AdminIdentity,
  type IdentityReviewAction,
  type IdentityStatus,
} from '../../api/identityAdminApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';

const STATUS_LABEL: Record<IdentityStatus, string> = {
  PENDING_EMAIL_VERIFICATION: 'Awaiting email OTP',
  EMAIL_VERIFIED: 'Email verified',
  ACTIVE: 'Active',
  FLAGGED_DUPLICATE: 'Flagged duplicate',
  REVOKED: 'Revoked',
};

const STATUS_STYLE: Record<IdentityStatus, string> = {
  PENDING_EMAIL_VERIFICATION: 'bg-amber-100 text-amber-800 dark:bg-amber-950 dark:text-amber-300',
  EMAIL_VERIFIED: 'bg-sky-100 text-sky-800 dark:bg-sky-950 dark:text-sky-300',
  ACTIVE: 'bg-emerald-100 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300',
  FLAGGED_DUPLICATE: 'bg-red-100 text-red-800 dark:bg-red-950 dark:text-red-300',
  REVOKED: 'bg-gray-200 text-gray-700 dark:bg-gray-800 dark:text-gray-300',
};

const FILTERS: Array<IdentityStatus | 'ALL'> = [
  'ALL',
  'PENDING_EMAIL_VERIFICATION',
  'EMAIL_VERIFIED',
  'FLAGGED_DUPLICATE',
  'REVOKED',
];

interface PendingAction {
  identity: AdminIdentity;
  action: IdentityReviewAction;
}

export function RegisteredIdentitiesPage() {
  const qc = useQueryClient();
  const [status, setStatus] = useState<IdentityStatus | 'ALL'>('ALL');
  const [search, setSearch] = useState('');
  const [page, setPage] = useState(0);
  const [pending, setPending] = useState<PendingAction | null>(null);
  const [note, setNote] = useState('');
  const [toast, setToast] = useState<{ kind: 'ok' | 'err'; text: string } | null>(null);

  const listQuery = useQuery({
    queryKey: ['support', 'identities', status, search, page],
    queryFn: () => identityAdminApi.list({ status, search, page }),
    placeholderData: keepPreviousData,
    refetchInterval: 20_000,
  });

  const reviewMutation = useMutation({
    mutationFn: (p: { id: string; action: IdentityReviewAction; note?: string }) =>
      identityAdminApi.review(p.id, p.action, p.note),
    onSuccess: () => {
      setToast({ kind: 'ok', text: 'Identity updated.' });
      setPending(null);
      setNote('');
      qc.invalidateQueries({ queryKey: ['support', 'identities'] });
    },
    onError: (e) => setToast({ kind: 'err', text: normalizeApiError(e).message }),
  });

  const resendMutation = useMutation({
    mutationFn: (id: string) => identityAdminApi.resendVerification(id),
    onSuccess: () => setToast({ kind: 'ok', text: 'A new verification code was emailed.' }),
    onError: (e) => setToast({ kind: 'err', text: normalizeApiError(e).message }),
  });

  const data = listQuery.data;
  const counts = data?.countsByStatus;
  const needsNote = pending && pending.action !== 'RESTORE';

  function openAction(identity: AdminIdentity, action: IdentityReviewAction) {
    setToast(null);
    setNote('');
    setPending({ identity, action });
  }

  function confirmAction() {
    if (!pending) return;
    reviewMutation.mutate({
      id: pending.identity.id,
      action: pending.action,
      note: note.trim() || undefined,
    });
  }

  return (
    <div className="space-y-6">
      <header>
        <span className="text-xs uppercase font-bold tracking-wider text-primary">
          Identity Registrations
        </span>
        <h1 className="text-3xl font-extrabold text-text dark:text-white">Registered Citizens</h1>
        <p className="text-sm text-text-muted dark:text-gray-400">
          Everyone who has registered through the mobile app, including people who never finished
          email verification or the voter application step.
        </p>
      </header>

      <Disclaimer compact />

      {/* Status counts */}
      <div className="flex flex-wrap gap-2">
        {FILTERS.map((f) => {
          const count = f === 'ALL'
            ? counts ? Object.values(counts).reduce((a, b) => a + b, 0) : undefined
            : counts?.[f];
          const active = status === f;
          return (
            <button
              key={f}
              onClick={() => { setStatus(f); setPage(0); }}
              className={`text-xs font-bold px-3 py-1.5 rounded-full border transition-colors ${
                active
                  ? 'bg-primary text-white border-primary'
                  : 'border-border dark:border-surface-borderDark text-text dark:text-gray-200'
              }`}
            >
              {f === 'ALL' ? 'All' : STATUS_LABEL[f]}
              {count !== undefined && <span className="ml-1.5 opacity-80">({count})</span>}
            </button>
          );
        })}
      </div>

      <input
        type="text"
        placeholder="Search by name, email or AIN…"
        value={search}
        onChange={(e) => { setSearch(e.target.value); setPage(0); }}
        className="input max-w-sm text-sm"
      />

      {toast && (
        <div
          role={toast.kind === 'err' ? 'alert' : 'status'}
          className={`p-3 rounded-md text-sm border ${
            toast.kind === 'err'
              ? 'bg-danger-subtle border-danger text-danger'
              : 'bg-emerald-50 border-emerald-300 text-emerald-800 dark:bg-emerald-950 dark:text-emerald-300'
          }`}
        >
          {toast.text}
        </div>
      )}

      {listQuery.isPending ? (
        <div className="p-8 text-center text-text-muted">Loading registrations…</div>
      ) : listQuery.isError ? (
        <div role="alert" className="p-4 rounded-md bg-danger-subtle border border-danger text-danger text-sm">
          {normalizeApiError(listQuery.error).message}
        </div>
      ) : data && data.items.length === 0 ? (
        <div className="p-8 text-center border border-border dark:border-surface-borderDark rounded-lg text-text-muted">
          No registrations match this filter.
        </div>
      ) : (
        <div className="space-y-3">
          {data?.items.map((i) => (
            <div
              key={i.id}
              className="card dark:bg-surface-raisedDark border border-border dark:border-surface-borderDark p-4 space-y-3"
            >
              <div className="flex flex-wrap items-center gap-2">
                <h3 className="text-base font-bold text-text dark:text-white">{i.fullName}</h3>
                {i.appIdentityNumber && (
                  <span className="font-mono text-xs px-2 py-0.5 rounded bg-gray-100 dark:bg-surface-borderDark text-text-muted dark:text-gray-300">
                    {i.appIdentityNumber}
                  </span>
                )}
                <span className={`text-[11px] font-bold px-2 py-0.5 rounded-full ${STATUS_STYLE[i.status]}`}>
                  {STATUS_LABEL[i.status]}
                </span>
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-x-4 gap-y-1 text-xs text-text-muted dark:text-gray-400">
                <span><strong>Email:</strong> {i.email}</span>
                <span><strong>DOB:</strong> {i.dateOfBirth}</span>
                <span><strong>Residence:</strong> {i.stateOfResidence}</span>
                <span><strong>Origin:</strong> {i.stateOfOrigin} / {i.lgaOfOrigin}</span>
                <span><strong>Registered:</strong> {new Date(i.createdAt).toLocaleString()}</span>
                <span>
                  <strong>Email verified:</strong>{' '}
                  {i.emailVerifiedAt ? new Date(i.emailVerifiedAt).toLocaleString() : 'No'}
                  {i.emailVerificationAttempts > 0 && ` (${i.emailVerificationAttempts} failed tries)`}
                </span>
              </div>

              {i.reviewNote && (
                <div className="p-2 rounded bg-gray-50 dark:bg-surface-dark text-xs text-text dark:text-gray-200">
                  <strong>Support note:</strong> {i.reviewNote}
                  {i.reviewedAt && (
                    <span className="text-text-muted"> — {new Date(i.reviewedAt).toLocaleString()}</span>
                  )}
                </div>
              )}

              <div className="flex flex-wrap gap-2 pt-1">
                {i.status === 'PENDING_EMAIL_VERIFICATION' && (
                  <Button
                    variant="secondary"
                    className="text-xs px-3 py-1.5"
                    loading={resendMutation.isPending && resendMutation.variables === i.id}
                    onClick={() => { setToast(null); resendMutation.mutate(i.id); }}
                  >
                    Resend email code
                  </Button>
                )}
                {(i.status === 'PENDING_EMAIL_VERIFICATION' || i.status === 'EMAIL_VERIFIED' || i.status === 'ACTIVE') && (
                  <Button
                    variant="secondary"
                    className="text-xs px-3 py-1.5"
                    onClick={() => openAction(i, 'FLAG_DUPLICATE')}
                  >
                    Flag duplicate
                  </Button>
                )}
                {i.status !== 'REVOKED' && (
                  <Button
                    variant="danger"
                    className="text-xs px-3 py-1.5"
                    onClick={() => openAction(i, 'REVOKE')}
                  >
                    Revoke
                  </Button>
                )}
                {(i.status === 'FLAGGED_DUPLICATE' || i.status === 'REVOKED') && (
                  <Button
                    className="text-xs px-3 py-1.5"
                    onClick={() => openAction(i, 'RESTORE')}
                  >
                    Restore
                  </Button>
                )}
              </div>
            </div>
          ))}

          {/* Pagination */}
          {data && data.totalPages > 1 && (
            <div className="flex items-center justify-between pt-2 text-xs text-text-muted">
              <span>
                Page {data.page + 1} of {data.totalPages} · {data.totalItems} total
              </span>
              <div className="flex gap-2">
                <Button variant="secondary" className="text-xs px-3 py-1.5" disabled={page === 0} onClick={() => setPage((p) => p - 1)}>
                  ← Prev
                </Button>
                <Button variant="secondary" className="text-xs px-3 py-1.5" disabled={page + 1 >= data.totalPages} onClick={() => setPage((p) => p + 1)}>
                  Next →
                </Button>
              </div>
            </div>
          )}
        </div>
      )}

      {/* Confirm dialog */}
      {pending && (
        <div className="fixed inset-0 z-50 flex items-center justify-center bg-black/50 p-4" role="dialog" aria-modal="true">
          <div className="card dark:bg-surface-raisedDark w-full max-w-md p-6 space-y-4">
            <h2 className="text-lg font-bold text-text dark:text-white">
              {pending.action === 'FLAG_DUPLICATE' && 'Flag as duplicate'}
              {pending.action === 'REVOKE' && 'Revoke identity'}
              {pending.action === 'RESTORE' && 'Restore identity'}
            </h2>
            <p className="text-xs text-text-muted dark:text-gray-400">
              {pending.identity.fullName}
              {pending.identity.appIdentityNumber ? ` · ${pending.identity.appIdentityNumber}` : ''}
            </p>
            <textarea
              className="input w-full text-sm"
              rows={3}
              maxLength={500}
              placeholder={needsNote ? 'Reason (required)' : 'Note (optional)'}
              value={note}
              onChange={(e) => setNote(e.target.value)}
            />
            <div className="flex justify-end gap-2">
              <Button variant="secondary" onClick={() => setPending(null)}>Cancel</Button>
              <Button
                variant={pending.action === 'REVOKE' ? 'danger' : 'primary'}
                loading={reviewMutation.isPending}
                disabled={!!needsNote && !note.trim()}
                onClick={confirmAction}
              >
                Confirm
              </Button>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}
