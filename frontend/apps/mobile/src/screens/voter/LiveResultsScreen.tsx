// import React, { useEffect, useMemo, useRef, useState } from 'react';
// import {
//   ActivityIndicator,
//   ScrollView,
//   Text,
//   View,
// } from 'react-native';
// import { useQuery } from '@tanstack/react-query';
// import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
// import type {
//   LiveConnectionStatus,
//   LiveResultsMessage,
// } from '@nv/shared';
// import { electionApi } from '../../api/electionApi';
// import { liveResultsApi } from '../../api/liveResultsApi';
// import { connectLiveResults, type LiveResultsHandle } from '../../api/liveResultsSocket';
// import { normalizeApiError } from '../../api/client';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';

// export function LiveResultsScreen() {
//   const reduce = useReducedMotion();
//   const [messages, setMessages] = useState<LiveResultsMessage[]>([]);
//   const [status, setStatus] = useState<LiveConnectionStatus>('connecting');
//   const socketRef = useRef<LiveResultsHandle | null>(null);

//   const cyclesQuery = useQuery({
//     queryKey: ['live-results', 'cycles'],
//     queryFn: () => electionApi.listCycles(),
//     staleTime: 60_000,
//   });

//   const cycleId = useMemo(() => {
//     if (!cyclesQuery.data) return null;
//     return (
//       cyclesQuery.data.find((c) => c.status === 'ACTIVE') ??
//       cyclesQuery.data.find((c) => c.status === 'CLOSED') ??
//       cyclesQuery.data[0]
//     )?.id ?? null;
//   }, [cyclesQuery.data]);

//   const officesQuery = useQuery({
//     queryKey: ['live-results', 'offices', cycleId],
//     queryFn: () => electionApi.listOffices({ electionCycleId: cycleId! }),
//     enabled: !!cycleId,
//     staleTime: 60_000,
//   });

//   const officeId = officesQuery.data?.[0]?.id ?? null;

//   const snapshotQuery = useQuery({
//     queryKey: ['live-results', 'snapshot', cycleId, officeId],
//     queryFn: () => liveResultsApi.snapshot(cycleId!, officeId!),
//     enabled: !!cycleId && !!officeId,
//     staleTime: 5_000,
//   });

//   useEffect(() => {
//     if (!cycleId || !officeId) return;
//     setMessages([]);
//     socketRef.current?.close();
//     const handle = connectLiveResults(
//       cycleId,
//       officeId,
//       (msg) => {
//         setMessages((prev) => {
//           const filtered = prev.filter((m) => m.candidateId !== msg.candidateId);
//           return [...filtered, msg].slice(-50);
//         });
//       },
//       setStatus,
//     );
//     socketRef.current = handle;
//     return () => handle.close();
//   }, [cycleId, officeId]);

//   if (cyclesQuery.isPending) {
//     return (
//       <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.background }}>
//         <ActivityIndicator color={colors.primary} />
//       </View>
//     );
//   }

//   if (!cycleId) {
//     return (
//       <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           Live results
//         </Text>
//         <Text style={{ color: colors.textMuted }}>
//           No elections yet.
//         </Text>
//       </View>
//     );
//   }

//   if (!officeId) {
//     return (
//       <View style={{ flex: 1, padding: spacing[6], gap: spacing[3], backgroundColor: colors.background }}>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
//           Live results
//         </Text>
//         <Text style={{ color: colors.textMuted }}>
//           This election has no offices yet.
//         </Text>
//       </View>
//     );
//   }

//   const chartData = messages.length > 0
//     ? messages
//     : snapshotQuery.data
//     ? [snapshotQuery.data]
//     : [];
//   const lastUpdated = chartData.reduce<string | null>(
//     (latest, m) => (!latest || m.updatedAt > latest ? m.updatedAt : latest),
//     null,
//   );

//   return (
//     <Animated.View
//       entering={reduce ? undefined : FadeIn.duration(250)}
//       style={{ flex: 1, backgroundColor: colors.background }}
//     >
//       <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[3] }}>
//         <View>
//           <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//             Public · Aggregate only
//           </Text>
//           <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
//             Live results
//           </Text>
//         </View>

//         <Disclaimer compact />

//         <StatusBanner status={status} lastUpdated={lastUpdated} />

//         {chartData.length === 0 ? (
//           <View style={{ padding: spacing[6], alignItems: 'center', borderWidth: 1, borderColor: colors.border, borderRadius: radius.md }}>
//             <Text style={{ color: colors.textMuted }}>No results yet.</Text>
//           </View>
//         ) : (
//           chartData
//             .slice()
//             .sort((a, b) => b.newCount - a.newCount)
//             .map((m) => {
//               const max = Math.max(...chartData.map((x) => x.newCount), 1);
//               const pct = (m.newCount / max) * 100;
//               return (
//                 <View key={m.candidateId}>
//                   <View style={{ flexDirection: 'row', justifyContent: 'space-between', marginBottom: 4 }}>
//                     <Text style={{ fontFamily: 'monospace', fontSize: typography.size.xs, color: colors.textMuted }}>
//                       Candidate {m.candidateId.slice(0, 8)}…
//                     </Text>
//                     <Text style={{ fontWeight: '700', color: colors.text }}>{m.newCount.toLocaleString()}</Text>
//                   </View>
//                   <View style={{ height: 12, backgroundColor: colors.surface, borderRadius: radius.pill, overflow: 'hidden' }}>
//                     <View style={{ width: `${pct}%`, height: '100%', backgroundColor: colors.primary }} />
//                   </View>
//                 </View>
//               );
//             })
//         )}

//         {snapshotQuery.isError && (
//           <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
//             Snapshot failed: {normalizeApiError(snapshotQuery.error).message}
//           </Text>
//         )}

//         <Text style={{ fontSize: typography.size.xs, color: colors.textMuted }}>
//           Support: {config.supportEmail}
//         </Text>
//       </ScrollView>
//     </Animated.View>
//   );
// }

// function StatusBanner({
//   status,
//   lastUpdated,
// }: {
//   status: LiveConnectionStatus;
//   lastUpdated: string | null;
// }) {
//   const base = {
//     padding: spacing[2],
//     borderRadius: radius.sm,
//     flexDirection: 'row' as const,
//     justifyContent: 'space-between' as const,
//     flexWrap: 'wrap' as const,
//     gap: spacing[1],
//   };
//   const label =
//     status === 'connected'
//       ? '● Live — updating automatically'
//       : status === 'reconnecting'
//       ? '◌ Reconnecting…'
//       : status === 'disconnected'
//       ? '● Disconnected'
//       : 'Connecting…';
//   const bg =
//     status === 'connected'
//       ? colors.successSubtle
//       : status === 'reconnecting'
//       ? colors.warningSubtle
//       : status === 'disconnected'
//       ? colors.dangerSubtle
//       : colors.surface;
//   const fg =
//     status === 'connected'
//       ? colors.success
//       : status === 'reconnecting'
//       ? colors.warning
//       : status === 'disconnected'
//       ? colors.danger
//       : colors.textMuted;

//   return (
//     <View style={{ ...base, backgroundColor: bg }}>
//       <Text style={{ color: fg, fontSize: typography.size.sm }}>{label}</Text>
//       {lastUpdated && (
//         <Text style={{ color: fg, fontSize: typography.size.xs }}>
//           {new Date(lastUpdated).toLocaleTimeString()}
//         </Text>
//       )}
//     </View>
//   );
// }





import React, { useEffect, useMemo, useRef, useState } from 'react';
import {
  ActivityIndicator,
  ScrollView,
  Text,
  View,
} from 'react-native';
import { useQuery } from '@tanstack/react-query';
import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
import type {
  LiveConnectionStatus,
  LiveResultsMessage,
} from '@nv/shared';
import { electionApi } from '../../api/electionApi';
import { liveResultsApi } from '../../api/liveResultsApi';
import { connectLiveResults, type LiveResultsHandle } from '../../api/liveResultsSocket';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

export function LiveResultsScreen() {
  const reduce = useReducedMotion();
  const [messages, setMessages] = useState<LiveResultsMessage[]>([]);
  const [status, setStatus] = useState<LiveConnectionStatus>('connecting');
  const socketRef = useRef<LiveResultsHandle | null>(null);

  const cyclesQuery = useQuery({
    queryKey: ['live-results', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 30_000,
  });

  const selectedCycle = useMemo(() => {
    if (!cyclesQuery.data?.length) return null;
    return (
      cyclesQuery.data.find((c) => c.status === 'ACTIVE') ??
      cyclesQuery.data.find((c) => c.status === 'CLOSED') ??
      cyclesQuery.data[0]
    );
  }, [cyclesQuery.data]);

  const cycleId = selectedCycle?.id ?? null;
  const isForceClosed =
    selectedCycle?.status === 'FORCE_CLOSED' ||
    (selectedCycle?.status === 'CLOSED' && selectedCycle.endDateTime && new Date(selectedCycle.endDateTime) > new Date());
  const isNaturallyEnded = selectedCycle?.status === 'CLOSED' && !isForceClosed;

  const officesQuery = useQuery({
    queryKey: ['live-results', 'offices', cycleId],
    queryFn: () => electionApi.listOffices({ electionCycleId: cycleId! }),
    enabled: !!cycleId,
    staleTime: 30_000,
  });

  const officeId = officesQuery.data?.[0]?.id ?? null;

  const snapshotQuery = useQuery({
    queryKey: ['live-results', 'snapshot', cycleId, officeId],
    queryFn: () => liveResultsApi.snapshot(cycleId!, officeId!),
    enabled: !!cycleId && !!officeId,
    staleTime: 5_000,
  });

  useEffect(() => {
    if (!cycleId || !officeId || isForceClosed) return;
    setMessages([]);
    socketRef.current?.close();
    const handle = connectLiveResults(
      cycleId,
      officeId,
      (msg) => {
        setMessages((prev) => {
          const filtered = prev.filter((m) => m.candidateId !== msg.candidateId);
          return [...filtered, msg].slice(-50);
        });
      },
      setStatus,
    );
    socketRef.current = handle;
    return () => handle.close();
  }, [cycleId, officeId, isForceClosed]);

  if (cyclesQuery.isPending) {
    return (
      <View style={{ flex: 1, alignItems: 'center', justifyContent: 'center', backgroundColor: colors.background }}>
        <ActivityIndicator color={colors.primary} />
      </View>
    );
  }

  // Purge data on force close
  const rawChartData = isForceClosed
    ? []
    : messages.length > 0
    ? messages
    : snapshotQuery.data
    ? [snapshotQuery.data]
    : [];

  const sortedData = [...rawChartData].sort((a, b) => b.newCount - a.newCount);

  return (
    <Animated.View entering={reduce ? undefined : FadeIn.duration(250)} style={{ flex: 1, backgroundColor: colors.background }}>
      <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[3] }}>
        <View>
          <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', textTransform: 'uppercase', letterSpacing: 0.5 }}>
            Public Aggregate Tally Feed
          </Text>
          <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text }}>
            Live Election Results
          </Text>
        </View>

        <Disclaimer compact />

        {/* Force Closed Termination Warning: completely empty data */}
        {isForceClosed ? (
          <View style={{ padding: spacing[4], borderRadius: radius.md, borderWidth: 2, borderColor: colors.danger, backgroundColor: colors.dangerSubtle, gap: spacing[2] }}>
            <Text style={{ fontSize: typography.size.md, fontWeight: '700', color: colors.danger }}>
              ⚠️ ELECTION VOIDED: FORCE-CLOSED
            </Text>
            <Text style={{ fontSize: typography.size.sm, color: colors.danger }}>
              This election cycle was terminated prior to schedule. By protocol, all candidates, active ballots, and live tallies have been voided and purged.
            </Text>
          </View>
        ) : isNaturallyEnded ? (
          <View style={{ padding: spacing[3], borderRadius: radius.md, backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border }}>
            <Text style={{ fontWeight: '700', color: colors.text, fontSize: typography.size.sm }}>
              Official Election Period Concluded
            </Text>
            <Text style={{ color: colors.textMuted, fontSize: typography.size.xs }}>
              Final verified candidate standings.
            </Text>
          </View>
        ) : (
          <View style={{ padding: spacing[2], borderRadius: radius.sm, backgroundColor: colors.surface, flexDirection: 'row', justifyContent: 'space-between' }}>
            <Text style={{ color: colors.primary, fontWeight: '700', fontSize: typography.size.xs }}>
              ● LIVE STREAM ACTIVE
            </Text>
            <Text style={{ color: colors.textMuted, fontSize: typography.size.xs }}>Auto-Updating</Text>
          </View>
        )}

        {!isForceClosed && (
          sortedData.length === 0 ? (
            <View style={{ padding: spacing[6], alignItems: 'center', borderWidth: 1, borderColor: colors.border, borderRadius: radius.md }}>
              <Text style={{ color: colors.textMuted }}>No votes tallied yet for this race.</Text>
            </View>
          ) : (
            sortedData.map((m, idx) => {
              const max = Math.max(...sortedData.map((x) => x.newCount), 1);
              const pct = (m.newCount / max) * 100;
              const isLead = idx === 0 && m.newCount > 0;

              return (
                <View
                  key={m.candidateId}
                  style={{
                    padding: spacing[3],
                    borderRadius: radius.md,
                    borderWidth: isLead ? 2 : 1,
                    borderColor: isLead ? colors.primary : colors.border,
                    backgroundColor: colors.surfaceRaised,
                    gap: spacing[2],
                  }}
                >
                  <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
                    <View style={{ flexDirection: 'row', alignItems: 'center', gap: spacing[2] }}>
                      <Text style={{ fontWeight: '700', color: colors.text }}>#{idx + 1}</Text>
                      <Text style={{ fontFamily: 'monospace', fontSize: typography.size.xs, color: colors.text }}>
                        Candidate {m.candidateId.slice(0, 8)}…
                      </Text>
                      {isLead && (
                        <View style={{ backgroundColor: colors.primary, paddingHorizontal: 6, paddingVertical: 2, borderRadius: radius.pill }}>
                          <Text style={{ color: colors.textOnPrimary, fontSize: 10, fontWeight: '700' }}>
                            {isNaturallyEnded ? 'WINNER' : 'LEADER'}
                          </Text>
                        </View>
                      )}
                    </View>
                    <Text style={{ fontWeight: '700', color: colors.text }}>{m.newCount.toLocaleString()} votes</Text>
                  </View>

                  <View style={{ height: 10, backgroundColor: colors.surface, borderRadius: radius.pill, overflow: 'hidden' }}>
                    <View style={{ width: `${pct}%`, height: '100%', backgroundColor: isLead ? colors.primary : colors.textMuted }} />
                  </View>
                </View>
              );
            })
          )
        )}

        <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center' }}>
          Support: {config.supportEmail}
        </Text>
      </ScrollView>
    </Animated.View>
  );
}
