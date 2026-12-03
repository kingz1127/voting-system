import React, { useState } from 'react';
import { View, Text, StyleSheet, Pressable, Image } from 'react-native';
import Animated, {
  useSharedValue,
  useAnimatedStyle,
  withTiming,
  interpolate,
} from 'react-native-reanimated';
import { colors, radius, spacing } from '../theme';

interface VoterDetails {
  fullName: string;
  voterId: string | null;
  appIdentityNumber: string;
  registeredState: string;
  registeredLga: string;
  registeredWard: string;
  senatorialDistrict?: string | null;
  federalConstituency?: string | null;
  status: 'PENDING_VERIFICATION' | 'APPROVED' | 'REJECTED';
  /** data: URI of the voter's face photo (optional) */
  photoUri?: string;
}

/**
 * DEMO voter card. Not an official document and not affiliated with INEC.
 * Only real profile data is shown; nothing is invented.
 */
export function FlipCard3D({ details }: { details: VoterDetails }) {
  const [flipped, setFlipped] = useState(false);
  const rotation = useSharedValue(0);

  const toggleFlip = () => {
    setFlipped(!flipped);
    rotation.value = withTiming(flipped ? 0 : 180, { duration: 400 });
  };

  const frontStyle = useAnimatedStyle(() => {
    const rotateValue = interpolate(rotation.value, [0, 180], [0, 180]);
    return {
      transform: [{ perspective: 1000 }, { rotateY: `${rotateValue}deg` }],
      backfaceVisibility: 'hidden',
    };
  });

  const backStyle = useAnimatedStyle(() => {
    const rotateValue = interpolate(rotation.value, [0, 180], [180, 360]);
    return {
      transform: [{ perspective: 1000 }, { rotateY: `${rotateValue}deg` }],
      backfaceVisibility: 'hidden',
    };
  });

  const approved = details.status === 'APPROVED';
  const badgeText =
    details.status === 'APPROVED' ? '✓ APPROVED (DEMO)' : details.status === 'REJECTED' ? 'REJECTED' : 'UNDER REVIEW';

  return (
    <Pressable
      onPress={toggleFlip}
      style={styles.cardContainer}
      accessibilityRole="button"
      accessibilityLabel="Demo voter card. Tap to flip."
    >
      {/* Front */}
      <Animated.View style={[styles.card, styles.frontCard, frontStyle]}>
        <View style={styles.header}>
          <View style={styles.flag}>
            <View style={[styles.flagStrip, { backgroundColor: '#008751' }]} />
            <View style={[styles.flagStrip, { backgroundColor: '#FFFFFF' }]} />
            <View style={[styles.flagStrip, { backgroundColor: '#008751' }]} />
          </View>
          <View style={{ flex: 1 }}>
            <Text style={styles.headerTitle}>NIGERIAN POLITICAL VOTING SYSTEM</Text>
            <Text style={styles.headerSub}>DEMO VOTER CARD · NOT AN OFFICIAL DOCUMENT</Text>
          </View>
          <Text style={{ fontSize: 10, color: '#A7F3D0', fontWeight: '700' }}>TAP TO FLIP ↻</Text>
        </View>

        <View style={styles.body}>
          <View style={styles.photoCol}>
            {details.photoUri ? (
              <Image source={{ uri: details.photoUri }} style={styles.avatarImg} accessibilityLabel="Voter photo" />
            ) : (
              <View style={styles.avatar}>
                <Text style={{ fontSize: 34 }}>👤</Text>
              </View>
            )}
            <View style={styles.chip}>
              <Text style={styles.chipText}>DEMO</Text>
            </View>
            <View style={[styles.verifiedBadge, !approved && { backgroundColor: '#FEF3C7' }]}>
              <Text style={[styles.verifiedText, !approved && { color: '#B45309' }]}>{badgeText}</Text>
            </View>
          </View>

          <View style={styles.infoCol}>
            <View>
              <Text style={styles.label}>VOTER IDENTIFICATION NUMBER (VIN)</Text>
              <Text style={styles.vin}>{details.voterId || 'PENDING APPROVAL'}</Text>
            </View>
            <View>
              <Text style={styles.label}>FULL NAME</Text>
              <Text style={styles.name}>{details.fullName?.toUpperCase()}</Text>
            </View>
            <View style={styles.row}>
              <View style={{ flex: 1 }}>
                <Text style={styles.label}>STATE / LGA</Text>
                <Text style={styles.val}>{details.registeredState} / {details.registeredLga}</Text>
              </View>
              <View style={{ flex: 1 }}>
                <Text style={styles.label}>WARD</Text>
                <Text style={styles.val}>{details.registeredWard}</Text>
              </View>
            </View>
            <View>
              <Text style={styles.label}>APP IDENTITY NUMBER (AIN)</Text>
              <Text style={styles.ain}>{details.appIdentityNumber}</Text>
            </View>
          </View>
        </View>

        <View style={styles.footer}>
          <Text style={styles.footerText}>NOT AFFILIATED WITH INEC</Text>
        </View>
      </Animated.View>

      {/* Back */}
      <Animated.View style={[styles.card, styles.backCard, backStyle]}>
        <View style={styles.backHeader}>
          <Text style={styles.backHeaderTitle}>REGISTRATION DETAILS (DEMO)</Text>
          <Text style={styles.backHeaderSub}>FOR DEMONSTRATION PURPOSES ONLY</Text>
        </View>

        <View style={styles.backBody}>
          <View style={styles.puDetailBox}>
            <Text style={styles.backLabel}>SENATORIAL DISTRICT</Text>
            <Text style={styles.puValue}>{details.senatorialDistrict || 'Not assigned'}</Text>
            <Text style={styles.backLabel}>FEDERAL CONSTITUENCY</Text>
            <Text style={styles.puValue}>{details.federalConstituency || 'Not assigned'}</Text>
          </View>

          <View style={{ gap: 4, marginTop: 4 }}>
            <Text style={styles.backSub}>• Not issued by INEC and not an official identity document.</Text>
            <Text style={styles.backSub}>• Cannot be used to vote or to identify you.</Text>
            <Text style={styles.backSub}>• Your face photo is stored privately for this demo only.</Text>
          </View>
        </View>

        <View style={styles.backFooter}>
          <Text style={styles.backFooterText}>TAP CARD TO FLIP FRONT ↺</Text>
        </View>
      </Animated.View>
    </Pressable>
  );
}

const styles = StyleSheet.create({
  cardContainer: { height: 230, width: '100%', marginVertical: spacing[2] },
  card: { position: 'absolute', width: '100%', height: '100%', borderRadius: radius.lg, overflow: 'hidden', borderWidth: 1.5 },
  frontCard: { backgroundColor: '#FAFDFB', borderColor: '#008751' },
  backCard: { backgroundColor: '#151d1b', borderColor: colors.primary },
  header: { backgroundColor: '#008751', paddingHorizontal: spacing[3], paddingVertical: spacing[2], flexDirection: 'row', alignItems: 'center', gap: 8 },
  flag: { width: 18, height: 22, flexDirection: 'row', borderWidth: 1, borderColor: '#fff' },
  flagStrip: { flex: 1 },
  headerTitle: { color: '#FFFFFF', fontSize: 10, fontWeight: '800' },
  headerSub: { color: '#E7F3EC', fontSize: 8, fontWeight: '700' },
  body: { flexDirection: 'row', padding: spacing[3], gap: spacing[3] },
  photoCol: { width: 75, alignItems: 'center', gap: 4 },
  avatar: { width: 68, height: 78, borderRadius: 6, backgroundColor: '#E5E7EB', alignItems: 'center', justifyContent: 'center' },
  avatarImg: { width: 68, height: 78, borderRadius: 6, backgroundColor: '#E5E7EB' },
  chip: { backgroundColor: '#E7F3EC', paddingHorizontal: 6, paddingVertical: 2, borderRadius: 2, borderWidth: 1, borderColor: '#008751' },
  chipText: { fontSize: 8, fontWeight: '800', color: '#065F46' },
  verifiedBadge: { backgroundColor: '#DCFCE7', paddingHorizontal: 6, paddingVertical: 2, borderRadius: radius.pill },
  verifiedText: { color: '#15803D', fontSize: 8, fontWeight: '800' },
  infoCol: { flex: 1, gap: 4 },
  row: { flexDirection: 'row', gap: 6 },
  label: { fontSize: 7, fontWeight: '700', color: '#6B7280', letterSpacing: 0.3 },
  vin: { fontSize: 12, fontWeight: '800', color: '#008751', fontFamily: 'monospace' },
  name: { fontSize: 11, fontWeight: '700', color: '#111827' },
  val: { fontSize: 10, fontWeight: '600', color: '#1F2937' },
  ain: { fontSize: 9, fontFamily: 'monospace', color: '#4B5563' },
  footer: { backgroundColor: '#E7F3EC', paddingVertical: 4, alignItems: 'center' },
  footerText: { fontSize: 8, color: '#065F46', fontWeight: '700' },
  backHeader: { backgroundColor: '#1a2421', padding: spacing[3], borderBottomWidth: 1, borderBottomColor: colors.border },
  backHeaderTitle: { color: colors.text, fontSize: 10, fontWeight: '800' },
  backHeaderSub: { color: colors.primary, fontSize: 8, fontWeight: '700', marginTop: 1 },
  backBody: { padding: spacing[3], gap: spacing[2], flex: 1 },
  puDetailBox: { gap: 2 },
  backLabel: { fontSize: 8, color: colors.textMuted, fontWeight: '700' },
  puValue: { fontSize: 12, color: colors.text, fontWeight: '700' },
  backSub: { fontSize: 9, color: colors.textMuted },
  backFooter: { backgroundColor: colors.surface, paddingVertical: 4, alignItems: 'center', borderTopWidth: 1, borderTopColor: colors.border },
  backFooterText: { fontSize: 8, color: colors.textMuted, fontWeight: '700' },
});