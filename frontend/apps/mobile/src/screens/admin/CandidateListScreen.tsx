// import React from 'react';
// import {
//   ActivityIndicator,
//   Alert,
//   FlatList,
//   Text,
//   View,
// } from 'react-native';
// import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
// import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
// import { useSelector } from 'react-redux';
// import type { Candidate } from '@nv/shared';
// import { candidateApi } from '../../api/candidateApi';
// import { electionApi } from '../../api/electionApi';
// import { normalizeApiError } from '../../api/client';
// import type { RootState } from '../../store';
// import { Button } from '../../components/Button';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
//
// export function CandidateListScreen() {
//   const reduce = useReducedMotion();
//   const user = useSelector((s: RootState) => s.auth.user);
//   const qc = useQueryClient();
//
//   const cyclesQuery = useQuery({
//     queryKey: ['elections', 'active'],
//     queryFn: () => electionApi.listCycles(),
//     staleTime: 60_000,
//   });
//   const activeCycle = cyclesQuery.data?.find((c) => c.status === 'ACTIVE') ?? null;
//
//   const officesQuery = useQuery({
//     queryKey: ['offices', activeCycle?.id],
//     queryFn: () => electionApi.listOffices({ electionCycleId: activeCycle!.id }),
//     enabled: !!activeCycle,
//     staleTime: 60_000,
//   });
//   const officeId = officesQuery.data?.[0]?.id ?? null;
//
//   const candidatesQuery = useQuery({
//     queryKey: ['candidates', officeId, 'mobile-admin'],
//     queryFn: () => candidateApi.listForOffice(officeId!, true),
//     enabled: !!officeId,
//     staleTime: 10_000,
//   });
//
//   const approveMutation = useMutation({
//     mutationFn: (id: string) => candidateApi.approve(id),
//     onSuccess: () => qc.invalidateQueries({ queryKey: ['candidates', officeId, 'mobile-admin'] }),
//     onError: (err) => Alert.alert('Approve failed', normalizeApiError(err).message),
//   });
//
//   const rejectMutation = useMutation({
//     mutationFn: ({ id, reason }: { id: string; reason: string }) =>
//       candidateApi.reject(id, { reason }),
//     onSuccess: () => qc.invalidateQueries({ queryKey: ['candidates', officeId, 'mobile-admin'] }),
//     onError: (err) => Alert.alert('Reject failed', normalizeApiError(err).message),
//   });
//
//   function confirmReject(candidate: Candidate) {
//     Alert.prompt(
//       'Reject candidate',
//       `Provide a reason for rejecting ${candidate.name}. This is required.`,
//       [
//         { text: 'Cancel', style: 'cancel' },
//         {
//           text: 'Reject',
//           style: 'destructive',
//           onPress: (reason?: string) => {
//             if (!reason?.trim()) {
//               Alert.alert('Reason required', 'A reason is required to reject a candidate.');
//               return;
//             }
//             rejectMutation.mutate({ id: candidate.id, reason: reason.trim() });
//           },
//         },
//       ],
//       'plain-text',
//     );
//   }
//
//   if (!user) return null;
//   const isSuperAdmin = user.role === 'SUPER_ADMIN';
//
//   return (
//     <Animated.View
//       entering={reduce ? undefined : FadeIn.duration(250)}
//       style={{ flex: 1, backgroundColor: colors.background }}
//     >
//       <FlatList
//         data={candidatesQuery.data ?? []}
//         keyExtractor={(c) => c.id}
//         contentContainerStyle={{ padding: spacing[4], gap: spacing[3] }}
//         ListHeaderComponent={
//           <View style={{ gap: spacing[3], marginBottom: spacing[2] }}>
//             <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//               Candidates
//             </Text>
//             <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
//               {isSuperAdmin
//                 ? 'Approve or reject pending candidates.'
//                 : 'Only a Super Admin can approve or reject candidates.'}
//             </Text>
//             <Disclaimer compact />
//           </View>
//         }
//         ListEmptyComponent={
//           candidatesQuery.isPending ? (
//             <ActivityIndicator color={colors.primary} style={{ marginTop: spacing[6] }} />
//           ) : candidatesQuery.isError ? (
//             <Text style={{ color: colors.danger, padding: spacing[4] }}>
//               {normalizeApiError(candidatesQuery.error).message}
//             </Text>
//           ) : (
//             <Text style={{ color: colors.textMuted, padding: spacing[4] }}>
//               No candidates registered for this office.
//             </Text>
//           )
//         }
//         renderItem={({ item }) => (
//           <View
//             style={{
//               padding: spacing[3],
//               borderWidth: 1,
//               borderColor: colors.border,
//               borderRadius: radius.md,
//               backgroundColor: colors.surfaceRaised,
//               gap: spacing[2],
//             }}
//           >
//             <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'flex-start' }}>
//               <View style={{ flex: 1 }}>
//                 <Text style={{ fontWeight: '700', color: colors.text, fontSize: typography.size.md }}>
//                   {item.name}
//                 </Text>
//                 <Text style={{ color: colors.textMuted, fontSize: typography.size.xs, marginTop: 2 }}>
//                   {item.jurisdictionValue}
//                 </Text>
//               </View>
//               <StatusBadge status={item.status} />
//             </View>
//
//             {isSuperAdmin && item.status === 'PENDING' && (
//               <View style={{ flexDirection: 'row', gap: spacing[2], marginTop: spacing[1] }}>
//                 <Button
//                   label="Approve"
//                   onPress={() => approveMutation.mutate(item.id)}
//                   loading={approveMutation.isPending && approveMutation.variables === item.id}
//                   disabled={approveMutation.isPending || rejectMutation.isPending}
//                 />
//                 <Button
//                   label="Reject"
//                   variant="danger"
//                   onPress={() => confirmReject(item)}
//                   disabled={approveMutation.isPending || rejectMutation.isPending}
//                 />
//               </View>
//             )}
//           </View>
//         )}
//         ListFooterComponent={
//           <Text style={{ color: colors.textMuted, fontSize: typography.size.xs, textAlign: 'center', marginTop: spacing[4] }}>
//             Support: {config.supportEmail}
//           </Text>
//         }
//       />
//     </Animated.View>
//   );
// }
//
// function StatusBadge({ status }: { status: 'PENDING' | 'APPROVED' | 'REJECTED' }) {
//   const map = {
//     PENDING: { bg: colors.warningSubtle, fg: colors.warning, label: 'PENDING' },
//     APPROVED: { bg: colors.successSubtle, fg: colors.success, label: 'APPROVED' },
//     REJECTED: { bg: colors.dangerSubtle, fg: colors.danger, label: 'REJECTED' },
//   } as const;
//   const s = map[status];
//   return (
//     <View
//       style={{
//         paddingHorizontal: spacing[2],
//         paddingVertical: 2,
//         borderRadius: 4,
//         backgroundColor: s.bg,
//       }}
//     >
//       <Text style={{ color: s.fg, fontSize: typography.size.xs, fontWeight: '700' }}>
//         {s.label}
//       </Text>
//     </View>
//   );
// }


import React, { useState } from 'react';
import { ActivityIndicator, Alert, FlatList, Pressable, StyleSheet, Text, View } from 'react-native';
import { useMutation, useQuery, useQueryClient } from '@tanstack/react-query';
import Animated, { FadeIn } from 'react-native-reanimated';
import { useSelector } from 'react-redux';
import type { Candidate } from '@nv/shared';
import { candidateApi } from '../../api/candidateApi';
import { electionApi } from '../../api/electionApi';
import { normalizeApiError } from '../../api/client';
import type { RootState } from '../../store';
import { Button } from '../../components/Button';
import { Disclaimer } from '../../components/Disclaimer';
import { PartyBadge } from '../../components/PartyBadge';
import { colors, radius, spacing, typography } from '../../theme';

type Filter = 'ALL' | 'PENDING' | 'APPROVED' | 'REJECTED';

export function CandidateListScreen() {
  const user = useSelector((s: RootState) => s.auth.user);
  const qc = useQueryClient();
  const [filter, setFilter] = useState<Filter>('ALL');

  const cyclesQuery = useQuery({
    queryKey: ['elections', 'active'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });
  const activeCycle = cyclesQuery.data?.find((c) => c.status === 'ACTIVE') ?? null;

  const officesQuery = useQuery({
    queryKey: ['offices', activeCycle?.id],
    queryFn: () => electionApi.listOffices({ electionCycleId: activeCycle!.id }),
    enabled: !!activeCycle,
    staleTime: 60_000,
  });
  const officeId = officesQuery.data?.[0]?.id ?? null;

  const candidatesQuery = useQuery({
    queryKey: ['candidates', officeId, 'mobile-admin'],
    queryFn: () => candidateApi.listForOffice(officeId!, true),
    enabled: !!officeId,
    staleTime: 10_000,
  });

  const approveMutation = useMutation({
    mutationFn: (id: string) => candidateApi.approve(id),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['candidates', officeId, 'mobile-admin'] }),
    onError: (err) => Alert.alert('Approve Failed', normalizeApiError(err).message),
  });

  const rejectMutation = useMutation({
    mutationFn: ({ id, reason }: { id: string; reason: string }) => candidateApi.reject(id, { reason }),
    onSuccess: () => qc.invalidateQueries({ queryKey: ['candidates', officeId, 'mobile-admin'] }),
    onError: (err) => Alert.alert('Reject Failed', normalizeApiError(err).message),
  });

  function confirmReject(candidate: Candidate) {
    Alert.prompt(
      'Reject Candidate Submission',
      `Provide statutory reason for rejecting ${candidate.name} (Section 29 Electoral Act):`,
      [
        { text: 'Cancel', style: 'cancel' },
        {
          text: 'Reject Nomination',
          style: 'destructive',
          onPress: (reason?: string) => {
            if (!reason?.trim()) {
              Alert.alert('Reason Required', 'A statutory reason is required to reject a candidate.');
              return;
            }
            rejectMutation.mutate({ id: candidate.id, reason: reason.trim() });
          },
        },
      ],
      'plain-text',
    );
  }

  const isSuperAdmin = user?.role === 'SUPER_ADMIN';
  const list = (candidatesQuery.data ?? []).filter((c) => (filter === 'ALL' ? true : c.status === filter));

  return (
    <Animated.View entering={FadeIn.duration(250)} style={{ flex: 1, backgroundColor: colors.background }}>
      <FlatList
        data={list}
        keyExtractor={(c) => c.id}
        contentContainerStyle={{ padding: spacing[4], gap: spacing[3] }}
        ListHeaderComponent={
          <View style={{ gap: spacing[3], marginBottom: spacing[2] }}>
            <View>
              <Text style={styles.kicker}>ACCREDITATION PANEL · CYCLE ACTIVE</Text>
              <Text style={styles.title}>Candidate Accreditation & Review</Text>
              <Text style={styles.sub}>
                {isSuperAdmin
                  ? 'Certified Clearance Level 4: Super Admin review desk.'
                  : 'Inspector Read-Only View: Candidate roster for accredited offices.'}
              </Text>
            </View>

            <Disclaimer compact />

            <View style={styles.filterRow}>
              {(['ALL', 'PENDING', 'APPROVED', 'REJECTED'] as const).map((tab) => {
                const active = filter === tab;
                return (
                  <Pressable
                    key={tab}
                    onPress={() => setFilter(tab)}
                    accessibilityRole="button"
                    accessibilityState={{ selected: active }}
                    style={[styles.filterPill, active && styles.filterPillActive]}
                  >
                    <Text style={[styles.filterText, active && styles.filterTextActive]}>{tab}</Text>
                  </Pressable>
                );
              })}
            </View>
          </View>
        }
        ListEmptyComponent={
          candidatesQuery.isPending ? (
            <ActivityIndicator color={colors.primary} style={{ marginTop: spacing[6] }} />
          ) : candidatesQuery.isError ? (
            <Text style={{ color: colors.danger, textAlign: 'center', padding: spacing[4] }}>
              {normalizeApiError(candidatesQuery.error).message}
            </Text>
          ) : (
            <Text style={{ color: colors.textMuted, textAlign: 'center', padding: spacing[4] }}>
              No candidates matching filter.
            </Text>
          )
        }
        renderItem={({ item }) => (
          <View style={styles.card}>
            <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'flex-start' }}>
              <View style={{ flex: 1, gap: 4 }}>
                <Text style={styles.candName}>{item.name}</Text>
                <Text style={styles.jurisdiction}>{item.jurisdictionValue}</Text>
                <PartyBadge party={(item as any).partyName || 'Independent'} />
              </View>
              <StatusBadge status={item.status} />
            </View>

            {(item as any).manifesto && (
              <Text style={styles.manifesto} numberOfLines={2}>"{(item as any).manifesto}"</Text>
            )}

            {isSuperAdmin && item.status === 'PENDING' && (
              <View style={styles.btnRow}>
                <View style={{ flex: 1 }}>
                  <Button
                    label="Approve Candidate"
                    onPress={() => approveMutation.mutate(item.id)}
                    loading={approveMutation.isPending && approveMutation.variables === item.id}
                    disabled={approveMutation.isPending || rejectMutation.isPending}
                  />
                </View>
                <View style={{ flex: 1 }}>
                  <Button
                    label="Reject"
                    variant="danger"
                    onPress={() => confirmReject(item)}
                    disabled={approveMutation.isPending || rejectMutation.isPending}
                  />
                </View>
              </View>
            )}
          </View>
        )}
      />
    </Animated.View>
  );
}

function StatusBadge({ status }: { status: 'PENDING' | 'APPROVED' | 'REJECTED' }) {
  const map = {
    PENDING: { bg: colors.warningSubtle, fg: colors.warning, label: 'PENDING' },
    APPROVED: { bg: colors.successSubtle, fg: colors.success, label: 'APPROVED' },
    REJECTED: { bg: colors.dangerSubtle, fg: colors.danger, label: 'REJECTED' },
  } as const;
  const s = map[status];
  return (
    <View style={{ paddingHorizontal: spacing[2], paddingVertical: 4, borderRadius: radius.pill, backgroundColor: s.bg }}>
      <Text style={{ color: s.fg, fontSize: 10, fontWeight: '800' }}>{s.label}</Text>
    </View>
  );
}

const styles = StyleSheet.create({
  kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '800', letterSpacing: 0.6 },
  title: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text, marginTop: 2 },
  sub: { fontSize: typography.size.xs, color: colors.textMuted },
  filterRow: { flexDirection: 'row', gap: 8, marginTop: 4, flexWrap: 'wrap' },
  filterPill: { paddingHorizontal: 12, paddingVertical: 6, borderRadius: radius.pill, backgroundColor: colors.surface, borderWidth: 1, borderColor: colors.border },
  filterPillActive: { backgroundColor: colors.primarySubtle, borderColor: colors.primary },
  filterText: { fontSize: typography.size.xs, fontWeight: '700', color: colors.textMuted },
  filterTextActive: { color: colors.primary },
  card: { padding: spacing[4], borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, backgroundColor: colors.surfaceRaised, gap: spacing[3] },
  candName: { fontSize: typography.size.md, fontWeight: '700', color: colors.text },
  jurisdiction: { fontSize: typography.size.xs, color: colors.textMuted },
  manifesto: { fontSize: typography.size.xs, color: colors.textMuted, fontStyle: 'italic', lineHeight: 16 },
  btnRow: { flexDirection: 'row', gap: spacing[2], marginTop: spacing[1] },
});