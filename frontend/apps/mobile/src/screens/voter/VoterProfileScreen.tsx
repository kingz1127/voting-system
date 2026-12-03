
import React, { useState } from 'react';
import { ActivityIndicator, Alert, Platform, Pressable, ScrollView, Text, View } from 'react-native';
import { useQuery } from '@tanstack/react-query';
import { useDispatch } from 'react-redux';
import Share from 'react-native-share';
import { voterApi } from '../../api/voterApi';
import { FlipCard3D } from '../../components/FlipCard3D';
import { Disclaimer } from '../../components/Disclaimer';
import { Icon } from '../../components/Icon';
import { colors, radius, spacing, typography } from '../../theme';
import { secureStorage } from '../../services/secureStorage';
import { loggedOut } from '../../store/authSlice';
import { setAccessTokenInMemory } from '../../api/client';
import { generateVoterCardPdf } from '../../utils/voterCardPdf';
import { useSelfieDataUri } from '../../hooks/useSelfie';

export function VoterProfileScreen() {
  const dispatch = useDispatch();
  const [pdfBusy, setPdfBusy] = useState(false);

  const profileQuery = useQuery({
    queryKey: ['voter', 'me'],
    queryFn: () => voterApi.me(),
    staleTime: 30_000,
  });
  // Hooks must run before any early return below.
  const selfie = useSelfieDataUri(profileQuery.data?.id, profileQuery.data?.hasSelfie);

  async function handleLogout() {
    await secureStorage.clearTokens();
    setAccessTokenInMemory(null);
    dispatch(loggedOut());
  }

  async function handleSharePdf() {
    if (!profileQuery.data || pdfBusy) return;
    setPdfBusy(true);
    try {
      const { filePath, fileName } = await generateVoterCardPdf(profileQuery.data, selfie);
      // The native share sheet includes "Save to Files" (iOS) / "Save to Downloads"
      // (Android), so this one action covers both share and download.
      await Share.open({
        url: Platform.OS === 'android' ? `file://${filePath}` : filePath,
        type: 'application/pdf',
        filename: fileName.replace(/\.pdf$/, ''),
        title: 'Digital Voter Card (PDF)',
        subject: fileName,
        failOnCancel: false,
        showAppsToView: true,
      });
    } catch (e: any) {
      if (!/user did not share/i.test(e?.message ?? '')) {
        Alert.alert('Could not generate PDF', e?.message ?? 'Please try again.');
      }
    } finally {
      setPdfBusy(false);
    }
  }

  if (profileQuery.isPending) {
    return (
      <View style={{ flex: 1, justifyContent: 'center', alignItems: 'center', backgroundColor: colors.background }}>
        <ActivityIndicator size="large" color={colors.primary} />
        <Text style={{ marginTop: spacing[3], color: colors.textMuted }}>Loading voter identity dossier…</Text>
      </View>
    );
  }

  const p = profileQuery.data;

  return (
    <ScrollView contentContainerStyle={{ padding: spacing[4], gap: spacing[4] }}>
      <View>
        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 8 }}>
          <View style={{ flexDirection: 'row', gap: 2 }}>
            <View style={{ width: 4, height: 14, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
            <View style={{ width: 4, height: 14, borderRadius: 1, backgroundColor: colors.textOnContainer }} />
            <View style={{ width: 4, height: 14, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
          </View>
          <Text style={{ fontSize: typography.size.xs, color: colors.primary, fontWeight: '800', letterSpacing: 0.5 }}>
            FEDERAL REPUBLIC OF NIGERIA
          </Text>
        </View>
        <Text style={{ fontSize: typography.size['2xl'], fontWeight: '800', color: colors.text, marginTop: 2 }}>
          Digital Voter Identity
        </Text>
        <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, marginTop: 2 }}>
          Demo card. Tap it to flip between front and back.
        </Text>
      </View>

      <Disclaimer compact />

      {p && (
        <FlipCard3D
          details={{
            fullName: p.fullName,
            voterId: p.voterId,
            appIdentityNumber: p.appIdentityNumber,
            registeredState: p.registeredState,
            registeredLga: p.registeredLga,
            registeredWard: p.registeredWard,
            senatorialDistrict: p.senatorialDistrict,
            federalConstituency: p.federalConstituency,
            status: p.verificationStatus,
            photoUri: selfie,
          }}
        />
      )}

      <View style={{ flexDirection: 'row', gap: 8 }}>
        <StatusPill
          icon={p?.verificationStatus === 'APPROVED' ? 'verified_user' : 'hourglass_top'}
          label={p?.verificationStatus || 'PENDING REVIEW'}
          tone={p?.verificationStatus === 'APPROVED' ? 'success' : 'warning'}
        />
        {p?.hasSelfie && <StatusPill icon="face" label="PHOTO ON FILE" tone="info" />}
      </View>

      <View style={{ gap: spacing[2], marginTop: spacing[2] }}>
        {/* Primary action: generate PDF + share/save sheet */}
        <Pressable
          onPress={handleSharePdf}
          disabled={pdfBusy}
          accessibilityRole="button"
          accessibilityLabel="Download or share demo voter card as PDF"
          accessibilityState={{ busy: pdfBusy, disabled: pdfBusy }}
          style={{
            minHeight: 52,
            borderRadius: radius.md,
            backgroundColor: colors.primaryContainer,
            alignItems: 'center',
            justifyContent: 'center',
            flexDirection: 'row',
            gap: 8,
            opacity: pdfBusy ? 0.6 : 1,
          }}
        >
          {pdfBusy ? (
            <>
              <ActivityIndicator color={colors.textOnContainer} />
              <Text style={{ color: colors.textOnContainer, fontSize: typography.size.sm, fontWeight: '700' }}>
                Generating PDF…
              </Text>
            </>
          ) : (
            <>
              <Icon name="picture_as_pdf" size={18} color={colors.textOnContainer} />
              <Text style={{ color: colors.textOnContainer, fontSize: typography.size.sm, fontWeight: '700' }}>
                Download or Share Demo Card as PDF
              </Text>
            </>
          )}
        </Pressable>

        {/* Secondary hint */}
        <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center', lineHeight: 16 }}>
          Opens the native share sheet · choose "Save to Files" to download, or send via email, WhatsApp, or any app.
        </Text>

        {/* Sign out */}
        <Pressable
          onPress={handleLogout}
          accessibilityRole="button"
          style={{ minHeight: 48, borderRadius: radius.md, borderWidth: 1, borderColor: colors.border, alignItems: 'center', justifyContent: 'center', flexDirection: 'row', gap: 6, marginTop: spacing[2] }}
        >
          <Icon name="logout" size={16} color={colors.textMuted} />
          <Text style={{ color: colors.textMuted, fontSize: typography.size.sm, fontWeight: '700' }}>
            Sign Out of Device
          </Text>
        </Pressable>
      </View>
    </ScrollView>
  );
}

function StatusPill({ icon, label, tone }: { icon: string; label: string; tone: 'success' | 'warning' | 'info' }) {
  const fg = tone === 'success' ? colors.success : tone === 'warning' ? colors.warning : colors.primary;
  const bg = tone === 'success' ? colors.successSubtle : tone === 'warning' ? colors.warningSubtle : colors.primarySubtle;
  return (
    <View style={{ flexDirection: 'row', alignItems: 'center', gap: 4, backgroundColor: bg, paddingHorizontal: 10, paddingVertical: 5, borderRadius: radius.pill, borderWidth: 1, borderColor: fg }}>
      <Icon name={icon} size={12} color={fg} />
      <Text style={{ color: fg, fontSize: 10, fontWeight: '800', letterSpacing: 0.4 }}>{label}</Text>
    </View>
  );
}