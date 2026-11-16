import React from 'react';
import { Pressable, ScrollView, Text } from 'react-native';
import type { OfficeOnBallot } from '../../../api/types.hub';
import { Icon } from '../../../components/Icon';
import { colors } from '../../../theme';
import { officeMeta } from '../officeMeta';

export function OfficeTabs({
  offices,
  votedIds,
  activeId,
  onChange,
}: {
  offices: OfficeOnBallot[];
  votedIds: Set<string>;
  activeId: string | null;
  onChange: (id: string) => void;
}) {
  return (
    <ScrollView horizontal showsHorizontalScrollIndicator={false} contentContainerStyle={{ gap: 8, paddingHorizontal: 16 }} style={{ flexGrow: 0 }}>
      {offices.map((o) => {
        const on = o.officeId === activeId;
        const voted = votedIds.has(o.officeId);
        const meta = officeMeta(o.officeType);
        return (
          <Pressable
            key={o.officeId}
            onPress={() => onChange(o.officeId)}
            accessibilityRole="tab"
            accessibilityState={{ selected: on }}
            accessibilityLabel={`${meta.label}${voted ? ', voted' : ''}`}
            style={{
              height: 40,
              paddingHorizontal: 14,
              borderRadius: 999,
              flexDirection: 'row',
              alignItems: 'center',
              gap: 6,
              backgroundColor: on ? colors.primary : colors.surfaceRaised,
            }}
          >
            <Icon name={voted ? 'check_circle' : meta.icon} size={16} color={on ? colors.textOnPrimary : voted ? colors.primary : colors.textMuted} />
            <Text style={{ color: on ? colors.textOnPrimary : colors.textMuted, fontSize: 13, fontWeight: '700' }}>{meta.short}</Text>
          </Pressable>
        );
      })}
    </ScrollView>
  );
}
