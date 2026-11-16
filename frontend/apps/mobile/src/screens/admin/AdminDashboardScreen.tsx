// import React from 'react';
// import { Pressable, ScrollView, Text, View } from 'react-native';
// import { useQuery } from '@tanstack/react-query';
// import { useNavigation } from '@react-navigation/native';
// import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
// import { useSelector } from 'react-redux';
// import { voterApi } from '../../api/voterApi';
// import { electionApi } from '../../api/electionApi';
// import { normalizeApiError } from '../../api/client';
// import type { RootState } from '../../store';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
// import type { AdminStackParamList } from '../../navigation/AdminStack';
//
// export function AdminDashboardScreen() {
//   const navigation = useNavigation<NativeStackNavigationProp<AdminStackParamList>>();
//   const user = useSelector((s: RootState) => s.auth.user);
//
//   const queueQuery = useQuery({
//     queryKey: ['admin', 'queue'],
//     queryFn: () => voterApi.listPendingReview(0, 1),
//     refetchInterval: 30_000,
//   });
//   const cyclesQuery = useQuery({
//     queryKey: ['admin', 'cycles'],
//     queryFn: () => electionApi.listCycles(),
//     staleTime: 60_000,
//   });
//
//   if (!user) return null;
//   const activeCycle = cyclesQuery.data?.find((c) => c.status === 'ACTIVE');
//
//   return (
//     <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
//       <View>
//         <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//           Admin dashboard
//         </Text>
//         <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
//           Overview
//         </Text>
//       </View>
//
//       <Disclaimer compact />
//
//       <View style={{ flexDirection: 'row', gap: spacing[3], flexWrap: 'wrap' }}>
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
//         <Card title="Active election">
//           {cyclesQuery.isPending ? (
//             <Text style={{ color: colors.textMuted }}>Loading…</Text>
//           ) : activeCycle ? (
//             <>
//               <Text style={{ fontSize: typography.size.xl, fontWeight: '700', color: colors.text }}>
//                 {activeCycle.year}
//               </Text>
//               <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
//                 Ends {new Date(activeCycle.endDateTime).toLocaleDateString()}
//               </Text>
//             </>
//           ) : (
//             <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
//               No active election.
//             </Text>
//           )}
//         </Card>
//       </View>
//
//       <SectionLink
//         title="Candidates"
//         subtitle="View candidates. Approve or reject if you are a Super Admin."
//         onPress={() => navigation.navigate('CandidateList')}
//       />
//       <SectionLink
//         title="Register candidate"
//         subtitle="Add a candidate to a race within your scope."
//         onPress={() => navigation.navigate('CandidateRegistration')}
//       />
//       <SectionLink
//         title="My assignments"
//         subtitle="See which offices and jurisdictions you can act on."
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
import { useSelector } from 'react-redux';
import { voterApi } from '../../api/voterApi';
import { electionApi } from '../../api/electionApi';
import { normalizeApiError } from '../../api/client';
import type { RootState } from '../../store';
import { Disclaimer } from '../../components/Disclaimer';
import { Icon } from '../../components/Icon';
import { colors, radius, spacing, typography } from '../../theme';
import type { AdminStackParamList } from '../../navigation/AdminStack';

export function AdminDashboardScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<AdminStackParamList>>();
  const user = useSelector((s: RootState) => s.auth.user);
  const [refreshing, setRefreshing] = useState(false);

  const queueQuery = useQuery({
    queryKey: ['admin', 'queue'],
    queryFn: () => voterApi.listPendingReview(0, 1),
    refetchInterval: 30_000,
  });
  const cyclesQuery = useQuery({
    queryKey: ['admin', 'cycles'],
    queryFn: () => electionApi.listCycles(),
    staleTime: 60_000,
  });

  const activeCycle = cyclesQuery.data?.find((c) => c.status === 'ACTIVE');

  async function onRefresh() {
    setRefreshing(true);
    await Promise.all([queueQuery.refetch(), cyclesQuery.refetch()]);
    setRefreshing(false);
  }

  return (
    <ScrollView
      contentContainerStyle={styles.container}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={colors.primary} />}
    >
      <View style={{ gap: 4 }}>
        <View style={styles.officerRow}>
          <View style={styles.dotPrimary} />
          <Text style={styles.kicker}>INEC ADMIN CONSOLE</Text>
        </View>
        <Text style={styles.title}>Supervisory Overview</Text>
        <Text style={styles.sub}>
          Officer session: <Text style={{ color: colors.text, fontWeight: '700' }}>{user?.sub || 'Authenticated'}</Text>
        </Text>
      </View>

      <Disclaimer compact />

      <View style={styles.statGrid}>
        <View style={styles.statCard}>
          <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
            <Text style={styles.statLabel}>PENDING REVIEWS</Text>
            <Icon name="groups" size={16} color={colors.primary} />
          </View>
          {queueQuery.isError ? (
            <Text style={{ color: colors.danger, fontSize: typography.size.xs }}>{normalizeApiError(queueQuery.error).message}</Text>
          ) : (
            <Text style={styles.statNum}>{queueQuery.isPending ? '…' : queueQuery.data?.totalElements ?? 0}</Text>
          )}
          <Text style={styles.statSub}>Awaiting officer sign-off</Text>
        </View>

        <View style={styles.statCard}>
          <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center' }}>
            <Text style={styles.statLabel}>ACTIVE CYCLE</Text>
            <Icon name="event" size={16} color={colors.secondary} />
          </View>
          {cyclesQuery.isError ? (
            <Text style={{ color: colors.danger, fontSize: typography.size.xs }}>{normalizeApiError(cyclesQuery.error).message}</Text>
          ) : (
            <Text style={styles.statNum}>{activeCycle?.year ?? (cyclesQuery.isPending ? '…' : '—')}</Text>
          )}
          <Text style={styles.statSub}>{activeCycle ? 'Polls open' : 'Staging'}</Text>
        </View>
      </View>

      <View style={{ gap: spacing[3] }}>
        <Text style={styles.sectionHeader}>ADMINISTRATIVE ACTIONS</Text>
        <ActionLink
          title="Candidate Roster"
          sub="Inspect accredited nominees and status"
          onPress={() => navigation.navigate('CandidateList')}
        />
        <ActionLink
          title="Register Candidate"
          sub="Submit candidate dossier for active office"
          onPress={() => navigation.navigate('CandidateRegistration')}
        />
        <ActionLink
          title="My Operational Scope"
          sub="View accredited jurisdiction delimitations"
          onPress={() => navigation.navigate('Assignments')}
        />
      </View>
    </ScrollView>
  );
}

function ActionLink({ title, sub, onPress }: { title: string; sub: string; onPress: () => void }) {
  return (
    <Pressable
      onPress={onPress}
      accessibilityRole="button"
      accessibilityLabel={`${title}. ${sub}`}
      style={({ pressed }) => [styles.actionCard, pressed && { backgroundColor: colors.surfaceHigh }]}
    >
      <View style={{ flex: 1, gap: 2 }}>
        <Text style={styles.actionTitle}>{title}</Text>
        <Text style={styles.actionSub}>{sub}</Text>
      </View>
      <Icon name="chevron_right" size={20} color={colors.primary} />
    </Pressable>
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing[4], gap: spacing[4], backgroundColor: colors.background },
  officerRow: { flexDirection: 'row', alignItems: 'center', gap: 6 },
  dotPrimary: { width: 6, height: 6, borderRadius: 3, backgroundColor: colors.primary },
  kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '800', letterSpacing: 0.6 },
  title: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text },
  sub: { fontSize: typography.size.xs, color: colors.textMuted },
  statGrid: { flexDirection: 'row', gap: spacing[3] },
  statCard: { flex: 1, backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, padding: spacing[3], gap: 4 },
  statLabel: { fontSize: 10, fontWeight: '800', color: colors.textMuted, letterSpacing: 0.5 },
  statNum: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text, fontVariant: ['tabular-nums'] },
  statSub: { fontSize: 10, color: colors.primary, fontWeight: '700' },
  sectionHeader: { fontSize: typography.size.xs, fontWeight: '800', color: colors.primary, letterSpacing: 0.6 },
  actionCard: { backgroundColor: colors.surfaceRaised, borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, padding: spacing[4], flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' },
  actionTitle: { fontSize: typography.size.sm, fontWeight: '700', color: colors.text },
  actionSub: { fontSize: typography.size.xs, color: colors.textMuted },
});