import React from 'react';
import { Pressable, ScrollView, Text, View } from 'react-native';
import { useQuery } from '@tanstack/react-query';
import { useNavigation } from '@react-navigation/native';
import type { NativeStackNavigationProp } from '@react-navigation/native-stack';
import { electionApi } from '../../api/electionApi';
import { voterApi } from '../../api/voterApi';
import { normalizeApiError } from '../../api/client';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';
import type { SuperAdminStackParamList } from '../../navigation/SuperAdminStack';

export function SuperAdminDashboardScreen() {
  const navigation = useNavigation<NativeStackNavigationProp<SuperAdminStackParamList>>();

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

  return (
    <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
      <View>
        <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', letterSpacing: 0.5, textTransform: 'uppercase' }}>
          Super Admin
        </Text>
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text, marginTop: spacing[1] }}>
          System overview
        </Text>
      </View>

      <Disclaimer compact />

      <View style={{ flexDirection: 'row', gap: spacing[3], flexWrap: 'wrap' }}>
        <Card title="Elections">
          {cyclesQuery.isPending ? (
            <Text style={{ color: colors.textMuted }}>Loading…</Text>
          ) : cyclesQuery.isError ? (
            <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
              {normalizeApiError(cyclesQuery.error).message}
            </Text>
          ) : (
            <>
              <Text style={{ fontSize: typography.size['3xl'], fontWeight: '700', color: colors.text }}>
                {cyclesQuery.data?.length ?? 0}
              </Text>
              <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
                {cyclesQuery.data?.filter((c) => c.status === 'ACTIVE').length ?? 0} active
              </Text>
            </>
          )}
        </Card>

        <Card title="Pending voters">
          {queueQuery.isPending ? (
            <Text style={{ color: colors.textMuted }}>Loading…</Text>
          ) : queueQuery.isError ? (
            <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
              {normalizeApiError(queueQuery.error).message}
            </Text>
          ) : (
            <Text style={{ fontSize: typography.size['3xl'], fontWeight: '700', color: colors.text }}>
              {queueQuery.data?.totalElements ?? 0}
            </Text>
          )}
        </Card>

        <Card title="Turnout">
          <Text style={{ color: colors.textMuted, fontSize: typography.size.sm }}>
            Not available. The backend's votedCount is not yet implemented.
          </Text>
        </Card>
      </View>

      <SectionLink
        title="Elections"
        subtitle="See every election and close one early (irreversible)."
        onPress={() => navigation.navigate('Elections')}
      />
      <SectionLink
        title="Candidate list"
        subtitle="Approve or reject candidates."
        onPress={() => navigation.navigate('CandidateList')}
      />
      <SectionLink
        title="Candidate registration"
        subtitle="Register a candidate for an active office."
        onPress={() => navigation.navigate('CandidateRegistration')}
      />
      <SectionLink
        title="My assignments"
        subtitle="See your scope."
        onPress={() => navigation.navigate('Assignments')}
      />

      <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center', marginTop: spacing[4] }}>
        Support: {config.supportEmail}
      </Text>
    </ScrollView>
  );
}

function Card({ title, children }: { title: string; children: React.ReactNode }) {
  return (
    <View style={{ flex: 1, minWidth: 140, borderWidth: 1, borderColor: colors.border, borderRadius: radius.md, padding: spacing[3], backgroundColor: colors.surfaceRaised, gap: spacing[2] }}>
      <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, fontWeight: '600', letterSpacing: 0.5, textTransform: 'uppercase' }}>
        {title}
      </Text>
      {children}
    </View>
  );
}

function SectionLink({ title, subtitle, onPress }: { title: string; subtitle: string; onPress: () => void }) {
  return (
    <Pressable
      accessibilityRole="button"
      accessibilityLabel={`${title}. ${subtitle}`}
      onPress={onPress}
      style={({ pressed }) => ({
        borderWidth: 1,
        borderColor: colors.border,
        borderRadius: radius.md,
        padding: spacing[3],
        backgroundColor: pressed ? colors.surface : colors.surfaceRaised,
        flexDirection: 'row',
        justifyContent: 'space-between',
        alignItems: 'center',
        minHeight: 44,
      })}
    >
      <View style={{ flex: 1 }}>
        <Text style={{ fontWeight: '700', color: colors.text }}>{title}</Text>
        <Text style={{ color: colors.textMuted, fontSize: typography.size.xs, marginTop: 2 }}>{subtitle}</Text>
      </View>
      <Text style={{ color: colors.primary, fontWeight: '700' }}>→</Text>
    </Pressable>
  );
}