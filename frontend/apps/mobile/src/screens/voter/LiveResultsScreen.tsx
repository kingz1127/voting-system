import React, { useEffect, useMemo, useState } from 'react';
import { RefreshControl, ScrollView, Text, View } from 'react-native';
import { liveApi } from '../../api/liveApi';
import type { OfficeOnBallot } from '../../api/types.hub';
import { Notice } from '../../components/AuthScaffold';
import { Icon } from '../../components/Icon';
import { LiveBadge, type BadgeMode } from '../../components/LiveBadge';
import { SectionError } from '../../components/SectionError';
import { Skeleton } from '../../components/Skeleton';
import { useBallotExtras } from '../../hooks/useBallotExtras';
import { useLiveResults } from '../../hooks/useLiveResults';
import type { useVoterHub } from '../../hooks/useVoterHub';
import { colors, radius } from '../../theme';
import { formatDate, formatDateTime, formatNumber, percent, titleCase } from '../../utils/format';
import { TurnoutTiles } from './home/TurnoutTiles';
import { OfficeTabs } from './ballot/OfficeTabs';
import { ResultRow } from './live/ResultRow';
import { officeMeta } from './officeMeta';

type Hub = ReturnType<typeof useVoterHub>;

function clock(d: Date | null): string {
  if (!d) return '--:--:--';
  const p = (n: number) => String(n).padStart(2, '0');
  return `${p(d.getHours())}:${p(d.getMinutes())}:${p(d.getSeconds())}`;
}

export function LiveResultsScreen({ hub, visible }: { hub: Hub; visible: boolean }) {
  const { profile, cycle, ballot, turnout } = hub;
  const cyc = cycle.data;
  const ballotOffices = ballot.data?.offices ?? [];

  // Contests: the voter's own; otherwise the national ones (e.g. not yet approved).
  const [fallback, setFallback] = useState<OfficeOnBallot[]>([]);
  const [fallbackFailed, setFallbackFailed] = useState(false);
  useEffect(() => {
    if (!cyc || ballotOffices.length > 0 || profile.status === 'loading') return;
    liveApi
      .offices(cyc.id, 'NATIONAL')
      .then((list) =>
        setFallback(list.map((o) => ({ officeId: o.id, officeType: o.type, jurisdictionValue: o.jurisdictionValue, hasVoted: false, candidates: [] }))),
      )
      .catch(() => setFallbackFailed(true));
  }, [cyc, ballotOffices.length, profile.status]);
  const offices = ballotOffices.length > 0 ? ballotOffices : fallback;

  const [activeId, setActiveId] = useState<string | null>(null);
  useEffect(() => {
    if (offices.length && (!activeId || !offices.some((o) => o.officeId === activeId))) setActiveId(offices[0].officeId);
  }, [offices, activeId]);
  const office = offices.find((o) => o.officeId === activeId) ?? null;

  const res = useLiveResults(cyc, office?.officeId ?? null, visible && !!office);
  const state = res.state;
  const showRows = state.kind === 'ready';
  const extras = useBallotExtras(visible && !!office && showRows, activeId);

  const rows = useMemo(() => {
    if (!office || state.kind !== 'ready') return [];
    const known = new Map<string, { name: string; partyId?: string }>();
    for (const c of office.candidates) known.set(c.candidateId, { name: c.name, partyId: c.partyId });
    for (const d of Object.values(extras.details[office.officeId] ?? {})) {
      if (!known.has(d.id)) known.set(d.id, { name: d.name, partyId: d.partyId });
    }
    const ids = new Set<string>([...known.keys(), ...Object.keys(state.counts)]);
    const list = [...ids].map((id) => ({
      id,
      name: known.get(id)?.name ?? `Candidate ${id.slice(0, 4)}`,
      partyAbbr: known.get(id)?.partyId ? extras.parties[known.get(id)!.partyId!]?.abbreviation : undefined,
      photoRef: extras.details[office.officeId]?.[id]?.photoRef ?? null,
      count: state.counts[id] ?? 0,
    }));
    list.sort((a, b) => b.count - a.count || a.name.localeCompare(b.name));
    return list;
  }, [office, state, extras.details, extras.parties]);

  const total = rows.reduce((s, r) => s + r.count, 0);
  const meta = office ? officeMeta(office.officeType) : null;

  const wrap = (node: React.ReactNode) => <ScrollView contentContainerStyle={{ padding: 16, gap: 14 }}>{node}</ScrollView>;

  if (cycle.status === 'loading' && !cyc) return wrap(<Skeleton height={140} radius={16} />);
  if (cycle.status === 'error') return wrap(<SectionError message={cycle.error ?? 'Could not load the election.'} onRetry={hub.retry} />);
  if (!cyc) return wrap(<Notice icon="event_busy">No election has been scheduled yet.</Notice>);

  // ---- states that need no contest list ----
  let badge: BadgeMode = 'final';
  let banner: React.ReactNode = null;
  if (state.kind === 'hidden') {
    badge = 'hidden';
    banner = (
      <Notice icon="visibility_off">
        {`Results are published when voting closes${cyc.status === 'ACTIVE' ? ` (${formatDateTime(cyc.endDateTime)})` : ` and voting opens ${formatDateTime(cyc.startDateTime)}`}. Counts stay hidden until then so they cannot sway voters.`}
      </Notice>
    );
  } else if (state.kind === 'withdrawn') {
    badge = 'withdrawn';
    banner = (
      <View accessibilityRole="alert" style={{ padding: 16, gap: 8, borderRadius: radius.xl, backgroundColor: colors.dangerSubtle }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <Icon name="gpp_bad" size={22} color={colors.danger} />
          <Text style={{ color: colors.danger, fontSize: 16, fontWeight: '800' }}>Election force-closed</Text>
        </View>
        <Text style={{ color: colors.text, fontSize: 14, lineHeight: 20 }}>
          {`A Super Admin closed this election early${state.reason ? `: "${state.reason}"` : ''}. All votes, results and candidates were withdrawn. Disregard any result you may have seen.`}
        </Text>
      </View>
    );
  } else if (state.kind === 'expired') {
    badge = 'expired';
    banner = <Notice icon="history">{`The public results window ended on ${formatDate(state.endedAt.toISOString())}. Results are shown for 7 days after an election closes.`}</Notice>;
  }

  if (state.kind === 'hidden' || state.kind === 'withdrawn' || state.kind === 'expired') {
    return (
      <ScrollView contentContainerStyle={{ padding: 16, gap: 14, paddingBottom: 32 }}>
        <LiveBadge mode={badge} />
        {banner}
        {state.kind === 'hidden' && turnout.data && (
          <View style={{ gap: 10 }}>
            <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700' }}>Turnout in your area</Text>
            <TurnoutTiles stats={turnout.data} />
          </View>
        )}
      </ScrollView>
    );
  }

  if (offices.length === 0) {
    if (fallbackFailed) return wrap(<SectionError message="Could not load the contests." onRetry={hub.retry} />);
    return wrap(
      ballot.status === 'loading' || profile.status === 'loading'
        ? <><Skeleton height={44} radius={22} /><Skeleton height={110} radius={16} /></>
        : <Notice icon="info">No contests are available for this election yet.</Notice>,
    );
  }

  const mode: BadgeMode = state.kind === 'error' ? 'offline' : state.kind === 'finalising' ? 'finalising' : res.socketUp ? 'live' : 'final';

  return (
    <View style={{ flex: 1 }}>
      <View style={{ paddingTop: 14, gap: 12 }}>
        <View style={{ paddingHorizontal: 16, gap: 8 }}>
          <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
            <LiveBadge mode={mode} />
            <Text style={{ color: colors.textMuted, fontSize: 12, fontVariant: ['tabular-nums'] }}>
              Updated {clock(state.kind === 'ready' ? state.updatedAt : null)}
            </Text>
          </View>
          {meta && office && (
            <View style={{ gap: 2 }}>
              <Text style={{ color: colors.text, fontSize: 22, fontWeight: '700' }}>{meta.label} Results</Text>
              <View style={{ flexDirection: 'row', alignItems: 'center', gap: 6 }}>
                <Icon name="how_to_vote" size={15} color={colors.tertiary} />
                <Text style={{ color: colors.textMuted, fontSize: 13 }}>
                  <Text style={{ color: colors.text, fontWeight: '700', fontVariant: ['tabular-nums'] }}>{formatNumber(total)}</Text> votes counted · {titleCase(office.jurisdictionValue)}
                </Text>
              </View>
            </View>
          )}
        </View>
        <OfficeTabs offices={offices} votedIds={new Set()} activeId={activeId} onChange={setActiveId} />
      </View>

      <ScrollView
        showsVerticalScrollIndicator={false}
        contentContainerStyle={{ padding: 16, gap: 12, paddingBottom: 32 }}
        refreshControl={<RefreshControl refreshing={res.refreshing} onRefresh={res.refresh} tintColor={colors.primary} colors={[colors.primary]} progressBackgroundColor={colors.surfaceHigh} />}
      >
        <Notice icon="lock_clock">
          {`Voting closed ${formatDateTime(cyc.closedAt ?? cyc.endDateTime)}. These results stay available for 7 days.`}
        </Notice>

        {state.kind === 'loading' && (
          <>
            <Skeleton height={96} radius={16} />
            <Skeleton height={96} radius={16} />
            <Skeleton height={96} radius={16} />
          </>
        )}
        {state.kind === 'finalising' && <Notice icon="hourglass_top">Final counts are being published. This page updates by itself.</Notice>}
        {state.kind === 'unavailable' && <Notice icon="info">No results are available for this contest.</Notice>}
        {state.kind === 'error' && <SectionError message={state.message} onRetry={res.refresh} />}

        {rows.map((r, i) => (
          <ResultRow
            key={r.id}
            rank={i + 1}
            name={r.name}
            partyAbbr={r.partyAbbr}
            photoRef={r.photoRef}
            count={r.count}
            share={percent(r.count, total)}
            leading={i === 0 && total > 0}
          />
        ))}

        {turnout.data && (
          <View style={{ gap: 10, marginTop: 6 }}>
            <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700' }}>Turnout in your area</Text>
            <TurnoutTiles stats={turnout.data} />
          </View>
        )}

        <Text style={{ color: colors.textDisabled, fontSize: 11, textAlign: 'center', marginTop: 6 }}>Demo results, not official.</Text>
      </ScrollView>
    </View>
  );
}
