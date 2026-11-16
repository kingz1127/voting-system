import React from 'react';
import { Text, View } from 'react-native';
import type { TurnoutStatsResponse } from '../../../api/types.hub';
import { Icon } from '../../../components/Icon';
import { colors } from '../../../theme';
import { formatNumber, percent } from '../../../utils/format';

function Tile({ title, icon, children }: { title: string; icon: string; children: React.ReactNode }) {
  return (
    <View style={{ flex: 1, padding: 14, gap: 8, borderRadius: 14, backgroundColor: colors.surfaceRaised }}>
      <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
        <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '700', letterSpacing: 0.6, textTransform: 'uppercase' }}>{title}</Text>
        <Icon name={icon} size={18} color={colors.primary} />
      </View>
      {children}
    </View>
  );
}

export function TurnoutTiles({ stats }: { stats: TurnoutStatsResponse }) {
  const pct = percent(stats.votedCount, stats.approvedCount);
  return (
    <View style={{ flexDirection: 'row', gap: 10 }}>
      <Tile title={stats.lga ? `${stats.lga} turnout` : 'Turnout'} icon="groups">
        <Text style={{ color: colors.text, fontSize: 24, fontWeight: '800' }}>{pct}%</Text>
        <View style={{ height: 6, borderRadius: 3, backgroundColor: colors.surfaceHighest, overflow: 'hidden' }}>
          <View style={{ width: `${pct}%`, height: '100%', backgroundColor: colors.primary, borderRadius: 3 }} />
        </View>
        <Text style={{ color: colors.textMuted, fontSize: 12 }}>
          {formatNumber(stats.votedCount)} of {formatNumber(stats.approvedCount)} approved
        </Text>
      </Tile>
      <Tile title="Registered" icon="how_to_reg">
        <Text style={{ color: colors.text, fontSize: 24, fontWeight: '800' }}>{formatNumber(stats.registeredCount)}</Text>
        <Text style={{ color: colors.textMuted, fontSize: 12 }}>{formatNumber(stats.approvedCount)} approved to vote</Text>
      </Tile>
    </View>
  );
}
