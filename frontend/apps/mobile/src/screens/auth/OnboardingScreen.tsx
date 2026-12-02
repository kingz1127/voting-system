// import React, { useEffect, useRef, useState } from 'react';
// import { Pressable, Text, View, useWindowDimensions, type ViewToken } from 'react-native';
// import Animated, {
//   Easing,
//   interpolate,
//   useAnimatedScrollHandler,
//   useAnimatedStyle,
//   useReducedMotion,
//   useSharedValue,
//   withRepeat,
//   withTiming,
//   type SharedValue,
// } from 'react-native-reanimated';
// import { useSafeAreaInsets } from 'react-native-safe-area-context';
// import type { NativeStackScreenProps } from '@react-navigation/native-stack';
// import { ScreenBackground } from '../../components/ScreenBackground';
// import { ActionButton } from '../../components/ActionButton';
// import { Icon } from '../../components/Icon';
// import { colors, radius } from '../../theme';
// import { onboardingFlag } from '../../services/secureStorage';
// import type { AuthStackParamList } from '../../navigation/AuthStack';
//
// type Props = NativeStackScreenProps<AuthStackParamList, 'Onboarding'>;
//
// const SLIDES = [
//   {
//     key: 'identity',
//     icon: 'fingerprint',
//     tint: colors.secondary,
//     chip: 'BIOMETRIC IDENTITY',
//     title: 'Civic Identity & Accreditation',
//     desc: 'Register with your App Identity Number (AIN) and verify your voter credentials from your district.',
//   },
//   {
//     key: 'ballot',
//     icon: 'how_to_vote',
//     tint: colors.primary,
//     chip: 'ENCRYPTED BALLOTS',
//     title: 'Ballot Integrity & Secrecy',
//     desc: 'Vote across Presidential, Senate, House of Representatives and Gubernatorial contests. Choices are encrypted before they are stored.',
//   },
//   {
//     key: 'results',
//     icon: 'receipt_long',
//     tint: colors.tertiary,
//     chip: 'AUDITABLE TALLY',
//     title: 'Receipt & Live Results',
//     desc: 'Get a receipt for your ballot and follow live tallies, backed by a hash-chained audit trail.',
//   },
// ] as const;
//
// const HIGHLIGHTS = [
//   { icon: 'enhanced_encryption', tint: colors.primary, title: 'AES-256-GCM encryption', sub: 'Every ballot is encrypted before storage' },
//   { icon: 'link', tint: colors.secondary, title: 'Hash-chained tally', sub: 'SHA-256 chain you can audit' },
//   { icon: 'visibility_off', tint: colors.tertiary, title: 'Votes unlinked from voters', sub: 'Your identity is not stored with your choice' },
// ];
//
// function Emblem({ icon, tint }: { icon: string; tint: string }) {
//   const reduce = useReducedMotion();
//   const pulse = useSharedValue(0);
//   useEffect(() => {
//     if (reduce) return;
//     pulse.value = withRepeat(withTiming(1, { duration: 2200, easing: Easing.out(Easing.quad) }), -1);
//   }, [reduce, pulse]);
//   const ring = useAnimatedStyle(() => ({
//     opacity: 0.35 * (1 - pulse.value),
//     transform: [{ scale: 1 + pulse.value * 0.45 }],
//   }));
//   return (
//     <View style={{ width: 150, height: 150, alignItems: 'center', justifyContent: 'center' }}>
//       <Animated.View
//         style={[{ position: 'absolute', width: 130, height: 130, borderRadius: 65, backgroundColor: colors.primary }, ring]}
//       />
//       <View style={{ width: 128, height: 128, borderRadius: 64, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
//         <View style={{ width: 96, height: 96, borderRadius: 48, backgroundColor: colors.surfaceLowest, alignItems: 'center', justifyContent: 'center' }}>
//           <View style={{ flexDirection: 'row', gap: 4, marginBottom: 6 }}>
//             <View style={{ width: 6, height: 12, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
//             <View style={{ width: 6, height: 12, borderRadius: 1, backgroundColor: colors.textOnContainer }} />
//             <View style={{ width: 6, height: 12, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
//           </View>
//           <Icon name={icon} size={34} color={tint} />
//         </View>
//       </View>
//       <View style={{ position: 'absolute', right: 8, bottom: 8, backgroundColor: colors.surfaceHighest, padding: 6, borderRadius: 999 }}>
//         <Icon name="verified_user" size={16} color={colors.secondary} />
//       </View>
//     </View>
//   );
// }
//
// function Dot({ index, x, width }: { index: number; x: SharedValue<number>; width: number }) {
//   const style = useAnimatedStyle(() => {
//     const input = [(index - 1) * width, index * width, (index + 1) * width];
//     return {
//       width: interpolate(x.value, input, [8, 32, 8], 'clamp'),
//       opacity: interpolate(x.value, input, [0.45, 1, 0.45], 'clamp'),
//     };
//   });
//   return <Animated.View style={[{ height: 8, borderRadius: 4, backgroundColor: colors.primary }, style]} />;
// }
//
// export function OnboardingScreen({ navigation }: Props) {
//   const { width } = useWindowDimensions();
//   const insets = useSafeAreaInsets();
//   const listRef = useRef<Animated.FlatList<(typeof SLIDES)[number]>>(null);
//   const x = useSharedValue(0);
//   const [index, setIndex] = useState(0);
//   const last = index === SLIDES.length - 1;
//
//   const onScroll = useAnimatedScrollHandler((e) => {
//     x.value = e.contentOffset.x;
//   });
//   const onViewable = useRef(({ viewableItems }: { viewableItems: ViewToken[] }) => {
//     const i = viewableItems[0]?.index;
//     if (typeof i === 'number') setIndex(i);
//   }).current;
//
//   async function finish() {
//     await onboardingFlag.markSeen().catch(() => undefined);
//     navigation.replace('VoterLogin');
//   }
//
//   function next() {
//     if (last) {
//       finish();
//       return;
//     }
//     listRef.current?.scrollToIndex({ index: index + 1, animated: true });
//   }
//
//   return (
//     <ScreenBackground grid>
//       <View style={{ flex: 1, paddingTop: insets.top + 8, paddingBottom: insets.bottom + 12 }}>
//         {/* Top bar */}
//         <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 16 }}>
//           <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8, backgroundColor: colors.surfaceHigh, paddingHorizontal: 12, paddingVertical: 6, borderRadius: 999 }}>
//             <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: colors.primary }} />
//             <Text style={{ color: colors.primary, fontSize: 11, fontWeight: '700', letterSpacing: 0.8 }}>
//               STEP {String(index + 1).padStart(2, '0')} / {String(SLIDES.length).padStart(2, '0')}
//             </Text>
//           </View>
//           {!last && (
//             <Pressable hitSlop={10} onPress={finish} accessibilityRole="button">
//               <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>Skip intro</Text>
//             </Pressable>
//           )}
//         </View>
//
//         {/* Slides */}
//         <Animated.FlatList
//           ref={listRef}
//           data={SLIDES}
//           keyExtractor={(s) => s.key}
//           horizontal
//           pagingEnabled
//           showsHorizontalScrollIndicator={false}
//           onScroll={onScroll}
//           scrollEventThrottle={16}
//           onViewableItemsChanged={onViewable}
//           viewabilityConfig={{ itemVisiblePercentThreshold: 60 }}
//           style={{ flexGrow: 0, marginTop: 8 }}
//           renderItem={({ item }) => (
//             <View style={{ width, alignItems: 'center', paddingHorizontal: 24 }}>
//               <View
//                 style={{
//                   width: '100%',
//                   maxWidth: 360,
//                   paddingVertical: 20,
//                   alignItems: 'center',
//                   borderRadius: 20,
//                   backgroundColor: 'rgba(21,29,27,0.9)',
//                 }}
//               >
//                 <Emblem icon={item.icon} tint={item.tint} />
//                 <View style={{ marginTop: 14, flexDirection: 'row', alignItems: 'center', gap: 6, backgroundColor: colors.surfaceRaised, paddingHorizontal: 12, paddingVertical: 4, borderRadius: 999 }}>
//                   <Icon name="security" size={13} color={colors.primary} />
//                   <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '600', letterSpacing: 0.8 }}>{item.chip}</Text>
//                 </View>
//               </View>
//               <Text style={{ marginTop: 18, color: colors.text, fontSize: 24, lineHeight: 32, fontWeight: '700', textAlign: 'center' }}>
//                 {item.title}
//               </Text>
//               <Text style={{ marginTop: 8, color: colors.textMuted, fontSize: 14, lineHeight: 21, textAlign: 'center', maxWidth: 320, minHeight: 63 }}>
//                 {item.desc}
//               </Text>
//             </View>
//           )}
//         />
//
//         {/* Dots */}
//         <View style={{ flexDirection: 'row', alignSelf: 'center', gap: 8, marginTop: 12 }}>
//           {SLIDES.map((s, i) => (
//             <Dot key={s.key} index={i} x={x} width={width} />
//           ))}
//         </View>
//
//         {/* Highlights */}
//         <View style={{ paddingHorizontal: 24, marginTop: 18, gap: 8 }}>
//           {HIGHLIGHTS.map((h) => (
//             <View key={h.title} style={{ flexDirection: 'row', alignItems: 'center', gap: 12, padding: 12, borderRadius: radius.lg, backgroundColor: colors.surface }}>
//               <View style={{ width: 32, height: 32, borderRadius: 8, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
//                 <Icon name={h.icon} size={18} color={h.tint} />
//               </View>
//               <View style={{ flex: 1 }}>
//                 <Text style={{ color: colors.text, fontSize: 14, fontWeight: '600' }}>{h.title}</Text>
//                 <Text style={{ color: colors.textMuted, fontSize: 12 }}>{h.sub}</Text>
//               </View>
//             </View>
//           ))}
//         </View>
//
//         <View style={{ flex: 1 }} />
//
//         {/* Actions */}
//         <View style={{ paddingHorizontal: 24, gap: 6 }}>
//           <ActionButton label={last ? 'Get Started' : 'Continue'} trailingIcon="arrow_forward" onPress={next} />
//           <Pressable
//             onPress={finish}
//             accessibilityRole="button"
//             style={{ minHeight: 44, alignItems: 'center', justifyContent: 'center', flexDirection: 'row', gap: 4 }}
//           >
//             <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>Already have an account?</Text>
//             <Text style={{ color: colors.primary, fontSize: 13, fontWeight: '700', textDecorationLine: 'underline' }}>Sign In</Text>
//           </Pressable>
//           <Text style={{ color: colors.textDisabled, fontSize: 11, textAlign: 'center' }}>
//             Civic demo project. Not affiliated with INEC.
//           </Text>
//         </View>
//       </View>
//     </ScreenBackground>
//   );
// }


import React, { useEffect, useRef, useState } from 'react';
import { Pressable, Text, View, useWindowDimensions, type ViewToken } from 'react-native';
import Animated, {
  Easing,
  interpolate,
  useAnimatedScrollHandler,
  useAnimatedStyle,
  useReducedMotion,
  useSharedValue,
  withRepeat,
  withTiming,
  type SharedValue,
} from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { ScreenBackground } from '../../components/ScreenBackground';
import { ActionButton } from '../../components/ActionButton';
import { Icon } from '../../components/Icon';
import { colors } from '../../theme';
import { onboardingFlag } from '../../services/secureStorage';
import type { AuthStackParamList } from '../../navigation/AuthStack';

type Props = NativeStackScreenProps<AuthStackParamList, 'Onboarding'>;

const SLIDES = [
  {
    key: 'identity',
    icon: 'fingerprint',
    tint: colors.secondary,
    chip: 'BIOMETRIC IDENTITY',
    title: 'Civic Identity & Accreditation',
    desc: 'Register with your App Identity Number (AIN) and verify your voter credentials from your district.',
  },
  {
    key: 'ballot',
    icon: 'how_to_vote',
    tint: colors.primary,
    chip: 'ENCRYPTED BALLOTS',
    title: 'Ballot Integrity & Secrecy',
    desc: 'Vote across Presidential, Senate, House of Representatives and Gubernatorial contests. Choices are encrypted before they are stored.',
  },
  {
    key: 'results',
    icon: 'receipt_long',
    tint: colors.tertiary,
    chip: 'AUDITABLE TALLY',
    title: 'Receipt & Live Results',
    desc: 'Get a receipt for your ballot and follow live tallies, backed by a hash-chained audit trail.',
  },
] as const;

function Emblem({ icon, tint }: { icon: string; tint: string }) {
  const reduce = useReducedMotion();
  const pulse = useSharedValue(0);
  useEffect(() => {
    if (reduce) return;
    pulse.value = withRepeat(withTiming(1, { duration: 2200, easing: Easing.out(Easing.quad) }), -1);
  }, [reduce, pulse]);
  const ring = useAnimatedStyle(() => ({
    opacity: 0.35 * (1 - pulse.value),
    transform: [{ scale: 1 + pulse.value * 0.45 }],
  }));
  return (
    <View style={{ width: 150, height: 150, alignItems: 'center', justifyContent: 'center' }}>
      <Animated.View
        style={[{ position: 'absolute', width: 130, height: 130, borderRadius: 65, backgroundColor: colors.primary }, ring]}
      />
      <View style={{ width: 128, height: 128, borderRadius: 64, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
        <View style={{ width: 96, height: 96, borderRadius: 48, backgroundColor: colors.surfaceLowest, alignItems: 'center', justifyContent: 'center' }}>
          <View style={{ flexDirection: 'row', gap: 4, marginBottom: 6 }}>
            <View style={{ width: 6, height: 12, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
            <View style={{ width: 6, height: 12, borderRadius: 1, backgroundColor: colors.textOnContainer }} />
            <View style={{ width: 6, height: 12, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
          </View>
          <Icon name={icon} size={34} color={tint} />
        </View>
      </View>
      <View style={{ position: 'absolute', right: 8, bottom: 8, backgroundColor: colors.surfaceHighest, padding: 6, borderRadius: 999 }}>
        <Icon name="verified_user" size={16} color={colors.secondary} />
      </View>
    </View>
  );
}

function Dot({ index, x, width }: { index: number; x: SharedValue<number>; width: number }) {
  const style = useAnimatedStyle(() => {
    const input = [(index - 1) * width, index * width, (index + 1) * width];
    return {
      width: interpolate(x.value, input, [8, 32, 8], 'clamp'),
      opacity: interpolate(x.value, input, [0.45, 1, 0.45], 'clamp'),
    };
  });
  return <Animated.View style={[{ height: 8, borderRadius: 4, backgroundColor: colors.primary }, style]} />;
}

export function OnboardingScreen({ navigation }: Props) {
  const { width } = useWindowDimensions();
  const insets = useSafeAreaInsets();
  const listRef = useRef<Animated.FlatList<(typeof SLIDES)[number]>>(null);
  const x = useSharedValue(0);
  const [index, setIndex] = useState(0);
  const last = index === SLIDES.length - 1;

  const onScroll = useAnimatedScrollHandler((e) => {
    x.value = e.contentOffset.x;
  });
  const onViewable = useRef(({ viewableItems }: { viewableItems: ViewToken[] }) => {
    const i = viewableItems[0]?.index;
    if (typeof i === 'number') setIndex(i);
  }).current;

  async function finish() {
    await onboardingFlag.markSeen().catch(() => undefined);
    navigation.replace('VoterLogin');
  }

  function next() {
    if (last) {
      finish();
      return;
    }
    listRef.current?.scrollToIndex({ index: index + 1, animated: true });
  }

  return (
    <ScreenBackground grid>
      <View style={{ flex: 1, paddingTop: insets.top + 8, paddingBottom: insets.bottom + 12 }}>
        {/* Top bar */}
        <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 16 }}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8, backgroundColor: colors.surfaceHigh, paddingHorizontal: 12, paddingVertical: 6, borderRadius: 999 }}>
            <View style={{ width: 8, height: 8, borderRadius: 4, backgroundColor: colors.primary }} />
            <Text style={{ color: colors.primary, fontSize: 11, fontWeight: '700', letterSpacing: 0.8 }}>
              STEP {String(index + 1).padStart(2, '0')} / {String(SLIDES.length).padStart(2, '0')}
            </Text>
          </View>
          {!last && (
            <Pressable hitSlop={10} onPress={finish} accessibilityRole="button">
              <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>Skip intro</Text>
            </Pressable>
          )}
        </View>

        <View style={{ flex: 1, justifyContent: 'center' }}>
          {/* Slides */}
          <Animated.FlatList
            ref={listRef}
            data={SLIDES}
            keyExtractor={(s) => s.key}
            horizontal
            pagingEnabled
            showsHorizontalScrollIndicator={false}
            onScroll={onScroll}
            scrollEventThrottle={16}
            onViewableItemsChanged={onViewable}
            viewabilityConfig={{ itemVisiblePercentThreshold: 60 }}
            style={{ flexGrow: 0 }}
            renderItem={({ item }) => (
              <View style={{ width, alignItems: 'center', paddingHorizontal: 24 }}>
                <View
                  style={{
                    width: '100%',
                    maxWidth: 360,
                    paddingVertical: 28,
                    alignItems: 'center',
                    borderRadius: 20,
                    backgroundColor: 'rgba(21,29,27,0.9)',
                  }}
                >
                  <Emblem icon={item.icon} tint={item.tint} />
                  <View style={{ marginTop: 16, flexDirection: 'row', alignItems: 'center', gap: 6, backgroundColor: colors.surfaceRaised, paddingHorizontal: 12, paddingVertical: 4, borderRadius: 999 }}>
                    <Icon name="security" size={13} color={colors.primary} />
                    <Text style={{ color: colors.textMuted, fontSize: 11, fontWeight: '600', letterSpacing: 0.8 }}>{item.chip}</Text>
                  </View>
                </View>
                <Text style={{ marginTop: 22, color: colors.text, fontSize: 24, lineHeight: 32, fontWeight: '700', textAlign: 'center' }}>
                  {item.title}
                </Text>
                <Text style={{ marginTop: 10, color: colors.textMuted, fontSize: 14, lineHeight: 22, textAlign: 'center', maxWidth: 320, minHeight: 66 }}>
                  {item.desc}
                </Text>
              </View>
            )}
          />

          {/* Dots */}
          <View style={{ flexDirection: 'row', alignSelf: 'center', gap: 8, marginTop: 18 }}>
            {SLIDES.map((s, i) => (
              <Dot key={s.key} index={i} x={x} width={width} />
            ))}
          </View>
        </View>

        {/* Actions */}
        <View style={{ paddingHorizontal: 24, gap: 6 }}>
          <ActionButton label={last ? 'Get Started' : 'Continue'} trailingIcon="arrow_forward" onPress={next} />
          <Pressable
            onPress={finish}
            accessibilityRole="button"
            style={{ minHeight: 44, alignItems: 'center', justifyContent: 'center', flexDirection: 'row', gap: 4 }}
          >
            <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>Already have an account?</Text>
            <Text style={{ color: colors.primary, fontSize: 13, fontWeight: '700', textDecorationLine: 'underline' }}>Sign In</Text>
          </Pressable>
          <Text style={{ color: colors.textDisabled, fontSize: 11, textAlign: 'center' }}>
            Civic demo project. Not affiliated with INEC.
          </Text>
        </View>
      </View>
    </ScreenBackground>
  );
}