import React from 'react';
import { Pressable, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { colors } from '../theme';
import { Icon } from './Icon';

export interface TabItem<K extends string> {
  key: K;
  label: string;
  icon: string;
}

export function BottomTabBar<K extends string>({ tabs, active, onChange }: { tabs: TabItem<K>[]; active: K; onChange: (k: K) => void }) {
  const insets = useSafeAreaInsets();
  return (
    <View
      accessibilityRole="tablist"
      style={{
        flexDirection: 'row',
        justifyContent: 'space-around',
        paddingTop: 8,
        paddingBottom: Math.max(insets.bottom, 8),
        backgroundColor: 'rgba(13,21,19,0.96)',
        borderTopWidth: 1,
        borderTopColor: colors.border,
      }}
    >
      {tabs.map((t) => {
        const on = t.key === active;
        return (
          <Pressable
            key={t.key}
            onPress={() => onChange(t.key)}
            accessibilityRole="tab"
            accessibilityState={{ selected: on }}
            style={{ minWidth: 64, minHeight: 48, alignItems: 'center', justifyContent: 'center', gap: 2 }}
          >
            <View style={{ paddingHorizontal: 18, paddingVertical: 3, borderRadius: 999, backgroundColor: on ? colors.primarySubtle : 'transparent' }}>
              <Icon name={t.icon} size={24} color={on ? colors.primary : colors.textMuted} />
            </View>
            <Text style={{ fontSize: 11, fontWeight: on ? '700' : '600', color: on ? colors.primary : colors.textMuted }}>{t.label}</Text>
          </Pressable>
        );
      })}
    </View>
  );
}
