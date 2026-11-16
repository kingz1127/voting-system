import React from 'react';
import { Text, View } from 'react-native';
import { colors } from '../theme';
import { Icon } from './Icon';

/** Horizontal progress: done = check, current = filled ring, upcoming = dim. */
export function StepTrack({ labels, current }: { labels: string[]; current: number }) {
  return (
    <View style={{ flexDirection: 'row', alignItems: 'flex-start' }}>
      {labels.map((label, i) => {
        const done = i < current;
        const active = i === current;
        return (
          <React.Fragment key={label}>
            <View style={{ alignItems: 'center', width: 62 }}>
              <View
                style={{
                  width: 28,
                  height: 28,
                  borderRadius: 14,
                  alignItems: 'center',
                  justifyContent: 'center',
                  backgroundColor: done ? colors.primaryContainer : active ? colors.surfaceHigh : colors.surfaceLowest,
                  borderWidth: active ? 2 : 0,
                  borderColor: colors.primary,
                }}
              >
                {done ? (
                  <Icon name="check" size={16} color={colors.textOnContainer} />
                ) : (
                  <Text style={{ color: active ? colors.primary : colors.textDisabled, fontSize: 12, fontWeight: '700' }}>{i + 1}</Text>
                )}
              </View>
              <Text
                numberOfLines={1}
                style={{ marginTop: 4, fontSize: 10, fontWeight: '600', color: active || done ? colors.text : colors.textDisabled }}
              >
                {label}
              </Text>
            </View>
            {i < labels.length - 1 && (
              <View style={{ flex: 1, height: 2, marginTop: 13, borderRadius: 1, backgroundColor: done ? colors.primaryContainer : colors.border }} />
            )}
          </React.Fragment>
        );
      })}
    </View>
  );
}
