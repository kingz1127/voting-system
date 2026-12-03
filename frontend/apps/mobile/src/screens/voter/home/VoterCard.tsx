import React, { useState } from 'react';
import { Image, Modal, Pressable, ScrollView, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import type { VoterProfileResponse, VerificationStatus } from '../../../api/types.registration';
import { ActionButton } from '../../../components/ActionButton';
import { Icon } from '../../../components/Icon';
import { stateLabel } from '../../../constants/nigeria';
import { colors } from '../../../theme';
import { formatDate, initials, titleCase } from '../../../utils/format';
import { useSelfieDataUri } from '../../../hooks/useSelfie';

const STATUS: Record<VerificationStatus, { label: string; fg: string; bg: string; icon: string }> = {
  APPROVED: { label: 'VERIFIED', fg: colors.primary, bg: colors.successSubtle, icon: 'verified' },
  PENDING_VERIFICATION: { label: 'UNDER REVIEW', fg: colors.secondary, bg: colors.warningSubtle, icon: 'hourglass_top' },
  REJECTED: { label: 'REJECTED', fg: colors.danger, bg: colors.dangerSubtle, icon: 'error' },
};

function Field({ label, value, accent, mono }: { label: string; value: string; accent?: boolean; mono?: boolean }) {
  return (
    <View style={{ flex: 1, minWidth: 0 }}>
      <Text style={{ color: colors.textMuted, fontSize: 9, fontWeight: '600', letterSpacing: 1, textTransform: 'uppercase' }}>{label}</Text>
      <Text numberOfLines={1} style={{ color: accent ? colors.primary : colors.text, fontSize: 13, fontWeight: '700', letterSpacing: mono ? 0.5 : 0 }}>
        {value}
      </Text>
    </View>
  );
}

function Row({ label, value }: { label: string; value: string }) {
  return (
    <View style={{ flexDirection: 'row', justifyContent: 'space-between', gap: 12, paddingVertical: 8, borderBottomWidth: 1, borderBottomColor: colors.border }}>
      <Text style={{ color: colors.textMuted, fontSize: 13 }}>{label}</Text>
      <Text selectable style={{ color: colors.text, fontSize: 13, fontWeight: '600', flexShrink: 1, textAlign: 'right' }}>{value}</Text>
    </View>
  );
}

export function VoterCard({ profile }: { profile: VoterProfileResponse }) {
  const insets = useSafeAreaInsets();
  const [open, setOpen] = useState(false);
  const st = STATUS[profile.verificationStatus];
  const vin = profile.voterId ?? 'Pending approval';
  const photo = useSelfieDataUri(profile.id, profile.hasSelfie);

  return (
    <View style={{ borderRadius: 16, overflow: 'hidden', backgroundColor: colors.surfaceHigh }}>
      {/* decorative glows */}
      <View pointerEvents="none" style={{ position: 'absolute', top: -60, right: -60, width: 170, height: 170, borderRadius: 85, backgroundColor: colors.primary, opacity: 0.08 }} />
      <View pointerEvents="none" style={{ position: 'absolute', bottom: -60, left: -60, width: 170, height: 170, borderRadius: 85, backgroundColor: colors.secondary, opacity: 0.06 }} />

      <View style={{ padding: 16, gap: 14 }}>
        <View style={{ flexDirection: 'row', justifyContent: 'space-between', alignItems: 'flex-start' }}>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
            <View style={{ width: 36, height: 36, borderRadius: 8, backgroundColor: colors.surfaceHighest, alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="shield" size={22} color={colors.secondary} />
            </View>
            <View>
              <Text style={{ color: colors.secondary, fontSize: 10, fontWeight: '700', letterSpacing: 1.2 }}>VOTENAIJA</Text>
              <Text style={{ color: colors.text, fontSize: 13, fontWeight: '700' }}>Digital Voter Card</Text>
            </View>
          </View>
          <View style={{ flexDirection: 'row', alignItems: 'center', gap: 4, paddingHorizontal: 8, paddingVertical: 4, borderRadius: 6, backgroundColor: st.bg }}>
            <Icon name={st.icon} size={12} color={st.fg} />
            <Text style={{ color: st.fg, fontSize: 10, fontWeight: '800', letterSpacing: 0.6 }}>{st.label}</Text>
          </View>
        </View>

        <View style={{ flexDirection: 'row', gap: 14, alignItems: 'center' }}>
          <View style={{ width: 76, height: 92, borderRadius: 10, overflow: 'hidden', backgroundColor: colors.surfaceHighest, alignItems: 'center', justifyContent: 'center' }}>
            {photo ? (
              <Image source={{ uri: photo }} style={{ width: 76, height: 92 }} accessibilityLabel="Your photo" />
            ) : (
              <Text style={{ color: colors.primary, fontSize: 28, fontWeight: '800' }}>{initials(profile.fullName)}</Text>
            )}
          </View>
          <View style={{ flex: 1, gap: 8, minWidth: 0 }}>
            <View>
              <Text style={{ color: colors.textMuted, fontSize: 9, fontWeight: '600', letterSpacing: 1, textTransform: 'uppercase' }}>Full name</Text>
              <Text numberOfLines={2} style={{ color: colors.text, fontSize: 16, fontWeight: '800' }}>{profile.fullName.toUpperCase()}</Text>
            </View>
            <View style={{ flexDirection: 'row', gap: 10 }}>
              <Field label="Voter ID" value={vin} accent mono />
              <Field label="AIN" value={profile.appIdentityNumber} mono />
            </View>
            <View style={{ flexDirection: 'row', gap: 10 }}>
              <Field label="Date of birth" value={profile.dateOfBirth ? formatDate(profile.dateOfBirth) : 'Not provided'} />
              <Field label="Issued" value={profile.verifiedAt ? formatDate(profile.verifiedAt) : 'Not yet'} />
            </View>
          </View>
        </View>
      </View>

      <View style={{ flexDirection: 'row', alignItems: 'center', justifyContent: 'space-between', paddingHorizontal: 16, paddingVertical: 10, backgroundColor: 'rgba(8,16,14,0.6)' }}>
        <View style={{ flex: 1, minWidth: 0 }}>
          <Text style={{ color: colors.textMuted, fontSize: 9, letterSpacing: 1, textTransform: 'uppercase' }}>Registered at</Text>
          <Text numberOfLines={1} style={{ color: colors.text, fontSize: 12, fontWeight: '600' }}>
            {stateLabel(profile.registeredState)} · {profile.registeredLga} · {profile.registeredWard}
          </Text>
        </View>
        <Pressable
          onPress={() => setOpen(true)}
          accessibilityRole="button"
          accessibilityLabel="Inspect voter card details"
          style={{ flexDirection: 'row', alignItems: 'center', gap: 6, paddingHorizontal: 12, minHeight: 36, borderRadius: 8, backgroundColor: colors.surfaceHigh }}
        >
          <Icon name="badge" size={16} color={colors.secondary} />
          <Text style={{ color: colors.secondary, fontSize: 12, fontWeight: '700' }}>Details</Text>
        </Pressable>
      </View>

      <Modal visible={open} transparent animationType="slide" onRequestClose={() => setOpen(false)} statusBarTranslucent>
        <Pressable style={{ flex: 1, backgroundColor: colors.overlay }} onPress={() => setOpen(false)} accessibilityLabel="Close" />
        <View style={{ maxHeight: '80%', backgroundColor: colors.surfaceHigh, borderTopLeftRadius: 20, borderTopRightRadius: 20, padding: 16, paddingBottom: insets.bottom + 16, gap: 8 }}>
          <View style={{ alignSelf: 'center', width: 44, height: 5, borderRadius: 3, backgroundColor: colors.surfaceHighest }} />
          <Text style={{ color: colors.text, fontSize: 18, fontWeight: '700', marginTop: 6 }}>Voter details</Text>
          <ScrollView>
            <Row label="Full name" value={profile.fullName} />
            <Row label="Voter ID" value={vin} />
            <Row label="App Identity Number" value={profile.appIdentityNumber} />
            <Row label="Status" value={titleCase(profile.verificationStatus)} />
            <Row label="State" value={stateLabel(profile.registeredState)} />
            <Row label="LGA" value={profile.registeredLga} />
            <Row label="Ward" value={profile.registeredWard} />
            <Row label="Senatorial district" value={profile.senatorialDistrict ?? 'Not assigned'} />
            <Row label="Federal constituency" value={profile.federalConstituency ?? 'Not assigned'} />
            <Row label="Registered" value={formatDate(profile.createdAt)} />
            {profile.verifiedAt && <Row label="Verified" value={formatDate(profile.verifiedAt)} />}
          </ScrollView>
          <ActionButton tone="ghost" label="Close" onPress={() => setOpen(false)} />
        </View>
      </Modal>
    </View>
  );
}