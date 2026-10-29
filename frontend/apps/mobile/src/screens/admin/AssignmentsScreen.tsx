import React from 'react';
import {
  ActivityIndicator,
  FlatList,
  Text,
  View,
} from 'react-native';
import { useQuery } from '@tanstack/react-query';
import { useSelector } from 'react-redux';
import type { AdminAssignment } from '@nv/shared';
import { adminApi } from '../../api/adminApi';
import { normalizeApiError } from '../../api/client';
import type { RootState } from '../../store';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';

export function AssignmentsScreen() {
  const user = useSelector((s: RootState) => s.auth.user);

  const query = useQuery({
    queryKey: ['admin', 'assignments', user?.id],
    queryFn: () => adminApi.assignmentsFor(user!.id),
    enabled: !!user,
    staleTime: 30_000,
  });

  if (!user) return null;

  return (
    <FlatList
      data={query.data ?? []}
      keyExtractor={(a) => a.id}
      contentContainerStyle={{ padding: spacing[4], gap: spacing[3] }}
      ListHeaderComponent={
        <View style={{ gap: spacing[3], marginBottom: spacing[2] }}>
          <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
            My scope
          </Text>
          <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
            These are the offices and jurisdictions you can act on. A Super
            Admin manages this list.
          </Text>
          <Disclaimer compact />
        </View>
      }
      ListEmptyComponent={
        query.isPending ? (
          <ActivityIndicator color={colors.primary} />
        ) : query.isError ? (
          <Text style={{ color: colors.danger }}>{normalizeApiError(query.error).message}</Text>
        ) : (
          <View
            style={{
              padding: spacing[4],
              borderWidth: 1,
              borderColor: colors.warning,
              backgroundColor: colors.warningSubtle,
              borderRadius: radius.md,
            }}
          >
            <Text style={{ color: colors.text, fontSize: typography.size.sm }}>
              <Text style={{ fontWeight: '700' }}>No assignments yet. </Text>
              Your account can view this page but cannot act on candidates
              until a Super Admin assigns you to a scope. Support: {config.supportEmail}
            </Text>
          </View>
        )
      }
      renderItem={({ item }: { item: AdminAssignment }) => (
        <View
          style={{
            padding: spacing[3],
            borderWidth: 1,
            borderColor: colors.border,
            borderRadius: radius.md,
            backgroundColor: colors.surfaceRaised,
          }}
        >
          <Text style={{ fontWeight: '700', color: colors.text, fontSize: typography.size.sm }}>
            {item.scopeType === 'OFFICE' ? 'Office' : 'Jurisdiction'}
          </Text>
          <Text style={{ marginTop: spacing[1], fontFamily: 'monospace', color: colors.textMuted, fontSize: typography.size.xs }}>
            {item.scopeValue}
          </Text>
        </View>
      )}
    />
  );
}