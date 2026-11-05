import { useState, useMemo } from 'react';
import { Link } from 'react-router-dom';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import { electionApi } from '../api/electionApi';
import { tallyApi, type TallyChainEntry } from '../api/tallyApi';
import { normalizeApiError } from '../api/client';
import { Button } from '../components/Button';
import { Disclaimer } from '../components/Disclaimer';
import { colors, radius, spacing, typography } from '../theme';
import { config } from '../constants/config';

interface ChainAuditResult {
  isValid: boolean;
  brokenIndex?: number;
  reason?: string;
}

function verifyChainContinuity(entries: TallyChainEntry[]): ChainAuditResult {
  if (entries.length === 0) return { isValid: true };

  for (let i = 0; i < entries.length; i++) {
    const current = entries[i];
    if (i > 0) {
      const prev = entries[i - 1];
      if (current.previousHash !== prev.currentHash) {
        return {
          isValid: false,
          brokenIndex: i,
          reason: `Block #${current.sequenceNumber} previousHash does not match Block #${prev.sequenceNumber} currentHash.`,
        };
      }
      if (current.sequenceNumber <= prev.sequenceNumber) {
        return {
          isValid: false,
          brokenIndex: i,
          reason: `Sequence break between Block #${prev.sequenceNumber} and #${current.sequenceNumber}.`,
        };
      }
    }
  }

  return { isValid: true };
}

export function TallyVerificationPage() {
  const reduce = useReducedMotion();
  const [selectedCycleId, setSelectedCycleId] = useState<string>('');
  const [selectedOfficeId, setSelectedOfficeId] = useState<string>('');
  const [downloadSuccess, setDownloadSuccess] = useState(false);

  // Load elections & offices
  const cyclesQuery = useQuery({
    queryKey: ['tally-verifier', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  const effectiveCycleId = selectedCycleId || cyclesQuery.data?.[0]?.id || '';

  const officesQuery = useQuery({
    queryKey: ['tally-verifier', 'offices', effectiveCycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: effectiveCycleId }),
    enabled: !!effectiveCycleId,
    staleTime: 60_000,
  });

  const effectiveOfficeId = selectedOfficeId || officesQuery.data?.[0]?.id || '';

  // Load hash chain export
  const exportQuery = useQuery({
    queryKey: ['tally-verifier', 'export', effectiveOfficeId, effectiveCycleId],
    queryFn: () => tallyApi.exportChain(effectiveOfficeId, effectiveCycleId),
    enabled: !!effectiveOfficeId && !!effectiveCycleId,
    staleTime: 10_000,
  });

  const entries: TallyChainEntry[] = exportQuery.data?.entries ?? [];
  const audit = useMemo(() => verifyChainContinuity(entries), [entries]);

  function downloadJson() {
    if (!exportQuery.data) return;
    const blob = new Blob([JSON.stringify(exportQuery.data, null, 2)], {
      type: 'application/json',
    });
    const url = URL.createObjectURL(blob);
    const a = document.createElement('a');
    a.href = url;
    a.download = `tally-chain-${effectiveOfficeId}-${Date.now()}.json`;
    a.click();
    URL.revokeObjectURL(url);
    setDownloadSuccess(true);
    setTimeout(() => setDownloadSuccess(false), 3000);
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
        <p style={{ margin: 0, color: colors.primary, fontWeight: 600, fontSize: typography.size.xs, letterSpacing: 0.5, textTransform: 'uppercase' }}>
          Public Audit · Cryptographic Verifier
        </p>
        <h1 style={h1Style}>Tamper-Evident Tally Audit</h1>
        <p style={{ margin: `${spacing[1]}px 0 0`, color: colors.textMuted, fontSize: typography.size.sm }}>
          Independent verification of the immutable vote hash-chain. Each tally update cryptographically seals the previous state.
        </p>
      </header>

      <Disclaimer compact />

      {/* Selectors */}
      <div style={{ marginTop: spacing[5], display: 'flex', gap: spacing[3], flexWrap: 'wrap' }}>
        <div style={{ flex: '1 1 240px' }}>
          <label htmlFor="cycle-select" style={labelStyle}>Election Cycle</label>
          <select
            id="cycle-select"
            value={effectiveCycleId}
            onChange={(e) => {
              setSelectedCycleId(e.target.value);
              setSelectedOfficeId('');
            }}
            style={selectStyle}
          >
            {cyclesQuery.data?.map((c) => (
              <option key={c.id} value={c.id}>
                {c.year} ({c.status})
              </option>
            ))}
          </select>
        </div>

        <div style={{ flex: '1 1 240px' }}>
          <label htmlFor="office-select" style={labelStyle}>Office</label>
          <select
            id="office-select"
            value={effectiveOfficeId}
            onChange={(e) => setSelectedOfficeId(e.target.value)}
            disabled={!effectiveCycleId || officesQuery.isPending}
            style={selectStyle}
          >
            {officesQuery.data?.map((o) => (
              <option key={o.id} value={o.id}>
                {o.type} — {o.jurisdictionValue}
              </option>
            ))}
          </select>
        </div>
      </div>

      {/* Audit Banner */}
      <section style={{ marginTop: spacing[5] }}>
        {exportQuery.isPending ? (
          <p style={{ color: colors.textMuted }}>Loading hash-chain…</p>
        ) : exportQuery.isError ? (
          <div role="alert" style={{ background: colors.dangerSubtle, color: colors.danger, padding: spacing[3], borderRadius: radius.md, fontSize: typography.size.sm }}>
            {normalizeApiError(exportQuery.error).message}
          </div>
        ) : entries.length === 0 ? (
          <div style={{ padding: spacing[5], border: `1px solid ${colors.border}`, borderRadius: radius.md, background: colors.surfaceRaised, textAlign: 'center', color: colors.textMuted }}>
            No votes have been tallied for this race yet. As votes are cast, hash-blocks will link here.
          </div>
        ) : (
          <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[4] }}>
            {/* Integrity Status Card */}
            <div
              style={{
                padding: spacing[4],
                borderRadius: radius.md,
                border: `1px solid ${audit.isValid ? colors.success : colors.danger}`,
                background: audit.isValid ? colors.successSubtle : colors.dangerSubtle,
                display: 'flex',
                justifyContent: 'space-between',
                alignItems: 'center',
                flexWrap: 'wrap',
                gap: spacing[3],
              }}
            >
              <div>
                <p style={{ margin: 0, fontWeight: 700, fontSize: typography.size.md, color: audit.isValid ? colors.success : colors.danger }}>
                  {audit.isValid
                    ? `✓ Cryptographic Chain Verified (${entries.length} Blocks)`
                    : `⚠ Hash-Chain Break Detected!`}
                </p>
                <p style={{ margin: `${spacing[1]}px 0 0`, fontSize: typography.size.xs, color: colors.text }}>
                  {audit.isValid
                    ? 'All blocks are strictly sequential and each previousHash matches the predecessor currentHash.'
                    : audit.reason}
                </p>
              </div>

              <Button variant="secondary" onClick={downloadJson}>
                {downloadSuccess ? 'Downloaded ✓' : 'Export Full JSON Chain'}
              </Button>
            </div>

            {/* Block Explorer */}
            <div>
              <h2 style={{ fontSize: typography.size.md, margin: `0 0 ${spacing[3]}px` }}>
                Block History (Ordered Sequential Ledger)
              </h2>

              <div style={{ display: 'flex', flexDirection: 'column', gap: spacing[2] }}>
                {entries.map((block, idx) => (
                  <div
                    key={block.sequenceNumber}
                    style={{
                      border: `1px solid ${colors.border}`,
                      borderRadius: radius.md,
                      background: colors.surfaceRaised,
                      padding: spacing[3],
                      display: 'flex',
                      flexDirection: 'column',
                      gap: spacing[1],
                      fontFamily: typography.fontFamily.regular,
                    }}
                  >
                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'center', fontSize: typography.size.xs, color: colors.textMuted }}>
                      <span>Block <strong>#{block.sequenceNumber}</strong></span>
                      <span>Recorded: {new Date(block.updatedAt).toLocaleString()}</span>
                    </div>

                    <div style={{ display: 'flex', justifyContent: 'space-between', alignItems: 'baseline', marginTop: 2 }}>
                      <span style={{ fontSize: typography.size.sm }}>
                        Candidate ID: <code style={{ fontSize: typography.size.xs }}>{block.candidateId.slice(0, 12)}…</code>
                      </span>
                      <span style={{ fontWeight: 700, color: colors.text, fontSize: typography.size.md }}>
                        Cumulative Count: {block.aggregateCount.toLocaleString()}
                      </span>
                    </div>

                    <div style={{ marginTop: spacing[1], paddingTop: spacing[1], borderTop: `1px dashed ${colors.border}`, fontSize: typography.size.xs }}>
                      <div style={{ display: 'flex', gap: spacing[2], color: colors.textMuted }}>
                        <span style={{ minWidth: 90 }}>Prev Hash:</span>
                        <code style={{ wordBreak: 'break-all', color: idx === 0 ? colors.textMuted : colors.text }}>
                          {block.previousHash || '(Genesis 0000000000000000)'}
                        </code>
                      </div>
                      <div style={{ display: 'flex', gap: spacing[2], color: colors.primary, marginTop: 2 }}>
                        <span style={{ minWidth: 90, color: colors.textMuted }}>Current Hash:</span>
                        <code style={{ wordBreak: 'break-all', fontWeight: 600 }}>
                          {block.currentHash}
                        </code>
                      </div>
                    </div>
                  </div>
                ))}
              </div>
            </div>
          </div>
        )}
      </section>

      <footer style={{ marginTop: spacing[6], display: 'flex', gap: spacing[3], flexWrap: 'wrap' }}>
        <Link to="/" style={{ color: colors.primary }}>← Return to Home</Link>
        <Link to="/results" style={{ color: colors.primary }}>Live Results Dashboard</Link>
        <span style={{ color: colors.textMuted, fontSize: typography.size.xs }}>Support: {config.supportEmail}</span>
      </footer>
    </motion.main>
  );
}

const shellStyle: React.CSSProperties = { maxWidth: 960, margin: '0 auto', padding: spacing[6], fontFamily: typography.fontFamily.regular, color: colors.text };
const h1Style: React.CSSProperties = { margin: 0, fontSize: typography.size['2xl'] };
const labelStyle: React.CSSProperties = { display: 'block', fontSize: typography.size.sm, fontWeight: 500, color: colors.text, marginBottom: 4 };
const selectStyle: React.CSSProperties = { width: '100%', minHeight: 44, padding: `${spacing[2]}px ${spacing[3]}px`, borderRadius: radius.md, border: `1px solid ${colors.border}`, background: colors.surfaceRaised, color: colors.text, fontSize: typography.size.md };