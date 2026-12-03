import { useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { Link, useNavigate } from 'react-router-dom';
import { motion } from 'framer-motion';
import { Disclaimer } from '../../components/Disclaimer';
import { Button } from '../../components/Button';
import { voterApi } from '../../api/voterApi';
import { useSelfieDataUri } from '../../hooks/useSelfie';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';
import { buildVoterCardPrintHtml } from '../../utils/voterCardPrint';

/**
 * Voter profile page — shows the signed-in voter's registration details
 * and lets them download/share their demo voter ID card (PDF via browser print).
 *
 * Route: /voter/profile   (VOTER role only)
 */
export function VoterProfilePage() {
  const navigate = useNavigate();
  const [printBusy, setPrintBusy] = useState(false);
  const [showPrint, setShowPrint] = useState(false);

  const profileQuery = useQuery({
    queryKey: ['voter', 'me'],
    queryFn: () => voterApi.me(),
    staleTime: 30_000,
  });

  const selfie = useSelfieDataUri(
    profileQuery.data?.id,
    (profileQuery.data as any)?.hasSelfie,
  );

  const p = profileQuery.data;

  if (profileQuery.isPending) {
    return (
      <main className="max-w-2xl mx-auto py-12 px-4">
        <div className="flex flex-col items-center justify-center min-h-[400px]">
          <div className="h-8 w-32 bg-gray-200 dark:bg-gray-700 rounded animate-pulse mb-4" />
          <div className="h-48 w-full bg-gray-100 dark:bg-gray-800 rounded animate-pulse" />
        </div>
        <Disclaimer compact />
      </main>
    );
  }

  if (profileQuery.isError || !p) {
    return (
      <main className="max-w-2xl mx-auto py-12 px-4">
        <div className="text-center">
          <h1 className="text-2xl font-bold text-text dark:text-white mb-2">
            Voter profile not found
          </h1>
          <p className="text-text-muted dark:text-gray-400 mb-6">
            {normalizeError(profileQuery.error)}
          </p>
          <Button
            variant="primary"
            onClick={() => navigate('/')}
            fullWidth
          >
            Back to home
          </Button>
        </div>
        <Disclaimer compact />
      </main>
    );
  }

  const vin = p.voterId ?? 'Pending approval';
  const ain = p.appIdentityNumber ?? '—';
  const fullName = (p.fullName ?? '—').toUpperCase();
  const dob = p.dateOfBirth ? formatDob(p.dateOfBirth) : 'Not provided';
  const issuedAt = p.verifiedAt ? formatDateShort(p.verifiedAt) : 'Not yet';
  const status = (p.verificationStatus ?? 'PENDING_VERIFICATION').replace(/_/g, ' ');

  // Build print data when needed
  const printData = {
    vin,
    ain,
    fullName,
    state: p.registeredState ?? '—',
    lga: p.registeredLga ?? '—',
    ward: p.registeredWard ?? '—',
    status,
    dob,
    senatorial: p.senatorialDistrict ?? 'Not assigned',
    constituency: p.federalConstituency ?? 'Not assigned',
    photoDataUri: selfie,
    issuedAt,
  };

  const handlePrintCard = () => {
    setPrintBusy(true);
    // Open a print-only window with the card HTML
    const printHtml = buildVoterCardPrintHtml(printData);
    const printWin = window.open('', '_blank', 'width=800,height=900');
    if (!printWin) {
      setPrintBusy(false);
      alert('Could not open print window. Please allow pop-ups for this site.');
      return;
    }
    printWin.document.write(printHtml);
    printWin.document.close();
    // Wait a moment for fonts/images to load, then print
    printWin.onload = () => {
      setTimeout(() => {
        printWin.print();
        printWin.close();
        setPrintBusy(false);
      }, 500);
    };
  };

  const handleShareCard = () => {
    const title = 'VoteNaija Demo Voter Card';
    const text = `My demo voter card from VoteNaija — AIN: ${ain}`;
    const url = window.location.href;
    if (navigator.share) {
      navigator.share({ title, text, url }).catch(() => {
        // Share cancelled or failed — silent
      });
    } else {
      // Fallback: copy AIN to clipboard
      navigator.clipboard
        .writeText(ain)
        .then(() => {
          alert(`Voter ID (AIN) copied to clipboard:\n${ain}`);
        })
        .catch(() => {
          alert(`Your Voter ID (AIN): ${ain}`);
        });
    }
  };

  return (
    <main className="max-w-2xl mx-auto py-12 px-4">
      <div className="flex items-center justify-between mb-6">
        <Link to="/" className="text-sm text-text-muted dark:text-gray-400 hover:underline">
          ← Back to home
        </Link>
        <h1 className="text-xl font-bold text-text dark:text-white">Voter Profile</h1>
      </div>

      {showPrint ? (
        <motion.div
          initial={{ opacity: 0, scale: 0.95 }}
          animate={{ opacity: 1, scale: 1 }}
          className="fixed inset-0 z-50 flex items-center justify-center bg-black/60 backdrop-blur-sm p-4"
          onClick={() => setShowPrint(false)}
        >
          <motion.div
            initial={{ opacity: 0, y: 20 }}
            animate={{ opacity: 1, y: 0 }}
            className="bg-white dark:bg-surface-dark rounded-xl p-6 max-w-lg w-full max-h-[90vh] overflow-auto shadow-2xl border border-border dark:border-surface-borderDark"
            onClick={(e) => e.stopPropagation()}
          >
            <div className="flex items-center justify-between mb-4">
              <h2 className="text-lg font-bold text-text dark:text-white">Download Voter ID Card</h2>
              <Button
                variant="danger"
                size="sm"
                onClick={() => setShowPrint(false)}
                className="ml-2"
              >
                Close
              </Button>
            </div>
            <p className="text-sm text-text-muted dark:text-gray-400 mb-4">
              Your browser will open the print dialog. Choose "Save as PDF" to download your demo voter ID card.
            </p>
            <div className="bg-gray-50 dark:bg-surface-darkDark rounded-lg p-4 mb-4 border border-border dark:border-surface-borderDark">
              <div className="flex justify-between items-center mb-2">
                <span className="text-xs font-semibold text-text-muted dark:text-gray-400 uppercase">Voter ID (VIN)</span>
                <span className="text-sm font-mono font-bold text-text dark:text-white">{vin}</span>
              </div>
              <div className="flex justify-between items-center mb-2">
                <span className="text-xs font-semibold text-text-muted dark:text-gray-400 uppercase">App Identity Number (AIN)</span>
                <span className="text-sm font-mono font-bold text-text dark:text-white">{ain}</span>
              </div>
              <div className="flex justify-between items-center">
                <span className="text-xs font-semibold text-text-muted dark:text-gray-400 uppercase">Full Name</span>
                <span className="text-sm font-bold text-text dark:text-white">{fullName}</span>
              </div>
            </div>
            <Button
              variant="primary"
              loading={printBusy}
              onClick={handlePrintCard}
              fullWidth
              className="mb-3"
            >
              🖨️ Print / Save as PDF
            </Button>
            <Button
              variant="secondary"
              onClick={handleShareCard}
              fullWidth
            >
              📤 Share Card
            </Button>
            <p className="text-xs text-text-muted dark:text-gray-400 mt-3 text-center">
              This is a DEMO card — not an official INEC document.
            </p>
          </motion.div>
        </motion.div>
      ) : (
        <div className="bg-white dark:bg-surface-dark rounded-xl p-8 shadow-sm border border-border dark:border-surface-borderDark">
          <div className="flex flex-col md:flex-row md:items-center gap-6 mb-8">
            <div className="relative">
              <div className="w-32 h-32 bg-gray-200 dark:bg-gray-700 rounded-full flex items-center justify-center mx-auto md:mx-0 mb-4 md:mb-0 overflow-hidden border-2 border-primary dark:border-emerald-400">
                {selfie ? (
                  <img src={selfie} alt="Voter photo" className="w-full h-full object-cover" />
                ) : (
                  <span className="text-4xl">👤</span>
                )}
              </div>
              {(p as any)?.hasSelfie && (
                <div className="absolute bottom-0 right-0 bg-emerald-500 text-white rounded-full p-1.5 text-xs font-bold shadow-lg">
                  ✓ Photo on file
                </div>
              )}
            </div>
            <div className="flex-1">
              <div className="flex items-center gap-2 mb-1">
                <span className="text-xs font-bold text-primary dark:text-emerald-400 uppercase tracking-wider">
                  {status === 'APPROVED' ? 'VERIFIED' : status}
                </span>
                {(p as any)?.hasSelfie && (
                  <span className="text-xs bg-blue-100 dark:bg-blue-900/30 text-blue-700 dark:text-blue-400 px-2 py-1 rounded-md font-semibold">PHOTO ON FILE</span>
                )}
              </div>
              <h2 className="text-2xl font-bold text-text dark:text-white mb-2">{fullName}</h2>
              <p className="text-text-muted dark:text-gray-400 text-sm">
                {`${p.registeredState ?? '—'} · ${p.registeredLga ?? '—'} · ${p.registeredWard ?? '—'}`}
              </p>
            </div>
            <div className="text-right">
              <div className="text-xs font-semibold text-text-muted dark:text-gray-400 uppercase mb-1">Voter ID (VIN)</div>
              <div className="text-lg font-mono font-bold text-text dark:text-white">{vin}</div>
            </div>
          </div>

          <hr className="border-border dark:border-surface-borderDark mb-6" />

          <div className="grid grid-cols-1 md:grid-cols-2 gap-4 mb-6">
            <InfoRow label="App Identity Number (AIN)" value={ain} mono />
            <InfoRow label="State of Registration" value={p.registeredState ?? 'Not assigned'} />
            <InfoRow label="LGA" value={p.registeredLga ?? 'Not assigned'} />
            <InfoRow label="Electoral Ward" value={p.registeredWard ?? 'Not assigned'} />
            <InfoRow label="Date of Birth" value={dob} />
            <InfoRow label="Registered" value={issuedAt} />
            <InfoRow label="Senatorial District" value={p.senatorialDistrict ?? 'Not assigned'} />
            <InfoRow label="Federal Constituency" value={p.federalConstituency ?? 'Not assigned'} />
          </div>

          <div className="bg-primary-subtle dark:bg-primary-darkSubtle border border-primary/20 dark:border-emerald-500/30 rounded-lg p-4 mb-6">
            <h3 className="text-sm font-bold text-primary dark:text-emerald-400 mb-2">Download Your Demo Voter ID Card</h3>
            <p className="text-xs text-text-muted dark:text-gray-400 mb-4">
              Generate a printable DEMO voter ID card (PDF). Choose "Save as PDF" in the print dialog.
              Not an official INEC document — for demonstration purposes only.
            </p>
            <div className="flex flex-col sm:flex-row gap-3">
              <Button
                variant="primary"
                loading={printBusy}
                onClick={() => setShowPrint(true)}
                fullWidth
                sm:fullWidth={false}
              >
                🖨️ Create Card PDF
              </Button>
              <Button
                variant="secondary"
                onClick={handleShareCard}
                fullWidth
                sm:fullWidth={false}
              >
                📤 Share
              </Button>
            </div>
          </div>

          <Disclaimer compact />
        </div>
      )}
    </main>
  );
}

function InfoRow({ label, value, mono }: { label: string; value: string; mono?: boolean }) {
  return (
    <div className="bg-gray-50 dark:bg-surface-darkDark rounded-lg p-3 border border-border dark:border-surface-borderDark">
      <div className="text-xs font-semibold text-text-muted dark:text-gray-400 uppercase mb-1">{label}</div>
      <div className={`text-sm font-bold text-text dark:text-white ${mono ? 'font-mono' : ''}`}>{value}</div>
    </div>
  );
}

function formatDob(raw: string): string {
  try {
    const [y, m, d] = raw.split('-');
    const months = ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC'];
    return `${d} ${months[parseInt(m, 10) - 1] || m} ${y}`;
  } catch {
    return raw;
  }
}

function formatDateShort(iso: string): string {
  try {
    return new Date(iso).toLocaleDateString(undefined, { year: 'numeric', month: 'short', day: 'numeric' });
  } catch {
    return iso;
  }
}

function normalizeError(error: any): string {
  if (!error) return 'Unable to load your profile. Please try again.';
  if (error.status === 404) return 'No voter profile found for your account. Complete registration first.';
  if (error.status === 403) return 'You do not have permission to view this profile.';
  return error.message ?? 'Something went wrong loading your profile.';
}
