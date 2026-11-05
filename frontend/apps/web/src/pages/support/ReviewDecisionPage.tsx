import { useState } from 'react';
import { useLocation, useNavigate, useParams } from 'react-router-dom';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import { voterAdminApi, type VoterProfileRecord } from '../../api/voterAdminApi';
import { normalizeApiError } from '../../api/client';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';

export function ReviewDecisionPage() {
  const { id } = useParams<{ id: string }>();
  const location = useLocation();
  const navigate = useNavigate();
  const qc = useQueryClient();

  const [rejectReason, setRejectReason] = useState('');
  const [issuedVoterId, setIssuedVoterId] = useState<string | null>(null);

  const passedVoter = location.state?.voter as VoterProfileRecord | undefined;

  const voterQuery = useQuery({
    queryKey: ['support', 'voter', id],
    queryFn: () => voterAdminApi.getPendingVoterById(id!),
    enabled: !passedVoter && !!id,
    initialData: passedVoter,
  });

  const voter = voterQuery.data;

  const approveMutation = useMutation({
    mutationFn: () => voterAdminApi.approveVoter(id!),
    onSuccess: (data) => {
      setIssuedVoterId(data.voterId ?? 'VTR-ISSUED');
      qc.invalidateQueries({ queryKey: ['support', 'pending-voters'] });
      qc.invalidateQueries({ queryKey: ['support', 'approved-count'] });
      qc.invalidateQueries({ queryKey: ['admin', 'voters'] });
    },
  });

  const rejectMutation = useMutation({
    mutationFn: () => voterAdminApi.rejectVoter(id!, rejectReason),
    onSuccess: () => {
      qc.invalidateQueries({ queryKey: ['support', 'pending-voters'] });
      qc.invalidateQueries({ queryKey: ['support', 'rejected-count'] });
      navigate('/support/pending');
    },
  });

  if (voterQuery.isPending && !voter) {
    return <div className="p-8 text-center text-text-muted">Loading voter inspection record from database…</div>;
  }

  if (voterQuery.isError || !voter) {
    return (
      <div className="max-w-3xl mx-auto p-8 space-y-4">
        <div className="p-4 bg-danger-subtle text-danger border border-danger rounded-md text-sm">
          Failed to load application: {normalizeApiError(voterQuery.error).message}
        </div>
        <Button onClick={() => navigate('/support/pending')}>Return to Queue</Button>
      </div>
    );
  }

  return (
    <div className="max-w-3xl mx-auto space-y-6">
      <header className="flex items-center justify-between">
        <div>
          <button
            onClick={() => navigate('/support/pending')}
            className="text-xs text-primary hover:underline font-semibold mb-1"
          >
            ← Back to Verification Queue
          </button>
          <h1 className="text-2xl font-extrabold text-text dark:text-white">
            Voter Inspection: {voter.fullName}
          </h1>
          <p className="text-xs text-text-muted dark:text-gray-400">
            Application Identifier: <span className="font-mono font-bold">{voter.appIdentityNumber}</span>
          </p>
        </div>
      </header>

      <Disclaimer compact />

      {/* ⚠️ REAL DUPLICATE FRAUD WARNING FROM BACKEND ⚠️ */}
      {voter.isDuplicateSuspect && (
        <div className="p-5 rounded-lg border-2 border-red-600 bg-red-100 dark:bg-red-950/70 text-red-900 dark:text-red-100 space-y-2">
          <div className="flex items-center gap-2">
            <span className="text-2xl">⚠️</span>
            <strong className="text-base uppercase tracking-wider">
              High Risk: Potential Duplicate Registration ({Math.round((voter.duplicateRiskScore ?? 0.85) * 100)}% Match)
            </strong>
          </div>
          <p className="text-xs leading-relaxed font-medium">
            {voter.duplicateReason}
          </p>
          <p className="text-[11px] pt-1 border-t border-red-300 dark:border-red-900 text-red-800 dark:text-red-200">
            Matched Existing Record: <strong className="font-mono font-bold">{voter.suspectedOriginalVoterId || voter.suspectedOriginalId}</strong>.
            If this applicant is attempting multiple registrations, reject with justification.
          </p>
        </div>
      )}

      {approveMutation.isSuccess ? (
        <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-8 border-2 border-emerald-500 bg-emerald-50/40 text-center space-y-4">
          <div className="text-4xl">🎉</div>
          <h2 className="text-xl font-bold text-emerald-700 dark:text-emerald-300">
            Citizen Accredited & Approved!
          </h2>
          <p className="text-sm text-text-muted dark:text-gray-300">
            A confirmation email has been dispatched via Brevo SMTP containing their permanent credentials.
          </p>
          <div className="p-3 bg-white dark:bg-surface-dark rounded-md border border-emerald-300 dark:border-emerald-800 max-w-sm mx-auto">
            <span className="text-xs uppercase text-text-muted font-bold block">Assigned Official Voter ID</span>
            <span className="text-xl font-mono font-extrabold text-primary dark:text-emerald-400">
              {issuedVoterId}
            </span>
          </div>
          <Button onClick={() => navigate('/support/pending')} className="mt-4">
            Return to Verification Queue
          </Button>
        </div>
      ) : (
        <div className="space-y-6">
          <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-6 space-y-4">
            <h2 className="text-base font-bold text-text dark:text-white border-b border-border dark:border-surface-borderDark pb-2">
              Citizen Application Particulars (From Database)
            </h2>
            <div className="grid grid-cols-2 gap-4 text-xs">
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Legal Full Name</span>
                <span className="font-bold text-text dark:text-white text-sm">{voter.fullName}</span>
              </div>
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Registered State</span>
                <span className="font-bold text-text dark:text-white text-sm">{voter.registeredState}</span>
              </div>
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Local Government (LGA)</span>
                <span className="font-bold text-text dark:text-white text-sm">{voter.registeredLga}</span>
              </div>
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Electoral Ward</span>
                <span className="font-bold text-text dark:text-white text-sm">{voter.registeredWard}</span>
              </div>
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Senatorial District</span>
                <span className="font-bold text-text dark:text-white text-sm">{voter.senatorialDistrict || 'Derived from LGA'}</span>
              </div>
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Federal Constituency</span>
                <span className="font-bold text-text dark:text-white text-sm">{voter.federalConstituency || 'Derived from LGA'}</span>
              </div>
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Submission Timestamp</span>
                <span className="font-bold text-text dark:text-white text-sm">{new Date(voter.createdAt).toLocaleString()}</span>
              </div>
              <div>
                <span className="text-text-muted dark:text-gray-400 block font-semibold">Status</span>
                <span className="font-bold text-amber-600 dark:text-amber-400 text-sm">{voter.verificationStatus}</span>
              </div>
            </div>
          </div>

          {/* Action Operations */}
          <div className="card dark:bg-surface-raisedDark dark:border-surface-borderDark p-6 space-y-4">
            <h3 className="text-sm font-bold text-text dark:text-white uppercase tracking-wider">
              Verification Determination
            </h3>

            <Button
              onClick={() => approveMutation.mutate()}
              loading={approveMutation.isPending}
              className="w-full py-3 bg-emerald-600 hover:bg-emerald-700 text-white font-bold"
            >
              ✓ Approve Citizen & Dispatch Official Voter ID
            </Button>

            <div className="border-t border-border dark:border-surface-borderDark pt-4 space-y-2">
              <span className="text-xs font-semibold text-danger block">
                Reject Application (Required if duplicate or invalid documents):
              </span>
              <div className="flex gap-2">
                <input
                  type="text"
                  placeholder="e.g. Duplicate account detected in same LGA, unverified identity..."
                  value={rejectReason}
                  onChange={(e) => setRejectReason(e.target.value)}
                  className="input flex-1 text-xs"
                />
                <Button
                  variant="secondary"
                  onClick={() => rejectMutation.mutate()}
                  loading={rejectMutation.isPending}
                  disabled={!rejectReason.trim()}
                  className="text-xs text-danger hover:bg-danger-subtle border-danger whitespace-nowrap"
                >
                  Confirm Rejection
                </Button>
              </div>
            </div>
          </div>
        </div>
      )}
    </div>
  );
}