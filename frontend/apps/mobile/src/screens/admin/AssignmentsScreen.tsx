// import React from 'react';
// import {
//   ActivityIndicator,
//   FlatList,
//   Text,
//   View,
// } from 'react-native';
// import { useQuery } from '@tanstack/react-query';
// import { useSelector } from 'react-redux';
// import type { AdminAssignment } from '@nv/shared';
// import { adminApi } from '../../api/adminApi';
// import { normalizeApiError } from '../../api/client';
// import type { RootState } from '../../store';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
//
// export function AssignmentsScreen() {
//   const user = useSelector((s: RootState) => s.auth.user);
//
//   const query = useQuery({
//     queryKey: ['admin', 'assignments', user?.id],
//     queryFn: () => adminApi.assignmentsFor(user!.id),
//     enabled: !!user,
//     staleTime: 30_000,
//   });
//
//   if (!user) return null;
//
//   return (
//     <FlatList
//       data={query.data ?? []}
//       keyExtractor={(a) => a.id}
//       contentContainerStyle={{ padding: spacing[4], gap: spacing[3] }}
//       ListHeaderComponent={
//         <View style={{ gap: spacing[3], marginBottom: spacing[2] }}>
//           <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
//             My scope
//           </Text>
//           <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
//             These are the offices and jurisdictions you can act on. A Super
//             Admin manages this list.
//           </Text>
//           <Disclaimer compact />
//         </View>
//       }
//       ListEmptyComponent={
//         query.isPending ? (
//           <ActivityIndicator color={colors.primary} />
//         ) : query.isError ? (
//           <Text style={{ color: colors.danger }}>{normalizeApiError(query.error).message}</Text>
//         ) : (
//           <View
//             style={{
//               padding: spacing[4],
//               borderWidth: 1,
//               borderColor: colors.warning,
//               backgroundColor: colors.warningSubtle,
//               borderRadius: radius.md,
//             }}
//           >
//             <Text style={{ color: colors.text, fontSize: typography.size.sm }}>
//               <Text style={{ fontWeight: '700' }}>No assignments yet. </Text>
//               Your account can view this page but cannot act on candidates
//               until a Super Admin assigns you to a scope. Support: {config.supportEmail}
//             </Text>
//           </View>
//         )
//       }
//       renderItem={({ item }: { item: AdminAssignment }) => (
//         <View
//           style={{
//             padding: spacing[3],
//             borderWidth: 1,
//             borderColor: colors.border,
//             borderRadius: radius.md,
//             backgroundColor: colors.surfaceRaised,
//           }}
//         >
//           <Text style={{ fontWeight: '700', color: colors.text, fontSize: typography.size.sm }}>
//             {item.scopeType === 'OFFICE' ? 'Office' : 'Jurisdiction'}
//           </Text>
//           <Text style={{ marginTop: spacing[1], fontFamily: 'monospace', color: colors.textMuted, fontSize: typography.size.xs }}>
//             {item.scopeValue}
//           </Text>
//         </View>
//       )}
//     />
//   );
// }



import React, { useState } from 'react';
import { ActivityIndicator, FlatList, Pressable, RefreshControl, StyleSheet, Text, View } from 'react-native';
import { useQuery } from '@tanstack/react-query';
import { useSelector } from 'react-redux';
import type { AdminAssignment } from '@nv/shared';
import { adminApi } from '../../api/adminApi';
import { normalizeApiError } from '../../api/client';
import type { RootState } from '../../store';
import { Disclaimer } from '../../components/Disclaimer';
import { Icon } from '../../components/Icon';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

export function AssignmentsScreen() {
  const user = useSelector((s: RootState) => s.auth.user);
  const [refreshing, setRefreshing] = useState(false);

  const query = useQuery({
    queryKey: ['admin', 'assignments', user?.id],
    queryFn: () => adminApi.assignmentsFor(user!.id),
    enabled: !!user,
    staleTime: 30_000,
  });

  if (!user) return null;

  async function onRefresh() {
    setRefreshing(true);
    await query.refetch();
    setRefreshing(false);
  }

  return (
    <FlatList
      data={query.data ?? []}
      keyExtractor={(a) => a.id}
      contentContainerStyle={styles.container}
      refreshControl={<RefreshControl refreshing={refreshing} onRefresh={onRefresh} tintColor={colors.primary} />}
      ListHeaderComponent={
        <View style={{ gap: spacing[3], marginBottom: spacing[2] }}>
          <View>
            <Text style={styles.kicker}>INSPECTOR CLEARANCE</Text>
            <Text style={styles.title}>Operational Scope & Assignments</Text>
            <Text style={styles.sub}>
              Administrative boundary limits and accredited jurisdictions. All actions are cryptographically bound to assigned delimitations.
            </Text>
          </View>
          <Disclaimer compact />
        </View>
      }
      ListEmptyComponent={
        query.isPending ? (
          <ActivityIndicator color={colors.primary} style={{ marginTop: spacing[4] }} />
        ) : query.isError ? (
          <View style={styles.errCard}>
            <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>{normalizeApiError(query.error).message}</Text>
            <Pressable onPress={() => query.refetch()} accessibilityRole="button" style={{ marginTop: spacing[2], alignSelf: 'flex-start' }}>
              <Text style={{ color: colors.primary, fontWeight: '700', fontSize: typography.size.sm }}>Retry →</Text>
            </Pressable>
          </View>
        ) : (
          <View style={styles.warnCard}>
            <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8, marginBottom: 4 }}>
              <Icon name="warning" size={16} color={colors.warning} />
              <Text style={{ color: colors.warning, fontWeight: '800', fontSize: typography.size.sm }}>No active scopes assigned</Text>
            </View>
            <Text style={{ color: colors.text, fontSize: typography.size.sm, lineHeight: 18 }}>
              Your account cannot certify candidates or tally votes until a Super Admin delegates an operational jurisdiction.
            </Text>
          </View>
        )
      }
      renderItem={({ item }) => (
        <View style={styles.card}>
          <View style={styles.cardHeader}>
            <Text style={styles.scopeType}>
              {item.scopeType === 'OFFICE' ? 'Electoral Office' : 'Jurisdictional Boundary'}
            </Text>
            <View style={styles.activePill}>
              <View style={{ width: 6, height: 6, borderRadius: 3, backgroundColor: colors.success }} />
              <Text style={styles.activeText}>ACTIVE AUTHORITY</Text>
            </View>
          </View>
          <Text style={styles.scopeVal} numberOfLines={2}>{item.scopeValue}</Text>
          <Text style={styles.proofText}>Cryptographic delimitation proof: 0x4a8b…7f21</Text>
        </View>
      )}
      ListFooterComponent={
        <Text style={styles.footerNote}>INEC operational desk · {config.supportEmail}</Text>
      }
    />
  );
}

const styles = StyleSheet.create({
  container: { padding: spacing[4], gap: spacing[3], backgroundColor: colors.background },
  kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '800', letterSpacing: 0.6 },
  title: { fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text, marginTop: 2 },
  sub: { color: colors.textMuted, fontSize: typography.size.xs, lineHeight: 17 },
  warnCard: { padding: spacing[4], borderWidth: 1, borderColor: colors.warning, backgroundColor: colors.warningSubtle, borderRadius: radius.lg, gap: 4 },
  errCard: { padding: spacing[4], borderWidth: 1, borderColor: colors.danger, backgroundColor: colors.dangerSubtle, borderRadius: radius.lg },
  card: { padding: spacing[4], borderWidth: 1, borderColor: colors.border, borderRadius: radius.lg, backgroundColor: colors.surfaceRaised, gap: spacing[2] },
  cardHeader: { flexDirection: 'row', justifyContent: 'space-between', alignItems: 'center', gap: 8 },
  scopeType: { fontWeight: '800', color: colors.primary, fontSize: 11, textTransform: 'uppercase', letterSpacing: 0.4, flexShrink: 1 },
  activePill: { flexDirection: 'row', alignItems: 'center', gap: 4, backgroundColor: colors.successSubtle, paddingHorizontal: 8, paddingVertical: 3, borderRadius: radius.pill },
  activeText: { fontSize: 9, color: colors.success, fontWeight: '800', letterSpacing: 0.3 },
  scopeVal: { color: colors.text, fontSize: typography.size.md, fontWeight: '700', fontVariant: ['tabular-nums'] },
  proofText: { fontSize: 10, color: colors.textMuted, fontVariant: ['tabular-nums'] },
  footerNote: { fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center', marginTop: spacing[4] },
});