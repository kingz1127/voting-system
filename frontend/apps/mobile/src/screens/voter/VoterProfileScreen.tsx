// import React, { useRef } from 'react';
// import {
//   ScrollView,
//   Text,
//   View,
//   StyleSheet,
//   ActivityIndicator,
//   Share,
//   Alert,
// } from 'react-native';
// import { useQuery } from '@tanstack/react-query';
// import { useDispatch } from 'react-redux';
// import { voterApi } from '../../api/voterApi';
// import { Button } from '../../components/Button';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, radius, spacing, typography } from '../../theme';
// import { secureStorage } from '../../services/secureStorage';
// import { loggedOut } from '../../store/authSlice';
// import { setAccessTokenInMemory } from '../../api/client';
//
// export function VoterProfileScreen() {
//   const dispatch = useDispatch();
//
//   const profileQuery = useQuery({
//     queryKey: ['voter', 'me'],
//     queryFn: () => voterApi.me(),
//     staleTime: 30_000,
//   });
//
//   async function handleLogout() {
//     await secureStorage.clearTokens();
//     setAccessTokenInMemory(null);
//     dispatch(loggedOut());
//   }
//
//   async function handleShareCard() {
//     if (!profileQuery.data) return;
//     const p = profileQuery.data;
//     try {
//       await Share.share({
//         title: 'Federal Republic of Nigeria - Digital Voter ID',
//         message: `FEDERAL REPUBLIC OF NIGERIA - DIGITAL VOTER CARD\n` +
//                  `Voter ID: ${p.voterId || 'Pending'}\n` +
//                  `AIN: ${p.appIdentityNumber}\n` +
//                  `Name: ${p.fullName}\n` +
//                  `State: ${p.registeredState} | LGA: ${p.registeredLga}\n` +
//                  `Ward: ${p.registeredWard}\n` +
//                  `Status: ${p.verificationStatus}`,
//       });
//     } catch (e: any) {
//       Alert.alert('Error', e.message);
//     }
//   }
//
//   if (profileQuery.isPending) {
//     return (
//       <View style={styles.center}>
//         <ActivityIndicator size="large" color={colors.primary} />
//         <Text style={{ marginTop: spacing[3], color: colors.textMuted }}>Loading voter profile…</Text>
//       </View>
//     );
//   }
//
//   const p = profileQuery.data;
//
//   return (
//     <ScrollView contentContainerStyle={styles.container}>
//       <View>
//         <Text style={styles.kicker}>Federal Republic of Nigeria</Text>
//         <Text style={styles.title}>Digital Voter Identity</Text>
//       </View>
//
//       <Disclaimer compact />
//
//       {/* PVC Digital Card UI */}
//       <View style={styles.pvcCard}>
//         {/* PVC Header */}
//         <View style={styles.pvcHeader}>
//           <View style={styles.flagBar}>
//             <View style={[styles.flagStrip, { backgroundColor: '#008751' }]} />
//             <View style={[styles.flagStrip, { backgroundColor: '#FFFFFF' }]} />
//             <View style={[styles.flagStrip, { backgroundColor: '#008751' }]} />
//           </View>
//           <View style={{ flex: 1 }}>
//             <Text style={styles.pvcTitle}>INDEPENDENT NATIONAL ELECTORAL COMMISSION</Text>
//             <Text style={styles.pvcSubtitle}>PERMANENT VOTER'S CARD (DIGITAL PVC)</Text>
//           </View>
//         </View>
//
//         {/* PVC Body */}
//         <View style={styles.pvcBody}>
//           {/* Photo & Biometric Hologram Badge */}
//           <View style={styles.photoContainer}>
//             <View style={styles.avatar}>
//               <Text style={{ fontSize: 38 }}>👤</Text>
//             </View>
//             <View style={styles.chip}>
//               <Text style={{ fontSize: 10, fontWeight: '700', color: '#B45309' }}>[ 3D CHIP ]</Text>
//             </View>
//             <View style={styles.verifiedBadge}>
//               <Text style={styles.verifiedText}>✓ ACCREDITED</Text>
//             </View>
//           </View>
//
//           {/* Details Column */}
//           <View style={styles.detailsCol}>
//             <View>
//               <Text style={styles.label}>VOTER IDENTIFICATION NUMBER (VIN)</Text>
//               <Text style={styles.vinText}>{p?.voterId || 'PENDING APPROVAL'}</Text>
//             </View>
//
//             <View>
//               <Text style={styles.label}>FULL NAME</Text>
//               <Text style={styles.value}>{p?.fullName?.toUpperCase()}</Text>
//             </View>
//
//             <View style={styles.row}>
//               <View style={{ flex: 1 }}>
//                 <Text style={styles.label}>STATE</Text>
//                 <Text style={styles.value}>{p?.registeredState}</Text>
//               </View>
//               <View style={{ flex: 1 }}>
//                 <Text style={styles.label}>LGA</Text>
//                 <Text style={styles.value}>{p?.registeredLga}</Text>
//               </View>
//             </View>
//
//             {/* Date of Birth & Registration */}
//                         <View style={styles.row}>
//                           <View style={{ flex: 1 }}>
//                             <Text style={styles.label}>DATE OF BIRTH</Text>
//                             <Text style={styles.value}>
//                               {(p as any)?.dateOfBirth
//                                 ? formatDob((p as any).dateOfBirth)
//                                 : 'N/A'}
//                             </Text>
//                           </View>
//                           <View style={{ flex: 1 }}>
//                             <Text style={styles.label}>APP IDENTITY NO.</Text>
//                             <Text style={[styles.value, { fontSize: 10, fontFamily: 'monospace' }]}>
//                               {p?.appIdentityNumber}
//                             </Text>
//                           </View>
//                         </View>
//
//             <View style={styles.row}>
//               <View style={{ flex: 1 }}>
//                 <Text style={styles.label}>WARD</Text>
//                 <Text style={styles.value}>{p?.registeredWard}</Text>
//               </View>
//               <View style={{ flex: 1 }}>
//                 <Text style={styles.label}>APP IDENTITY NO.</Text>
//                 <Text style={[styles.value, { fontSize: 10, fontFamily: 'monospace' }]}>{p?.appIdentityNumber}</Text>
//               </View>
//             </View>
//           </View>
//         </View>
//
//         {/* PVC Footer District Info */}
//         <View style={styles.pvcFooter}>
//           <Text style={styles.footerText}>
//             Senatorial: {p?.senatorialDistrict || 'Lagos Central'} | Federal Const: {p?.federalConstituency || 'Constituency 1'}
//           </Text>
//         </View>
//       </View>
//
//       {/* Action Buttons */}
//       <View style={{ gap: spacing[2], marginTop: spacing[2] }}>
//         <Button label="Share / Download Digital PVC 📥" onPress={handleShareCard} fullWidth />
//         <Button label="Sign Out of Device" variant="secondary" onPress={handleLogout} fullWidth />
//       </View>
//     </ScrollView>
//   );
// }
//
// const styles = StyleSheet.create({
//   container: { padding: spacing[4], gap: spacing[4], backgroundColor: colors.background },
//   center: { flex: 1, justifyContent: 'center', alignItems: 'center', backgroundColor: colors.background },
//   kicker: { fontSize: typography.size.xs, color: colors.primary, fontWeight: '700', textTransform: 'uppercase' },
//   title: { fontSize: typography.size['2xl'], fontWeight: '700', color: colors.text },
//   pvcCard: {
//     backgroundColor: '#FAFDFB',
//     borderRadius: radius.lg,
//     borderWidth: 2,
//     borderColor: '#008751',
//     overflow: 'hidden',
//     shadowColor: '#000',
//     shadowOffset: { width: 0, height: 4 },
//     shadowOpacity: 0.15,
//     shadowRadius: 8,
//     elevation: 4,
//   },
//   pvcHeader: {
//     backgroundColor: '#008751',
//     padding: spacing[3],
//     flexDirection: 'row',
//     alignItems: 'center',
//     gap: spacing[2],
//   },
//   flagBar: { width: 18, height: 26, flexDirection: 'row', borderWidth: 1, borderColor: '#fff' },
//   flagStrip: { flex: 1 },
//   pvcTitle: { color: '#FFFFFF', fontSize: 10, fontWeight: '800', letterSpacing: 0.5 },
//   pvcSubtitle: { color: '#E7F3EC', fontSize: 9, fontWeight: '700' },
//   pvcBody: {
//     flexDirection: 'row',
//     padding: spacing[3],
//     gap: spacing[3],
//   },
//   photoContainer: {
//     width: 90,
//     alignItems: 'center',
//     gap: 6,
//   },
//   avatar: {
//     width: 80,
//     height: 95,
//     borderRadius: radius.sm,
//     backgroundColor: '#E5E7EB',
//     alignItems: 'center',
//     justifyContent: 'center',
//     borderWidth: 1,
//     borderColor: colors.border,
//   },
//   chip: {
//     paddingHorizontal: 4,
//     paddingVertical: 2,
//     borderRadius: 2,
//     backgroundColor: '#FEF3C7',
//     borderWidth: 1,
//     borderColor: '#F59E0B',
//   },
//   verifiedBadge: {
//     backgroundColor: '#DCFCE7',
//     paddingHorizontal: 4,
//     paddingVertical: 2,
//     borderRadius: radius.pill,
//   },
//   verifiedText: { color: '#15803D', fontSize: 9, fontWeight: '800' },
//   detailsCol: { flex: 1, gap: 6 },
//   row: { flexDirection: 'row', gap: 6 },
//   label: { fontSize: 8, fontWeight: '700', color: colors.textMuted, letterSpacing: 0.4 },
//   value: { fontSize: 11, fontWeight: '700', color: colors.text },
//   vinText: { fontSize: 13, fontWeight: '800', color: '#008751', fontFamily: 'monospace' },
//   pvcFooter: {
//     backgroundColor: '#E7F3EC',
//     paddingVertical: 6,
//     paddingHorizontal: spacing[3],
//     borderTopWidth: 1,
//     borderTopColor: '#A7F3D0',
//   },
//   footerText: { fontSize: 9, color: '#065F46', fontWeight: '600', textAlign: 'center' },
// });
//
// function formatDob(rawDate: string): string {
//   try {
//     const parts = rawDate.split('-');
//     if (parts.length === 3) {
//       const months = ['JAN', 'FEB', 'MAR', 'APR', 'MAY', 'JUN', 'JUL', 'AUG', 'SEP', 'OCT', 'NOV', 'DEC'];
//       const mIdx = parseInt(parts[1], 10) - 1;
//       return `${parts[2]} ${months[mIdx] || parts[1]} ${parts[0]}`;
//     }
//     return rawDate;
//   } catch {
//     return rawDate;
//   }
// }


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

export function VoterProfileScreen() {
  const dispatch = useDispatch();
  const [pdfBusy, setPdfBusy] = useState(false);

  const profileQuery = useQuery({
    queryKey: ['voter', 'me'],
    queryFn: () => voterApi.me(),
    staleTime: 30_000,
  });

  async function handleLogout() {
    await secureStorage.clearTokens();
    setAccessTokenInMemory(null);
    dispatch(loggedOut());
  }

  async function handleSharePdf() {
    if (!profileQuery.data || pdfBusy) return;
    setPdfBusy(true);
    try {
      const { filePath, fileName } = await generateVoterCardPdf(profileQuery.data);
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
          Tap the PVC card to flip between front and back (PU delimitations).
        </Text>
      </View>

      <Disclaimer compact />

      <FlipCard3D
        details={{
          fullName: p?.fullName || 'Amina Fatima Okonkwo',
          voterId: p?.voterId || 'VTR-2027-994102',
          appIdentityNumber: p?.appIdentityNumber || 'AIN-NGA-88194',
          registeredState: p?.registeredState || 'LAGOS',
          registeredLga: p?.registeredLga || 'Ikeja',
          registeredWard: p?.registeredWard || 'Ward 03 · Alausa',
          pollingUnitAddress: 'PU 014: Secretariat Open Space II, Ikeja GRA',
          delimitationCode: '24-08-03-014',
        }}
      />

      <View style={{ flexDirection: 'row', gap: 8 }}>
        <StatusPill
          icon={p?.verificationStatus === 'APPROVED' ? 'verified_user' : 'hourglass_top'}
          label={p?.verificationStatus || 'PENDING REVIEW'}
          tone={p?.verificationStatus === 'APPROVED' ? 'success' : 'warning'}
        />
        <StatusPill icon="fingerprint" label="BIOMETRIC BOUND" tone="info" />
      </View>

      <View style={{ gap: spacing[2], marginTop: spacing[2] }}>
        {/* Primary action: generate PDF + share/save sheet */}
        <Pressable
          onPress={handleSharePdf}
          disabled={pdfBusy}
          accessibilityRole="button"
          accessibilityLabel="Download or share Digital PVC as PDF"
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
                Download or Share PVC as PDF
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