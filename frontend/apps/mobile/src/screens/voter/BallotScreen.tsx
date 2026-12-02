// import React, { useEffect, useMemo, useState } from 'react';
// import { Linking, ScrollView, Text, View } from 'react-native';
// import { ballotVoteApi } from '../../api/ballotVoteApi';
// import { normalizeApiError } from '../../api/client';
// import { ActionButton } from '../../components/ActionButton';
// import { Notice } from '../../components/AuthScaffold';
// import { GeoConsentSheet } from '../../components/GeoConsentSheet';
// import { HoldToCastButton } from '../../components/HoldToCastButton';
// import { Icon } from '../../components/Icon';
// import { SectionError } from '../../components/SectionError';
// import { Skeleton } from '../../components/Skeleton';
// import { useBallotExtras } from '../../hooks/useBallotExtras';
// import { GeoError, useGeoPass } from '../../hooks/useGeoPass';
// import type { useVoterHub } from '../../hooks/useVoterHub';
// import { receiptStore, type StoredReceipt } from '../../services/secureStorage';
// import { colors } from '../../theme';
// import { uuidV4 } from '../../utils/assets';
// import { formatDateTime, titleCase } from '../../utils/format';
// import { CandidateCard } from './ballot/CandidateCard';
// import { OfficeTabs } from './ballot/OfficeTabs';
// import { ReceiptSheet } from './ballot/ReceiptSheet';
// import { officeMeta } from './officeMeta';
//
// type Hub = ReturnType<typeof useVoterHub>;
//
// export function BallotScreen({ hub, onVoteCast }: { hub: Hub; onVoteCast: () => void }) {
//   const { profile, cycle, ballot } = hub;
//   const me = profile.data;
//   const cyc = cycle.data;
//   const approved = me?.verificationStatus === 'APPROVED';
//   const active = approved && cyc?.status === 'ACTIVE';
//   const offices = ballot.data?.offices ?? [];
//
//   const [activeId, setActiveId] = useState<string | null>(null);
//   const [selection, setSelection] = useState<Record<string, string>>({});
//   const [votedLocal, setVotedLocal] = useState<Set<string>>(new Set());
//   const [receipts, setReceipts] = useState<StoredReceipt[]>([]);
//   const [sheet, setSheet] = useState<{ receipt: StoredReceipt; justCast: boolean } | null>(null);
//   const [casting, setCasting] = useState(false);
//   const [castError, setCastError] = useState<string | null>(null);
//   const [uncertain, setUncertain] = useState(false);
//   // Location check (server-enforced): a short-lived pass is required to cast.
//   const geo = useGeoPass();
//   const [geoBlock, setGeoBlock] = useState<{ settings: boolean } | null>(null);
//
//   const votedIds = useMemo(
//     () => new Set<string>([...offices.filter((o) => o.hasVoted).map((o) => o.officeId), ...votedLocal]),
//     [offices, votedLocal],
//   );
//   const office = offices.find((o) => o.officeId === activeId) ?? null;
//   const officeVoted = !!office && votedIds.has(office.officeId);
//   const extras = useBallotExtras(active && offices.length > 0, activeId);
//
//   // Pick the first contest that still needs a vote.
//   useEffect(() => {
//     if (offices.length === 0) return;
//     if (!activeId || !offices.some((o) => o.officeId === activeId)) {
//       setActiveId((offices.find((o) => !votedIds.has(o.officeId)) ?? offices[0]).officeId);
//     }
//     // eslint-disable-next-line react-hooks/exhaustive-deps
//   }, [offices]);
//
//   // Stored receipts for this voter + cycle.
//   useEffect(() => {
//     if (!me || !cyc) return;
//     receiptStore.list(me.id, cyc.id).then(setReceipts).catch(() => undefined);
//   }, [me, cyc]);
//
//   // An uncertain cast resolves itself once the server says hasVoted.
//   useEffect(() => {
//     if (uncertain && activeId && votedIds.has(activeId)) {
//       setUncertain(false);
//       setCastError(null);
//     }
//   }, [uncertain, activeId, votedIds]);
//
//   const nextOffice = (excludingId: string | null, extraVoted?: string) =>
//     offices.find((o) => o.officeId !== excludingId && o.officeId !== extraVoted && !votedIds.has(o.officeId)) ?? null;
//
//   const selectedId = office ? selection[office.officeId] : undefined;
//   const selectedCandidate = office?.candidates.find((c) => c.candidateId === selectedId);
//   const selectedParty = selectedCandidate ? extras.parties[selectedCandidate.partyId] : undefined;
//   const receiptFor = (officeId: string) => receipts.find((r) => r.officeId === officeId) ?? null;
//
//   async function cast() {
//     if (!cyc || !office || !selectedId || casting) return;
//     const officeId = office.officeId;
//     setCasting(true);
//     setCastError(null);
//     setGeoBlock(null);
//     try {
//       // 1) prove where you are (null when the server does not enforce location checks)
//       let pass: string | null = null;
//       try {
//         pass = await geo.ensurePass(cyc.id);
//       } catch (ge) {
//         if (ge instanceof GeoError) {
//           setCastError(ge.message);
//           setGeoBlock({ settings: ge.canOpenSettings });
//           return;
//         }
//         throw ge;
//       }
//       // 2) cast
//       const res = await ballotVoteApi.castVote(
//         {
//           electionCycleId: cyc.id,
//           officeId,
//           candidateId: selectedId,
//           clientIdempotencyKey: uuidV4(),
//         },
//         pass,
//       );
//       const rec: StoredReceipt = {
//         electionCycleId: cyc.id,
//         officeId,
//         officeType: office.officeType,
//         jurisdictionValue: office.jurisdictionValue,
//         ballotToken: res.ballotToken,
//         castAt: res.castAt,
//       };
//       if (me) await receiptStore.add(me.id, rec).catch(() => undefined);
//       setReceipts((r) => [...r.filter((x) => x.officeId !== officeId), rec]);
//       setVotedLocal((v) => new Set(v).add(officeId));
//       setSelection((s) => {
//         const n = { ...s };
//         delete n[officeId];
//         return n;
//       });
//       setSheet({ receipt: rec, justCast: true });
//       onVoteCast();
//     } catch (err) {
//       const n = normalizeApiError(err);
//       if (n.status === 403 && n.fieldErrors?.code?.startsWith('GEO_PASS')) {
//         geo.clearPass();
//         setCastError('Your location check expired. Hold to cast again and we will re-check your location.');
//       } else if (n.status === 409) {
//         setVotedLocal((v) => new Set(v).add(officeId));
//         setCastError('You have already voted in this contest.');
//         onVoteCast();
//       } else if (n.status === 0) {
//         // The request may have reached the server. Never re-send blindly.
//         setUncertain(true);
//         setCastError("We could not confirm your vote. Do not vote again yet. Tap Check status to see if it was recorded.");
//       } else {
//         setCastError(n.message);
//       }
//     } finally {
//       setCasting(false);
//     }
//   }
//
//   // ---------- gating states ----------
//   const wrap = (node: React.ReactNode) => (
//     <ScrollView contentContainerStyle={{ padding: 16, gap: 14 }}>{node}</ScrollView>
//   );
//
//   if (profile.status === 'loading' && !me) return wrap(<Skeleton height={120} radius={16} />);
//   if (profile.status === 'error') return wrap(<SectionError message={profile.error ?? 'Could not load your profile.'} onRetry={hub.retry} />);
//   if (!approved) {
//     return wrap(
//       <Notice icon="hourglass_top">
//         {me?.verificationStatus === 'REJECTED'
//           ? 'Your voter application was not approved, so you cannot vote.'
//           : 'Your application is still under review. Your ballot unlocks once you are approved.'}
//       </Notice>,
//     );
//   }
//   if (cycle.status === 'loading' && !cyc) return wrap(<Skeleton height={120} radius={16} />);
//   if (cycle.status === 'error') return wrap(<SectionError message={cycle.error ?? 'Could not load the election.'} onRetry={hub.retry} />);
//   if (!cyc) return wrap(<Notice icon="event_busy">No election has been scheduled yet.</Notice>);
//   if (cyc.status === 'SCHEDULED') return wrap(<Notice icon="schedule">{`Voting opens ${formatDateTime(cyc.startDateTime)}.`}</Notice>);
//   if (cyc.status === 'CLOSED') {
//     return wrap(
//       cyc.closureKind === 'FORCED' ? (
//         <Notice icon="gpp_bad" tone="danger">
//           {`This election was force-closed by a Super Admin${cyc.closeReason ? `: ${cyc.closeReason}` : ''}. All candidates and votes were withdrawn.`}
//         </Notice>
//       ) : (
//         <Notice icon="lock_clock">{`Voting closed ${formatDateTime(cyc.closedAt ?? cyc.endDateTime)}. You can no longer cast a ballot.`}</Notice>
//       ),
//     );
//   }
//   if (ballot.status === 'error') return wrap(<SectionError message={ballot.error ?? 'Could not load your ballot.'} onRetry={hub.retry} />);
//   if (offices.length === 0) {
//     return ballot.status === 'loading'
//       ? wrap(<><Skeleton height={56} radius={14} /><Skeleton height={110} radius={16} /><Skeleton height={110} radius={16} /></>)
//       : wrap(<Notice icon="info">No contests are assigned to your area for this election yet.</Notice>);
//   }
//
//   // ---------- ballot ----------
//   const meta = office ? officeMeta(office.officeType) : null;
//   const next = nextOffice(activeId);
//
//   return (
//     <View style={{ flex: 1 }}>
//       <View style={{ paddingTop: 14, gap: 12 }}>
//         <View style={{ paddingHorizontal: 16, flexDirection: 'row', justifyContent: 'space-between', alignItems: 'baseline' }}>
//           <Text style={{ color: colors.text, fontSize: 22, fontWeight: '700' }}>Official Ballot</Text>
//           <Text style={{ color: colors.textMuted, fontSize: 12, fontWeight: '600' }}>{cyc.year} · {votedIds.size} of {offices.length} voted</Text>
//         </View>
//         <OfficeTabs offices={offices} votedIds={votedIds} activeId={activeId} onChange={(id) => { setActiveId(id); setCastError(null); }} />
//       </View>
//
//       <ScrollView contentContainerStyle={{ padding: 16, gap: 12, paddingBottom: 24 }} showsVerticalScrollIndicator={false}>
//         {office && meta && (
//           <>
//             <View style={{ gap: 2 }}>
//               <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700' }}>{meta.label}</Text>
//               <Text style={{ color: colors.textMuted, fontSize: 13 }}>{titleCase(office.jurisdictionValue)}</Text>
//             </View>
//             <Notice icon="enhanced_encryption">
//               {officeVoted
//                 ? 'You have voted in this contest. Votes cannot be changed.'
//                 : 'Select exactly 1 candidate. Your choice is encrypted and not linked to your identity.'}
//             </Notice>
//             {extras.partiesFailed && <Notice icon="info">Party details could not be loaded. You can still vote.</Notice>}
//             {!!castError && <Notice icon="info" tone="danger">{castError}</Notice>}
//             {geoBlock?.settings && <ActionButton tone="ghost" label="Open settings" icon="settings" onPress={() => Linking.openSettings()} />}
//
//             {office.candidates.length === 0 ? (
//               <Notice icon="info">No approved candidates for this contest yet.</Notice>
//             ) : (
//               <View accessibilityRole="radiogroup" style={{ gap: 10 }}>
//                 {office.candidates.map((c) => (
//                   <CandidateCard
//                     key={c.candidateId}
//                     candidate={c}
//                     party={extras.parties[c.partyId]}
//                     detail={extras.details[office.officeId]?.[c.candidateId]}
//                     selected={selectedId === c.candidateId}
//                     locked={officeVoted || casting}
//                     onSelect={() => setSelection((s) => ({ ...s, [office.officeId]: c.candidateId }))}
//                   />
//                 ))}
//               </View>
//             )}
//           </>
//         )}
//       </ScrollView>
//
//       {/* Cast bar */}
//       {office && (
//         <View style={{ padding: 16, paddingTop: 12, gap: 10, backgroundColor: 'rgba(13,21,19,0.96)', borderTopWidth: 1, borderTopColor: colors.border }}>
//           {officeVoted ? (
//             <>
//               <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
//                 <Icon name="check_circle" size={20} color={colors.primary} />
//                 <Text style={{ color: colors.text, fontSize: 14, fontWeight: '700' }}>Vote recorded for this contest</Text>
//               </View>
//               <View style={{ flexDirection: 'row', gap: 10 }}>
//                 {receiptFor(office.officeId) && (
//                   <View style={{ flex: 1 }}>
//                     <ActionButton tone="ghost" label="Receipt" icon="receipt_long" onPress={() => setSheet({ receipt: receiptFor(office.officeId)!, justCast: false })} />
//                   </View>
//                 )}
//                 {next && (
//                   <View style={{ flex: 1 }}>
//                     <ActionButton label="Next contest" trailingIcon="arrow_forward" onPress={() => setActiveId(next.officeId)} />
//                   </View>
//                 )}
//               </View>
//             </>
//           ) : uncertain ? (
//             <ActionButton label="Check status" icon="refresh" loading={ballot.status === 'loading'} onPress={hub.retry} />
//           ) : (
//             <>
//               <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
//                 <Icon name="how_to_vote" size={20} color={colors.secondary} />
//                 <View style={{ flex: 1 }}>
//                   <Text style={{ color: colors.textMuted, fontSize: 10, fontWeight: '700', letterSpacing: 1 }}>YOUR CHOICE</Text>
//                   <Text numberOfLines={1} style={{ color: selectedCandidate ? colors.text : colors.textDisabled, fontSize: 14, fontWeight: '700' }}>
//                     {selectedCandidate ? `${selectedCandidate.name}${selectedParty ? ` (${selectedParty.abbreviation})` : ''}` : 'Select a candidate above'}
//                   </Text>
//                 </View>
//               </View>
//               {geo.step !== 'idle' && (
//                 <Text accessibilityLiveRegion="polite" style={{ color: colors.secondary, fontSize: 12, fontWeight: '700', textAlign: 'center' }}>
//                   {geo.step === 'locating' ? 'Getting your location…' : 'Verifying your location…'}
//                 </Text>
//               )}
//               {geo.step === 'idle' && !casting && !!geo.level && geo.level !== 'OFF' && (
//                 <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'center', gap: 4 }}>
//                   <Icon name="verified_user" size={13} color={colors.primary} />
//                   <Text style={{ color: colors.primary, fontSize: 11, fontWeight: '700' }}>{`Location verified · ${geo.level} level`}</Text>
//                 </View>
//               )}
//               <HoldToCastButton disabled={!selectedCandidate} loading={casting} onComplete={cast} />
//             </>
//           )}
//         </View>
//       )}
//
//       <GeoConsentSheet visible={geo.consentOpen} onAnswer={geo.answerConsent} />
//
//       <ReceiptSheet
//         receipt={sheet?.receipt ?? null}
//         justCast={sheet?.justCast ?? false}
//         nextLabel={sheet?.justCast && nextOffice(null, sheet.receipt.officeId) ? `Next: ${officeMeta(nextOffice(null, sheet.receipt.officeId)!.officeType).short}` : undefined}
//         onNext={() => {
//           const n = sheet ? nextOffice(null, sheet.receipt.officeId) : null;
//           if (n) setActiveId(n.officeId);
//           setSheet(null);
//         }}
//         onClose={() => setSheet(null)}
//       />
//     </View>
//   );
// }



import React, { useMemo } from 'react';
import { ScrollView, Text, View } from 'react-native';
import { useQuery } from '@tanstack/react-query';
import { electionApi } from '../../api/electionApi';
import { ballotApi } from '../../api/ballotApi';
import { SectionError } from '../../components/SectionError';
import { Skeleton } from '../../components/Skeleton';
import { Notice } from '../../components/AuthScaffold';
import { colors } from '../../theme';
import { titleCase } from '../../utils/format';

type Props = {
  navigation: { navigate: (name: string, params?: unknown) => void };
  route: { key: string; name: 'Ballot'; params?: undefined };
};

export function BallotScreen({ navigation }: Props) {
  const cyclesQuery = useQuery({
    queryKey: ['voter', 'cycles'],
    queryFn: () => electionApi.listCycles(),
  });

  const activeCycle = useMemo(
    () => (cyclesQuery.data ?? []).find((c) => c.status === 'ACTIVE') ?? null,
    [cyclesQuery.data],
  );

  const ballotQuery = useQuery({
    queryKey: ['voter', 'ballot', activeCycle?.id],
    queryFn: () => ballotApi.myBallot(activeCycle!.id),
    enabled: !!activeCycle,
  });

  const wrap = (node: React.ReactNode) => (
    <ScrollView contentContainerStyle={{ padding: 16, gap: 14 }}>{node}</ScrollView>
  );

  if (cyclesQuery.isPending) {
    return wrap(<Skeleton height={120} radius={16} />);
  }
  if (cyclesQuery.isError) {
    return wrap(<SectionError message="Could not load the election." onRetry={() => cyclesQuery.refetch()} />);
  }
  if (!activeCycle) {
    return wrap(<Notice icon="event_busy">No active election is currently open.</Notice>);
  }

  if (ballotQuery.isPending) {
    return wrap(
      <>
        <Skeleton height={56} radius={14} />
        <Skeleton height={110} radius={16} />
        <Skeleton height={110} radius={16} />
      </>,
    );
  }
  if (ballotQuery.isError) {
    return wrap(<SectionError message="Could not load your ballot." onRetry={() => ballotQuery.refetch()} />);
  }

  const offices = ballotQuery.data?.offices ?? [];

  if (offices.length === 0) {
    return wrap(<Notice icon="info">No contests are assigned to your area for this election yet.</Notice>);
  }

  return (
    <ScrollView contentContainerStyle={{ padding: 16, gap: 14 }}>
      <View style={{ gap: 2 }}>
        <Text style={{ color: colors.text, fontSize: 22, fontWeight: '700' }}>Official Ballot</Text>
        <Text style={{ color: colors.textMuted, fontSize: 13 }}>{activeCycle.year}</Text>
      </View>

      {offices.map((office) => (
        <View key={office.officeId} style={{ gap: 8, padding: 14, borderRadius: 14, backgroundColor: colors.surfaceHigh }}>
          <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'baseline' }}>
            <Text style={{ color: colors.text, fontSize: 16, fontWeight: '700' }}>
              {`${titleCase(office.officeType)} — ${titleCase(office.jurisdictionValue)}`}
            </Text>
            {office.hasVoted && (
              <Text style={{ color: colors.primary, fontSize: 12, fontWeight: '700' }}>✓ Voted</Text>
            )}
          </View>

          {office.hasVoted && (
            <Text style={{ color: colors.textMuted, fontSize: 12 }}>
              Your vote for this contest has been recorded.
            </Text>
          )}

          {office.candidates.length === 0 ? (
            <Notice icon="info">No approved candidates yet for this contest.</Notice>
          ) : (
            office.candidates.map((c) => (
              <View
                key={c.candidateId}
                style={{ padding: 10, borderRadius: 10, backgroundColor: colors.surface, flexDirection: 'row', justifyContent: 'space-between' }}
              >
                <Text style={{ color: colors.text, fontSize: 14, fontWeight: '600' }}>{c.name}</Text>
              </View>
            ))
          )}
        </View>
      ))}

      <View style={{ height: 8 }} />
      {/* navigation is accepted for signature compatibility; the simplified
          screen does not navigate itself yet. */}
      {void navigation}
    </ScrollView>
  );
}