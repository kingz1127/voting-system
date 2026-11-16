import React from 'react';
import { Text, View } from 'react-native';
import type { ElectionCycleResponse } from '../../../api/types.hub';
import { Icon } from '../../../components/Icon';
import { useCountdown } from '../../../hooks/useCountdown';
import { colors } from '../../../theme';
import { formatDateTime } from '../../../utils/format';

function Tile({ value, label, tone }: { value: number; label: string; tone: string }) {
  return (
    <View style={{ flex: 1, alignItems: 'center', paddingVertical: 10, borderRadius: 10, backgroundColor: colors.surfaceHigh }}>
      <Text accessibilityLabel={`${value} ${label}`} style={{ color: tone, fontSize: 28, fontWeight: '800', fontVariant: ['tabular-nums'] }}>
        {String(value).padStart(2, '0')}
      </Text>
      <Text style={{ color: colors.textMuted, fontSize: 10, fontWeight: '600', textTransform: 'uppercase' }}>{label}</Text>
    </View>
  );
}

const PILL = {
  ACTIVE: { label: 'LIVE', fg: colors.primary, bg: colors.successSubtle },
  SCHEDULED: { label: 'UPCOMING', fg: colors.secondary, bg: colors.warningSubtle },
  CLOSED: { label: 'CLOSED', fg: colors.textMuted, bg: colors.surfaceHigh },
} as const;

export function ElectionCountdown({ cycle }: { cycle: ElectionCycleResponse }) {
  const active = cycle.status === 'ACTIVE';
  const target = cycle.status === 'CLOSED' ? null : active ? cycle.endDateTime : cycle.startDateTime;
  const c = useCountdown(target);
  const pill = PILL[cycle.status];

  return (
    <View style={{ padding: 16, gap: 12, borderRadius: 16, backgroundColor: colors.surfaceRaised }}>
      <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between' }}>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <Icon name="event" size={22} color={colors.secondary} />
          <Text style={{ color: colors.text, fontSize: 17, fontWeight: '700' }}>{cycle.year} Elections</Text>
        </View>
        <View style={{ paddingHorizontal: 10, paddingVertical: 3, borderRadius: 999, backgroundColor: pill.bg }}>
          <Text style={{ color: pill.fg, fontSize: 11, fontWeight: '800', letterSpacing: 0.8 }}>{pill.label}</Text>
        </View>
      </View>

      {target ? (
        <>
          <Text style={{ color: colors.textMuted, fontSize: 12 }}>{active ? 'Voting closes in' : 'Voting opens in'}</Text>
          <View style={{ flexDirection: 'row', gap: 8 }}>
            <Tile value={c.days} label="Days" tone={colors.primary} />
            <Tile value={c.hours} label="Hours" tone={colors.text} />
            <Tile value={c.minutes} label="Mins" tone={colors.text} />
            <Tile value={c.seconds} label="Secs" tone={colors.tertiary} />
          </View>
          <Text style={{ color: colors.textMuted, fontSize: 12 }}>
            {active ? `Closes ${formatDateTime(cycle.endDateTime)}` : `Opens ${formatDateTime(cycle.startDateTime)}`}
          </Text>
          {c.done && <Text style={{ color: colors.secondary, fontSize: 12 }}>Time is up. Pull down to refresh the status.</Text>}
        </>
      ) : (
        <View style={{ gap: 4 }}>
          <Text style={{ color: colors.text, fontSize: 14, fontWeight: '600' }}>Voting closed {formatDateTime(cycle.closedAt ?? cycle.endDateTime)}</Text>
          {cycle.closureKind === 'FORCED' && !!cycle.closeReason && (
            <Text style={{ color: colors.textMuted, fontSize: 13 }}>Closed early: {cycle.closeReason}</Text>
          )}
        </View>
      )}
    </View>
  );
}
