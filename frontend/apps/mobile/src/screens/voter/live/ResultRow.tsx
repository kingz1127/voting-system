import React, { useEffect } from 'react';
import { Text, View } from 'react-native';
import Animated, { useAnimatedStyle, useReducedMotion, useSharedValue, withTiming } from 'react-native-reanimated';
import { Icon } from '../../../components/Icon';
import { RemoteImage } from '../../../components/RemoteImage';
import { colors, radius } from '../../../theme';
import { formatNumber, initials } from '../../../utils/format';

const BAR = [colors.primary, colors.secondary, colors.tertiaryContainer, colors.borderStrong];

export function ResultRow({
  rank,
  name,
  partyAbbr,
  photoRef,
  count,
  share,
  leading,
}: {
  rank: number;
  name: string;
  partyAbbr?: string;
  photoRef?: string | null;
  count: number;
  share: number;
  leading: boolean;
}) {
  const reduce = useReducedMotion();
  const w = useSharedValue(0);
  useEffect(() => {
    w.value = reduce ? share : withTiming(share, { duration: 600 });
  }, [share, reduce, w]);
  const bar = useAnimatedStyle(() => ({ width: `${Math.max(0, Math.min(100, w.value))}%` }));
  const tone = BAR[Math.min(rank - 1, BAR.length - 1)];

  return (
    <View
      accessible
      accessibilityLabel={`${rank}. ${name}${partyAbbr ? `, ${partyAbbr}` : ''}, ${formatNumber(count)} votes, ${share} percent${leading ? ', leading' : ''}`}
      style={{ padding: 14, gap: 10, borderRadius: radius.xl, backgroundColor: colors.surfaceRaised, borderWidth: leading ? 1 : 0, borderColor: colors.primary }}
    >
      <View style={{ flexDirection: 'row', alignItems: 'center', gap: 12 }}>
        <View>
          <RemoteImage uri={photoRef} size={48} radius={24} fallback={initials(name)} />
          <View style={{ position: 'absolute', right: -4, bottom: -4, minWidth: 22, height: 22, borderRadius: 11, paddingHorizontal: 5, alignItems: 'center', justifyContent: 'center', backgroundColor: leading ? colors.primary : colors.surfaceHighest }}>
            <Text style={{ color: leading ? colors.textOnPrimary : colors.text, fontSize: 11, fontWeight: '800' }}>{rank}</Text>
          </View>
        </View>
        <View style={{ flex: 1, minWidth: 0, gap: 4 }}>
          <Text numberOfLines={1} style={{ color: colors.text, fontSize: 16, fontWeight: '700' }}>{name}</Text>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
            {!!partyAbbr && (
              <View style={{ paddingHorizontal: 8, paddingVertical: 2, borderRadius: 5, backgroundColor: colors.surfaceHighest }}>
                <Text style={{ color: tone === colors.borderStrong ? colors.textMuted : tone, fontSize: 11, fontWeight: '800' }}>{partyAbbr}</Text>
              </View>
            )}
            {leading && (
              <View style={{ flexDirection: 'row', alignItems: 'center', gap: 2 }}>
                <Icon name="stars" size={14} color={colors.secondary} />
                <Text style={{ color: colors.secondary, fontSize: 11, fontWeight: '700' }}>Leading</Text>
              </View>
            )}
          </View>
        </View>
        <View style={{ alignItems: 'flex-end' }}>
          <Text style={{ color: leading ? colors.primary : colors.text, fontSize: 20, fontWeight: '800', fontVariant: ['tabular-nums'] }}>{share}%</Text>
          <Text style={{ color: colors.textMuted, fontSize: 12, fontVariant: ['tabular-nums'] }}>{formatNumber(count)} votes</Text>
        </View>
      </View>
      <View style={{ height: leading ? 10 : 8, borderRadius: 5, backgroundColor: colors.surfaceHighest, overflow: 'hidden' }}>
        <Animated.View style={[{ height: '100%', borderRadius: 5, backgroundColor: tone }, bar]} />
      </View>
    </View>
  );
}
