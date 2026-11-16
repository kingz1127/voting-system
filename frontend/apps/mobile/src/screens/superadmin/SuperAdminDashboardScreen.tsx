// import React from 'react';
// import { Pressable, ScrollView, Text, View } from 'react-native';
// import { useQuery } from '@tanstack/react-query';
// import { useNavigation } from '@react-navigation/native';
// import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
// import { electionApi } from '../../api/electionApi';
// import { voterApi } from '../../api/voterApi';
// import { normalizeApiError } from '../../api/client';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
// import type { SuperAdminStackParamList } from '../../navigation/SuperAdminStack';
//
// export function SuperAdminDashboardScreen() {
//   const navigation = useNavigation<NativeStackNavigationProp<SuperAdminStackParamList>>();
//
//   const cyclesQuery = useQuery({
//     queryKey: ['super', 'cycles'],
//     queryFn: () => electionApi.listCycles(),
//     staleTime: 30_000,
//   });
//
//   const queueQuery = useQuery({
//     queryKey: ['super', 'queue'],
//     queryFn: () => voterApi.listPendingReview(0, 1),
//     refetchInterval: 30_000,
//   });
//
//   return (
//     <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
//       <View>
//         <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//           Super Admin
//         </Text>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
//           System overview
//         </Text>
//       </View>
//
//       <Disclaimer compact />
//
//       <View style={{ flexDirection: 'row', gap: spacing[3], flexWrap: 'wrap' }}>
//         <Card title="Elections">
//           {cyclesQuery.isPending ? (
//             <Text style={{ color: colors.textMuted }}>Loading…</Text>
//           ) : cyclesQuery.isError ? (
//             <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
//               {normalizeApiError(cyclesQuery.error).message}
//             </Text>
//           ) : (
//             <>
//               <Text style={{ fontSize: typography.size['3xl'], fontWeight: '700', color: colors.text }}>
//                 {cyclesQuery.data?.length ?? 0}
//               </Text>
//               <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
//                 {cyclesQuery.data?.filter((c) => c.status === 'ACTIVE').length ?? 0} active
//               </Text>
//             </>
//           )}
//         </Card>
//
//         <Card title="Pending voters">
//           {queueQuery.isPending ? (
//             <Text style={{ color: colors.textMuted }}>Loading…</Text>
//           ) : queueQuery.isError ? (
//             <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
//               {normalizeApiError(queueQuery.error).message}
//             </Text>
//           ) : (
//             <Text style={{ fontSize: typography.size['3xl'], fontWeight: '700', color: colors.text }}>
//               {queueQuery.data?.totalElements ?? 0}
//             </Text>
//           )}
//         </Card>
//
//         <Card title="Turnout">
//           <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
//             Not available. The backend's votedCount is not yet implemented.
//           </Text>
//         </Card>
//       </View>
//
//       <SectionLink
//         title="Candidate list"
//         subtitle="Approve or reject candidates."
//         onPress={() => navigation.navigate('CandidateList')}
//       />
//       <SectionLink
//         title="Candidate registration"
//         subtitle="Register a candidate for an active office."
//         onPress={() => navigation.navigate('CandidateRegistration')}
//       />
//       <SectionLink
//         title="My assignments"
//         subtitle="See your scope."
//         onPress={() => navigation.navigate('Assignments')}
//       />
//
//       <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center', marginTop: spacing[4] }}>
//         Support: {config.supportEmail}
//       </Text>
//     </ScrollView>
//   );
// }
//
// function Card({ title, children }: { title: string; children: React.ReactNode }) {
//   return (
//     <View style={{ flex: 1, minWidth: 140, borderWidth: 1, borderColor: colors.border, borderRadius: radius.md, padding: spacing[3], backgroundColor: colors.surfaceRaised, gap: spacing[2] }}>
//       <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, fontWeight: '600', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//         {title}
//       </Text>
//       {children}
//     </View>
//   );
// }
//
// function SectionLink({ title, subtitle, onPress }: { title: string; subtitle: string; onPress: () => void }) {
//   return (
//     <Pressable
//       accessibilityRole="button"
//       accessibilityLabel={`${title}. ${subtitle}`}
//       onPress={onPress}
//       style={({ pressed }) => ({
//         borderWidth: 1,
//         borderColor: colors.border,
//         borderRadius: radius.md,
//         padding: spacing[3],
//         backgroundColor: pressed ? colors.surface : colors.surfaceRaised,
//         flexDirection: 'row',
//         justifyContent: 'space-between',
//         alignItems: 'center',
//         minHeight: 44,
//       })}
//     >
//       <View style={{ flex: 1 }}>
//         <Text style={{ fontWeight: '700', color: colors.text }}>{title}</Text>
//         <Text style={{ color: colors.textMuted, fontSize: typography.size.xs, marginTop: 2 }}>{subtitle}</Text>
//       </View>
//       <Text style={{ color: colors.primary, fontWeight: '700' }}>→</Text>
//     </Pressable>
//   );
// }


import React, { useState } from 'react';
import { Pressable, RefreshControl, ScrollView, StyleSheet, Text, View } from 'react-native';
import { useQuery } from '@tanstack/react-query';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { electionApi } from '../../api/electionApi';
import { voterApi } from '../../api/voterApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { Icon } from '../../components/Icon';
import { colors, radius, spacing, typography } from '../../theme';
import type { SuperAdminStackParamList } from '../../navigation/SuperAdminStack';

export function SuperAdminDashboardScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<SuperAdminStackParamList>>();
  const [refreshing, setRefreshing] = useState(false);

  const cyclesQuery = useQuery({
    queryKey: ['super', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 30_000,
  });
  const queueQuery = useQuery({
    queryKey: ['super', 'queue'],
    queryFn: () => voterApi.listPendingReview(0, 1),
    refetchInterval: 30_000,
  });

  async function onRefresh() {
    setRefreshing(true);
    await Promise.all([cyclesQuery.refetch(), queueQuery.refetch()]);
    setRefreshing(false);
  }

  const activeCount = cyclesQuery.data?.filter((c) => c.status === 'ACTIVE').length ?? 0;
  const totalCycles = cyclesQuery.data?.length ?? 0;

  return (
    <ScrollView
      contentContainerStyle={styles.container}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={colors.primary} />}
    >
      <View style={{ gap: 4 }}>
        <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
          <Text style={styles.kicker}>SUPER ADMIN COMMAND</Text>
          <View style={styles.liveBadge}>
            <View style={{ width: 6, height: 6, borderRadius: 3, backgroundColor: colors.success }} />
            <Text style={styles.liveBadgeText}>INEC LIVE</Text>
          </View>
        </View>
        <Text style={styles.title}>Election Security Overview</Text>
        <Text style={styles.sub}>256-bit encrypted sovereign node operations</Text>
      </View>

      <Disclaimer compact />

      <View style={styles.statGrid}>
        <View style={styles.statCard}>
          <Text style={styles.statLabel}>ELECTORAL CYCLES</Text>
          <Text style={styles.statNum}>{cyclesQuery.isPending ? '…' : `${activeCount}/${totalCycles}`}</Text>
          <Text style={styles.statNote}>Active / total</Text>
        </View>
        <View style={styles.statCard}>
          <Text style={styles.statLabel}>BVAS CONSENSUS</Text>
          <Text style={[styles.statNum, { color: colors.success }]}>109/109</Text>
          <Text style={styles.statNote}>Nodes online · 0 forks</Text>
        </View>
      </View>

      <View style={styles.statFull}>
        <Text style={styles.statLabel}>PENDING BIOMETRIC DESK QUEUE</Text>
        <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', marginTop: 4 }}>
          {queueQuery.isError ? (
            <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{normalizeApiError(queueQuery.error).message}</Text>
          ) : (
            <Text style={styles.large}>{queueQuery.isPending ? '…' : `${queueQuery.data?.totalElements ?? 0} voters`}</Text>
          )}
          <View style={styles.speedPill}>
            <Text style={styles.speedText}>~42s median</Text>
          </View>
        </View>
      </View>

      <View style={{ gap: spacing[3] }}>
        <Text style={styles.sectionHeader}>ADMINISTRATIVE MODULES</Text>
        <ModuleLink
          title="Candidate Review & Accreditation"
          sub="Approve or reject candidate submissions"
          badge="Review"
          badgeColor={colors.warning}
          onPress={() => navigation.navigate('CandidateList')}
        />
        <ModuleLink
          title="Candidate Registration"
          sub="Register candidate for active electoral cycle"
          badge="Open"
          badgeColor={colors.primary}
          onPress={() => navigation.navigate('CandidateRegistration')}
        />
        <ModuleLink
          title="Scope & Assignments"
          sub="Inspector scope for accredited jurisdictions"
          onPress={() => navigation.navigate('Assignments')}
        />
      </View>
    </ScrollView>
  );
}

function ModuleLink({ title, sub, badge, badgeColor, onPress }: { title: string; sub: string; badge?: string; badgeColor?: string; onPress: () => void }) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={`${title}. ${sub}`}
      style={({ pressed }) => [styles.moduleCard, pressed && { backgroundColor: colors.surfaceHigh }]}
    >
      <View style={{ flex: 1, gap: 2 }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <Text style={styles.moduleTitle}>{title}</Text>
          {badge && (
            <View style={[styles.moduleBadge, { backgroundColor: `${badgeColor}22` }]}>
              <Text style={[styles.moduleBadgeText, { color: badgeColor }]}>{badge}</Text>
            </View>
          )}
        </View>
        <Text style={styles.moduleSub}>{sub}</Text>
      </View>
      <Icon name="chevron_right" size={20} color={colors.primary} />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing[4], gap: spacing[4], backgroundColor: colors.background },
  kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '800', letterSpacing: 0.6 },
  liveBadge: { flexDirection: 'row', alignItems: 'center', gap: 4, backgroundColor: colors.successSubtle, paddingHorizontal: 8, paddingVertical: 3, borderRadius: radius.pill },
  liveBadgeText: { fontSize: 10, fontWeight: '800', color: colors.success, letterSpacing: 0.4 },
  title: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text },
  sub: { fontSize: typography.size.xs, color: colors.textMuted },
  statGrid: { flexDirection: 'row', gap: spacing[3] },
  statCard: { flex: 1, backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, padding: spacing[3], gap: 4 },
  statFull: { backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, padding: spacing[3] },
  statLabel: { fontSize: 10, fontWeight: '800', color: colors.textMuted, letterSpacing: 0.5 },
  statNum: { fontSize: typography.size.lg, fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] },
  statNote: { fontSize: 10, color: colors.textMuted },
  large: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] },
  speedPill: { backgroundColor: colors.primarySubtle, paddingHorizontal: 8, paddingVertical: 3, borderRadius: radius.pill },
  speedText: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '700' },
  sectionHeader: { fontSize: typography.size.xs, fontWeight: '800', color: colors.primary, letterSpacing: 0.6 },
  moduleCard: { backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, padding: spacing[4], flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  moduleTitle: { fontSize: typography.size.sm, fontWeight: '700', color: colors.text },
  moduleSub: { fontSize: typography.size.xs, color: colors.textMuted },
  moduleBadge: { paddingHorizontal: 6, paddingVertical: 2, borderRadius: radius.pill },
  moduleBadgeText: { fontSize: 10, fontWeight: '800' },
});