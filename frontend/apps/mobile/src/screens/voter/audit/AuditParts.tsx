import React from 'react';
import { Text, View } from 'react-native';
import { Icon } from '../../../components/Icon';
import { colors, radius } from '../../../theme';

export function Card({ title, icon, children }: { title: string; icon: string; children: React.ReactNode }) {
  return (
    <View style={{ padding: 16, gap: 12, borderRadius: radius.xl, backgroundColor: colors.surfaceRaised }}>
      <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
        <Icon name={icon} size={20} color={colors.primary} />
        <Text style={{ color: colors.text, fontSize: 16, fontWeight: '700', flex: 1 }}>{title}</Text>
      </View>
      {children}
    </View>
  );
}

type Tone = 'good' | 'bad' | 'neutral' | 'wait';
const TONE: Record<Tone, { fg: string; icon: string }> = {
  good: { fg: colors.primary, icon: 'check_circle' },
  bad: { fg: colors.danger, icon: 'gpp_bad' },
  neutral: { fg: colors.textMuted, icon: 'remove_circle_outline' },
  wait: { fg: colors.secondary, icon: 'hourglass_top' },
};

/** One check result: a tinted icon, a bold line and an explanation. */
export function ResultRow({ tone, title, detail }: { tone: Tone; title: string; detail?: string }) {
  const t = TONE[tone];
  return (
    <View accessible accessibilityLabel={`${title}. ${detail ?? ''}`} style={{ flexDirection: 'row', gap: 10 }}>
      <Icon name={t.icon} size={20} color={t.fg} style={{ marginTop: 1 }} />
      <View style={{ flex: 1, gap: 2 }}>
        <Text style={{ color: t.fg, fontSize: 14, fontWeight: '700' }}>{title}</Text>
        {!!detail && <Text style={{ color: colors.textMuted, fontSize: 13, lineHeight: 19 }}>{detail}</Text>}
      </View>
    </View>
  );
}

export function Stat({ label, value }: { label: string; value: string }) {
  return (
    <View style={{ flex: 1, gap: 2 }}>
      <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '700', letterSpacing: 0.6, textTransform: 'uppercase' }}>{label}</Text>
      <Text style={{ color: colors.text, fontSize: 18, fontWeight: '800', fontVariant: ['tabular-nums'] }}>{value}</Text>
    </View>
  );
}
