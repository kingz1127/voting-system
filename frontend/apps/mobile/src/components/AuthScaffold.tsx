import React from 'react';
import { KeyboardAvoidingView, Platform, Pressable, ScrollView, Text, View } from 'react-native';
import Animated, { FadeInDown, useReducedMotion } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { ScreenBackground } from './ScreenBackground';
import { StepTrack } from './StepTrack';
import { Icon } from './Icon';
import { colors } from '../theme';

export function AuthScaffold({
  title,
  subtitle,
  icon,
  onBack,
  track,
  children,
  footer,
}: {
  title: string;
  subtitle?: string;
  icon?: string;
  onBack?: () => void;
  track?: { labels: string[]; current: number };
  children: React.ReactNode;
  footer?: React.ReactNode;
}) {
  const insets = useSafeAreaInsets();
  const reduce = useReducedMotion();
  return (
    <ScreenBackground grid>
      <KeyboardAvoidingView behavior={Platform.OS === 'ios' ? 'padding' : undefined} style={{ flex: 1 }}>
        <ScrollView
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}
          contentContainerStyle={{ flexGrow: 1, paddingTop: insets.top + 8, paddingBottom: insets.bottom + 24, paddingHorizontal: 16 }}
        >
          <View style={{ height: 44, justifyContent: 'center' }}>
            {onBack && (
              <Pressable
                onPress={onBack}
                hitSlop={10}
                accessibilityRole="button"
                accessibilityLabel="Back"
                style={{ width: 40, height: 40, borderRadius: 20, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}
              >
                <Icon name="arrow_back" size={20} color={colors.text} />
              </Pressable>
            )}
          </View>

          <Animated.View entering={reduce ? undefined : FadeInDown.duration(300)} style={{ gap: 16 }}>
            <View style={{ gap: 6, paddingTop: 4 }}>
              {icon && (
                <View style={{ width: 52, height: 52, borderRadius: 26, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center', marginBottom: 6 }}>
                  <Icon name={icon} size={26} color={colors.primary} />
                </View>
              )}
              <Text style={{ color: colors.text, fontSize: 24, lineHeight: 30, fontWeight: '700' }}>{title}</Text>
              {!!subtitle && <Text style={{ color: colors.textMuted, fontSize: 14, lineHeight: 20 }}>{subtitle}</Text>}
            </View>

            {track && <StepTrack labels={track.labels} current={track.current} />}

            {children}
          </Animated.View>

          {footer && <View style={{ marginTop: 20, alignItems: 'center' }}>{footer}</View>}
        </ScrollView>
      </KeyboardAvoidingView>
    </ScreenBackground>
  );
}

/** Rounded translucent card used for forms and notices. */
export function GlassCard({ children, tone = 'default' }: { children: React.ReactNode; tone?: 'default' | 'danger' | 'success' | 'info' }) {
  const bg = { default: 'rgba(25,33,31,0.85)', danger: colors.dangerSubtle, success: colors.successSubtle, info: colors.surface }[tone];
  return <View style={{ padding: 18, gap: 14, borderRadius: 16, backgroundColor: bg }}>{children}</View>;
}

export function Notice({ icon = 'info', tone = 'info', children }: { icon?: string; tone?: 'danger' | 'success' | 'info'; children: React.ReactNode }) {
  const fg = tone === 'danger' ? colors.danger : tone === 'success' ? colors.success : colors.secondary;
  const bg = tone === 'danger' ? colors.dangerSubtle : tone === 'success' ? colors.successSubtle : colors.warningSubtle;
  return (
    <View accessibilityRole={tone === 'danger' ? 'alert' : undefined} style={{ flexDirection: 'row', gap: 10, padding: 12, borderRadius: 10, backgroundColor: bg }}>
      <Icon name={icon} size={18} color={fg} />
      <Text style={{ flex: 1, color: tone === 'info' ? colors.textMuted : fg, fontSize: 13, lineHeight: 19 }}>{children}</Text>
    </View>
  );
}
