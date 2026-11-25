import React, { useCallback, useEffect, useState } from 'react';
import { RefreshControl, ScrollView, Text, View } from 'react-native';
import { electionAdminApi } from '../../api/electionAdminApi';
import { normalizeApiError } from '../../api/client';
import type { ElectionCycleResponse } from '../../api/types.hub';
import { ActionButton } from '../../components/ActionButton';
import { Notice } from '../../components/AuthScaffold';
import { Icon } from '../../components/Icon';
import { ScreenBackground } from '../../components/ScreenBackground';
import { SectionError } from '../../components/SectionError';
import { Skeleton } from '../../components/Skeleton';
import { colors, radius } from '../../theme';
import { formatDateTime } from '../../utils/format';
import { ForceCloseSheet } from './ForceCloseSheet';

const ORDER = { ACTIVE: 0, SCHEDULED: 1, CLOSED: 2 } as const;

function pill(c: ElectionCycleResponse) {
  if (c.status === 'CLOSED' && c.closureKind === 'FORCED') return { label: 'FORCE-CLOSED', fg: colors.danger, bg: colors.dangerSubtle };
  if (c.status === 'ACTIVE') return { label: 'LIVE', fg: colors.primary, bg: colors.successSubtle };
  if (c.status === 'SCHEDULED') return { label: 'UPCOMING', fg: colors.secondary, bg: colors.warningSubtle };
  return { label: 'CLOSED', fg: colors.textMuted, bg: colors.surfaceHigh };
}

export function ElectionsScreen() {
  const [cycles, setCycles] = useState<ElectionCycleResponse[] | null>(null);
  const [error, setError] = useState<string | null>(null);
  const [refreshing, setRefreshing] = useState(false);
  const [closing, setClosing] = useState<ElectionCycleResponse | null>(null);

  const load = useCallback(async (isRefresh = false) => {
    if (isRefresh) setRefreshing(true);
    try {
      const list = await electionAdminApi.list();
      setCycles([...list].sort((a, b) => ORDER[a.status] - ORDER[b.status] || b.year - a.year));
      setError(null);
    } catch (e) {
      setError(normalizeApiError(e).message);
    } finally {
      setRefreshing(false);
    }
  }, []);

  useEffect(() => {
    void load();
  }, [load]);

  return (
    <ScreenBackground>
      <ScrollView
        contentContainerStyle={{ padding: 16, gap: 14, paddingBottom: 40 }}
        refreshControl={<RefreshControl refreshing={refreshing} onRefresh={() => void load(true)} tintColor={colors.primary} colors={[colors.primary]} progressBackgroundColor={colors.surfaceHigh} />}
      >
        {cycles === null && !error && (
          <>
            <Skeleton height={120} radius={16} />
            <Skeleton height={120} radius={16} />
          </>
        )}
        {!!error && <SectionError message={error} onRetry={() => void load()} />}
        {cycles && cycles.length === 0 && <Notice icon="event_busy">No elections exist yet.</Notice>}

        {cycles?.map((c) => {
          const p = pill(c);
          return (
            <View key={c.id} style={{ padding: 16, gap: 10, borderRadius: radius.xl, backgroundColor: colors.surfaceRaised }}>
              <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
                <Text style={{ color: colors.text, fontSize: 20, fontWeight: '800' }}>{c.year} Elections</Text>
                <View style={{ paddingHorizontal: 10, paddingVertical: 3, borderRadius: 999, backgroundColor: p.bg }}>
                  <Text style={{ color: p.fg, fontSize: 11, fontWeight: '800', letterSpacing: 0.8 }}>{p.label}</Text>
                </View>
              </View>
              <Text style={{ color: colors.textMuted, fontSize: 13 }}>
                {formatDateTime(c.startDateTime)} to {formatDateTime(c.endDateTime)}
              </Text>

              {c.status === 'CLOSED' && (
                <Text style={{ color: c.closureKind === 'FORCED' ? colors.danger : colors.textMuted, fontSize: 13, lineHeight: 19 }}>
                  {c.closureKind === 'FORCED'
                    ? `Force-closed ${formatDateTime(c.closedAt ?? c.endDateTime)}${c.closeReason ? `: ${c.closeReason}` : ''}. Votes, tally, live results and candidates were withdrawn.`
                    : `Closed ${formatDateTime(c.closedAt ?? c.endDateTime)} at its end time. Results stay public for 7 days.`}
                </Text>
              )}

              {c.status !== 'CLOSED' && (
                <ActionButton tone="ghost" label="Close early…" icon="warning" onPress={() => setClosing(c)} />
              )}
            </View>
          );
        })}

        <View style={{ flexDirection: 'row', gap: 8 }}>
          <Icon name="info" size={14} color={colors.textDisabled} style={{ marginTop: 2 }} />
          <Text style={{ flex: 1, color: colors.textDisabled, fontSize: 11, lineHeight: 16 }}>
            Elections close by themselves at their end time and keep their results. "Close early" is for a compromised election only: it wipes
            everything and cannot be reversed.
          </Text>
        </View>
      </ScrollView>

      {closing && (
        <ForceCloseSheet
          cycle={closing}
          visible
          onDismiss={() => setClosing(null)}
          onClosed={() => {
            setClosing(null);
            void load();
          }}
        />
      )}
    </ScreenBackground>
  );
}
