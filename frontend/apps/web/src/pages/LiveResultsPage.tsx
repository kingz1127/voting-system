import { useEffect, useMemo, useRef, useState } from 'react';
import { useQuery } from '@tanstack/react-query';
import { motion, useReducedMotion } from 'framer-motion';
import type {
  LiveConnectionStatus,
  LiveResultsMessage,
  Office,
} from '@nv/shared';
import { electionApi } from '../api/electionApi';
import { liveResultsApi } from '../api/liveResultsApi';
import { connectLiveResults, type LiveResultsHandle } from '../api/liveResultsSocket';
import { normalizeApiError } from '../api/client';
import { Disclaimer } from '../components/Disclaimer';
import { Button } from '../components/Button';
import { colors, radius, spacing, typography } from '../../../../src/theme';
import { config } from '../constants/config';

/**
 * Public live results. No login required.
 *
 * Every render path (loading, error, empty, populated) renders a well-
 * formed page with a level-one heading. This is not cosmetic: axe-core
 * `page-has-heading-one` is a real WCAG 1.3.1 (Info and Relationships)
 * concern, and the empty states are user-visible states, not internal
 * intermediate screens.
 */
export function LiveResultsPage() {
  const reduce = useReducedMotion();
  const [selectedCycleId, setSelectedCycleId] = useState<string | null>(null);
  const [selectedOfficeId, setSelectedOfficeId] = useState<string | null>(null);
  const [messages, setMessages] = useState<LiveResultsMessage[]>([]);
  const [connStatus, setConnStatus] = useState<LiveConnectionStatus>('connecting');
  const socketRef = useRef<LiveResultsHandle | null>(null);

  const cyclesQuery = useQuery({
    queryKey: ['live-results', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  const effectiveCycleId = useMemo(() => {
    if (selectedCycleId) return selectedCycleId;
    if (!cyclesQuery.data) return null;
    const active = cyclesQuery.data.find((c) => c.status === 'ACTIVE');
    const closed = cyclesQuery.data.find((c) => c.status === 'CLOSED');
    return (active ?? closed ?? cyclesQuery.data[0])?.id ?? null;
  }, [selectedCycleId, cyclesQuery.data]);

  const officesQuery = useQuery({
    queryKey: ['live-results', 'offices', effectiveCycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: effectiveCycleId! }),
    enabled: !!effectiveCycleId,
    staleTime: 60_000,
  });

  const effectiveOfficeId = useMemo(() => {
    if (selectedOfficeId) return selectedOfficeId;
    return officesQuery.data?.[0]?.id ?? null;
  }, [selectedOfficeId, officesQuery.data]);

  const snapshotQuery = useQuery({
    queryKey: ['live-results', 'snapshot', effectiveCycleId, effectiveOfficeId],
    queryFn: () => liveResultsApi.snapshot(effectiveCycleId!, effectiveOfficeId!),
    enabled: !!effectiveCycleId && !!effectiveOfficeId,
    staleTime: 5_000,
  });

  useEffect(() => {
    setMessages([]);
  }, [effectiveCycleId, effectiveOfficeId]);

  useEffect(() => {
    if (!effectiveCycleId || !effectiveOfficeId) return;
    socketRef.current?.close();
    const handle = connectLiveResults(
      effectiveCycleId,
      effectiveOfficeId,
      (msg) => {
        setMessages((prev) => {
          const filtered = prev.filter((m) => m.candidateId !== msg.candidateId);
          return [...filtered, msg].slice(-50);
        });
      },
      setConnStatus,
    );
    socketRef.current = handle;
    return () => handle.close();
  }, [effectiveCycleId, effectiveOfficeId]);

  // ---- Guards — each renders a full, well-formed page ----

  if (cyclesQuery.isPending) {
    return (
      <PageShell busy ariaLabel="Loading live results">
        <div
          style={{
            height: 32,
            width: 220,
            background: colors.surface,
            borderRadius: radius.sm,
          }}
        />
        <div
          style={{
            height: 200,
            background: colors.surface,
            borderRadius: radius.md,
            marginTop: spacing[4],
          }}
        />
      </PageShell>
    );
  }

  if (cyclesQuery.isError) {
    const norm = normalizeApiError(cyclesQuery.error);
    return (
      <PageShell>
        <div
          role="alert"
          style={{
            background: colors.dangerSubtle,
            color: colors.danger,
            padding: spacing[3],
            borderRadius: radius.md,
            marginTop: spacing[2],
          }}
        >
          {norm.message}
        </div>
        <div style={{ marginTop: spacing[3] }}>
          <Button onClick={() => cyclesQuery.refetch()}>Try again</Button>
        </div>
      </PageShell>
    );
  }

  if (!effectiveCycleId) {
    return (
      <PageShell>
        <p style={{ color: colors.textMuted, marginTop: spacing[2] }}>
          No elections have been created yet.
        </p>
        <div style={{ marginTop: spacing[4] }}>
          <Disclaimer compact />
        </div>
      </PageShell>
    );
  }

  if (!effectiveOfficeId) {
    return (
      <PageShell>
        <p style={{ color: colors.textMuted, marginTop: spacing[2] }}>
          This election has no offices yet. Results will appear once offices
          and candidates are added.
        </p>
        <div style={{ marginTop: spacing[4] }}>
          <Disclaimer compact />
        </div>
      </PageShell>
    );
  }

  // ---- Populated ----

  const cycle = cyclesQuery.data.find((c) => c.id === effectiveCycleId)!;
  const office = officesQuery.data?.find((o) => o.id === effectiveOfficeId);
  const snapshot = snapshotQuery.data;
  const chartData =
    messages.length > 0 ? messages : snapshot ? [{ ...snapshot }] : [];
  const lastUpdated = chartData.reduce<string | null>(
    (latest, m) => (!latest || m.updatedAt > latest ? m.updatedAt : latest),
    null,
  );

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
          Public · No login required
        </p>
        <h1 style={h1Style}>Live results</h1>
        <p
          style={{
            color: colors.textMuted,
            fontSize: typography.size.sm,
            marginTop: spacing[1],
          }}
        >
          {cycle.year} election · {cycle.status}
          {office ? ` · ${officeTitle(office)} — ${office.jurisdictionValue}` : ''}
        </p>
      </header>

      <div style={{ marginBottom: spacing[4] }}>
        <Disclaimer />
      </div>

      <div
        style={{
          display: 'flex',
          gap: spacing[3],
          flexWrap: 'wrap',
          marginBottom: spacing[4],
        }}
      >
        <Selector
          label="Election"
          value={effectiveCycleId}
          options={cyclesQuery.data.map((c) => ({
            id: c.id,
            label: `${c.year} (${c.status})`,
          }))}
          onChange={(id) => {
            setSelectedCycleId(id);
            setSelectedOfficeId(null);
          }}
        />
        {officesQuery.data && officesQuery.data.length > 0 && (
          <Selector
            label="Office"
            value={effectiveOfficeId}
            options={officesQuery.data.map((o) => ({
              id: o.id,
              label: `${officeTitle(o)} — ${o.jurisdictionValue}`,
            }))}
            onChange={setSelectedOfficeId}
          />
        )}
      </div>

      <ConnectionBanner status={connStatus} lastUpdated={lastUpdated} />

      {chartData.length === 0 ? (
        <div
          style={{
            padding: spacing[6],
            textAlign: 'center',
            color: colors.textMuted,
            border: `1px solid ${colors.border}`,
            borderRadius: radius.md,
            marginTop: spacing[3],
          }}
        >
          No results yet. Counts appear here as votes are tallied.
        </div>
      ) : (
        <div
          style={{
            display: 'flex',
            flexDirection: 'column',
            gap: spacing[2],
            marginTop: spacing[3],
          }}
        >
          {chartData
            .slice()
            .sort((a, b) => b.newCount - a.newCount)
            .map((m) => {
              const max = Math.max(...chartData.map((x) => x.newCount), 1);
              const pct = (m.newCount / max) * 100;
              return (
                <div key={m.candidateId}>
                  <div
                    style={{
                      display: 'flex',
                      justifyContent: 'space-between',
                      fontSize: typography.size.sm,
                      marginBottom: 4,
                    }}
                  >
                    <span
                      style={{
                        fontFamily: 'monospace',
                        color: colors.textMuted,
                        fontSize: typography.size.xs,
                      }}
                    >
                      Candidate {m.candidateId.slice(0, 8)}…
                    </span>
                    <span style={{ fontWeight: 600 }}>
                      {m.newCount.toLocaleString()}
                    </span>
                  </div>
                  <div
                    style={{
                      background: colors.surface,
                      height: 14,
                      borderRadius: radius.pill,
                      overflow: 'hidden',
                    }}
                  >
                    <motion.div
                      initial={{ width: 0 }}
                      animate={{ width: `${pct}%` }}
                      transition={{
                        duration: reduce ? 0 : 0.4,
                        ease: [0.22, 1, 0.36, 1],
                      }}
                      style={{
                        background: colors.primary,
                        height: '100%',
                        borderRadius: radius.pill,
                      }}
                    />
                  </div>
                </div>
              );
            })}
        </div>
      )}

      {snapshotQuery.isError && (
        <div
          role="alert"
          style={{
            marginTop: spacing[3],
            color: colors.danger,
            fontSize: typography.size.sm,
          }}
        >
          Snapshot failed: {normalizeApiError(snapshotQuery.error).message}
        </div>
      )}

      <p
        style={{
          marginTop: spacing[6],
          fontSize: typography.size.xs,
          color: colors.textMuted,
        }}
      >
        Aggregate counts only. Individual votes are never shown. Support:{' '}
        <a href={`mailto:${config.supportEmail}`} style={{ color: colors.primary }}>
          {config.supportEmail}
        </a>
        .
      </p>
    </motion.main>
  );
}

function Selector({
  label,
  value,
  options,
  onChange,
}: {
  label: string;
  value: string | null;
  options: { id: string; label: string }[];
  onChange: (id: string) => void;
}) {
  const inputId = `select-${label.replace(/\s+/g, '-').toLowerCase()}`;
  return (
    <div>
      <label
        htmlFor={inputId}
        style={{
          display: 'block',
          fontSize: typography.size.xs,
          color: colors.textMuted,
          marginBottom: 4,
        }}
      >
        {label}
      </label>
      <select
        id={inputId}
        value={value ?? ''}
        onChange={(e) => onChange(e.target.value)}
        style={{
          minHeight: 44,
          padding: `${spacing[2]}px ${spacing[3]}px`,
          borderRadius: radius.md,
          border: `1px solid ${colors.border}`,
          fontSize: typography.size.sm,
          background: colors.surfaceRaised,
          color: colors.text,
        }}
      >
        {options.map((o) => (
          <option key={o.id} value={o.id}>
            {o.label}
          </option>
        ))}
      </select>
    </div>
  );
}

function ConnectionBanner({
  status,
  lastUpdated,
}: {
  status: LiveConnectionStatus;
  lastUpdated: string | null;
}) {
  const style: React.CSSProperties = {
    padding: spacing[2],
    borderRadius: radius.sm,
    fontSize: typography.size.sm,
    marginTop: spacing[3],
    display: 'flex',
    justifyContent: 'space-between',
    flexWrap: 'wrap',
    gap: spacing[2],
  };
  if (status === 'connected') {
    return (
      <div style={{ ...style, background: colors.successSubtle, color: colors.success }}>
        <span>● Live — updating automatically</span>
        {lastUpdated && (
          <span>Last updated {new Date(lastUpdated).toLocaleTimeString()}</span>
        )}
      </div>
    );
  }
  if (status === 'reconnecting') {
    return (
      <div style={{ ...style, background: colors.warningSubtle, color: colors.warning }}>
        <span>◌ Reconnecting…</span>
        {lastUpdated && (
          <span>Showing data from {new Date(lastUpdated).toLocaleTimeString()}</span>
        )}
      </div>
    );
  }
  if (status === 'disconnected') {
    return (
      <div style={{ ...style, background: colors.dangerSubtle, color: colors.danger }}>
        <span>● Disconnected</span>
        {lastUpdated && (
          <span>Last updated {new Date(lastUpdated).toLocaleTimeString()}</span>
        )}
      </div>
    );
  }
  return (
    <div style={{ ...style, background: colors.surface, color: colors.textMuted }}>
      <span>Connecting…</span>
    </div>
  );
}

function PageShell({
  children,
  busy,
  ariaLabel,
  title = 'Live results',
}: {
  children: React.ReactNode;
  busy?: boolean;
  ariaLabel?: string;
  title?: string;
}) {
  return (
    <main aria-busy={busy || undefined} aria-label={ariaLabel} style={shellStyle}>
      <h1 style={h1Style}>{title}</h1>
      {children}
    </main>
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
  maxWidth: 960,
  margin: '0 auto',
  padding: spacing[6],
  fontFamily: typography.fontFamily.regular,
  color: colors.text,
};

const h1Style: React.CSSProperties = {
  margin: 0,
  fontSize: typography.size['2xl'],
};