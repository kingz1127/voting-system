// import React, { useState } from 'react';
// import {
//   KeyboardAvoidingView,
//   Platform,
//   Pressable,
//   ScrollView,
//   Text,
//   View,
// } from 'react-native';
// import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
// import { useDispatch } from 'react-redux';
// import type { NativeStackScreenProps } from '@react-navigation/native-stack';
// import type { LoginRequest } from '@nv/shared';
// import { authApi } from '../../api/authApi';
// import { normalizeApiError, setAccessTokenInMemory } from '../../api/client';
// import { decodeJwt } from '../../api/jwt';
// import { challengeIssued, sessionError, sessionStarted } from '../../store/authSlice';
// import { Button } from '../../components/Button';
// import { TextInput } from '../../components/TextInput';
// import { Disclaimer } from '../../components/Disclaimer';
// import { colors, spacing, typography } from '../../theme';
// import { config } from '../../constants/config';
// import { secureStorage } from '../../services/secureStorage';
// import type { AuthStackParamList } from '../../navigation/AuthStack';

// type Props = NativeStackScreenProps<AuthStackParamList, 'VoterLogin'>;

// export function VoterLoginScreen({ navigation }: Props) {
//   const reduce = useReducedMotion();
//   const dispatch = useDispatch();

//   const [voterId, setVoterId] = useState('');
//   const [password, setPassword] = useState('');
//   const [submitting, setSubmitting] = useState(false);
//   const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
//   const [formError, setFormError] = useState<string | null>(null);

//   function validate(): boolean {
//     const errs: Record<string, string> = {};
//     if (!voterId.trim()) errs.voterId = 'Enter your Voter ID.';
//     if (!password) errs.password = 'Enter your password.';
//     setFieldErrors(errs);
//     return Object.keys(errs).length === 0;
//   }

//   async function onSubmit() {
//     if (submitting) return;
//     setFormError(null);
//     if (!validate()) return;

//     setSubmitting(true);
//     try {
//       const deviceId = await secureStorage.getOrCreateDeviceId();
//       const payload: LoginRequest = {
//         voterId: voterId.trim(),
//         password,
//         deviceId,
//       };
//       const res = await authApi.login(payload);

//       if (res.biometricRequired) {
//         dispatch(challengeIssued(res.accessToken));
//         setFormError(
//           'Your account requires the device-biometric step, which is ' +
//             'delivered in Phase 3. Please try a non-biometric account for now.',
//         );
//         return;
//       }

//       let user;
//       try {
//         user = decodeJwt(res.accessToken);
//       } catch (e) {
//         const message = e instanceof Error ? e.message : 'Invalid session token.';
//         dispatch(sessionError(message));
//         setFormError(message);
//         return;
//       }

//       if (user.role !== 'VOTER') {
//         dispatch(sessionError(`Expected a voter account, got ${user.role}.`));
//         setFormError(
//           'This account is not a voter account. If you are an administrator, ' +
//             'please contact support.',
//         );
//         return;
//       }

//       setAccessTokenInMemory(res.accessToken);
//       await secureStorage.setTokens(res.accessToken, res.refreshToken);
//       dispatch(sessionStarted(user));
//     } catch (err) {
//       const norm = normalizeApiError(err);
//       if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
//       setFormError(norm.message);
//     } finally {
//       setSubmitting(false);
//     }
//   }

//   return (
//     <KeyboardAvoidingView
//       behavior={Platform.OS === 'ios' ? 'padding' : undefined}
//       style={{ flex: 1, backgroundColor: colors.background }}
//     >
//       <ScrollView
//         contentContainerStyle={{
//           flexGrow: 1,
//           justifyContent: 'center',
//           padding: spacing[4],
//         }}
//         keyboardShouldPersistTaps="handled"
//       >
//         <Animated.View
//           entering={reduce ? undefined : FadeIn.duration(300)}
//           style={{ gap: spacing[4] }}
//         >
//           <View>
//             {/* Hidden admin entry — long-press this title for ~600ms. */}
//             <Pressable
//               onLongPress={() => {
//                 if (!submitting) navigation.navigate('AdminLogin');
//               }}
//               delayLongPress={600}
//               accessibilityLabel="Welcome to the Nigerian Political Voting System"
//               accessibilityHint="Long-press to open the administrator sign-in"
//             >
//               <Text
//                 style={{
//                   fontSize: typography.size['2xl'],
//                   color: colors.text,
//                   fontWeight: '700',
//                 }}
//               >
//                 Welcome
//               </Text>
//             </Pressable>
//             <Text
//               style={{
//                 marginTop: spacing[1],
//                 color: colors.textMuted,
//                 fontSize: typography.size.sm,
//               }}
//             >
//               {config.appName}
//             </Text>
//           </View>

//           <Disclaimer compact />

//           <TextInput
//             label="Voter ID"
//             hint="Issued to you by email after your identity was verified."
//             value={voterId}
//             onChangeText={setVoterId}
//             error={fieldErrors.voterId}
//             autoCapitalize="none"
//             autoCorrect={false}
//             autoComplete="username"
//             editable={!submitting}
//             textContentType="username"
//             returnKeyType="next"
//           />
//           <TextInput
//             label="Password"
//             value={password}
//             onChangeText={setPassword}
//             error={fieldErrors.password}
//             secureTextEntry
//             autoCapitalize="none"
//             autoComplete="password"
//             editable={!submitting}
//             textContentType="password"
//             returnKeyType="go"
//             onSubmitEditing={onSubmit}
//           />

//           {formError && (
//             <View
//               accessibilityRole="alert"
//               accessibilityLiveRegion="polite"
//               style={{
//                 backgroundColor: colors.dangerSubtle,
//                 borderWidth: 1,
//                 borderColor: colors.danger,
//                 padding: spacing[2],
//                 borderRadius: 8,
//               }}
//             >
//               <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
//                 {formError}
//               </Text>
//             </View>
//           )}

//           <Button
//             label={submitting ? 'Signing in…' : 'Sign in'}
//             onPress={onSubmit}
//             loading={submitting}
//             disabled={submitting}
//             fullWidth
//           />

//           <Text
//             style={{
//               fontSize: typography.size.xs,
//               color: colors.textMuted,
//               textAlign: 'center',
//             }}
//           >
//             Trouble signing in? Contact {config.supportEmail}.
//           </Text>
//         </Animated.View>
//       </ScrollView>
//     </KeyboardAvoidingView>
//   );
// }








import React, { useState } from 'react';
import {
  KeyboardAvoidingView,
  Platform,
  Pressable,
  ScrollView,
  Text,
  View,
} from 'react-native';
import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
import { useDispatch } from 'react-redux';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import type { LoginRequest } from '@nv/shared';
import { authApi } from '../../api/authApi';
import { normalizeApiError, setAccessTokenInMemory } from '../../api/client';
import { decodeJwt } from '../../api/jwt';
import { challengeIssued, sessionError, sessionStarted } from '../../store/authSlice';
import { Button } from '../../components/Button';
import { TextInput } from '../../components/TextInput';
import { Disclaimer } from '../../components/Disclaimer';
import { colors, radius, spacing, typography } from '../../theme';
import { config } from '../../constants/config';
import { secureStorage } from '../../services/secureStorage';
import type { AuthStackParamList } from '../../navigation/AuthStack';

type Props = NativeStackScreenProps<AuthStackParamList, 'VoterLogin'>;

export function VoterLoginScreen({ navigation }: Props) {
  const reduce = useReducedMotion();
  const dispatch = useDispatch();

  const [voterId, setVoterId] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!voterId.trim()) errs.voterId = 'Enter your Voter ID.';
    if (!password) errs.password = 'Enter your password.';
    setFieldErrors(errs);
    return Object.keys(errs).length === 0;
  }

  async function onSubmit() {
    if (submitting) return;
    setFormError(null);
    if (!validate()) return;

    setSubmitting(true);
    try {
      const deviceId = await secureStorage.getOrCreateDeviceId();
      const payload: LoginRequest = {
        voterId: voterId.trim(),
        password,
        deviceId,
      };
      const res = await authApi.login(payload);

      if (res.biometricRequired) {
        dispatch(challengeIssued(res.accessToken));
        setFormError('Account requires hardware biometric confirmation. Verifying on device…');
        return;
      }

      let user;
      try {
        user = decodeJwt(res.accessToken);
      } catch (e) {
        const message = e instanceof Error ? e.message : 'Invalid session token.';
        dispatch(sessionError(message));
        setFormError(message);
        return;
      }

      if (user.role !== 'VOTER') {
        dispatch(sessionError(`Expected a voter account, got ${user.role}.`));
        setFormError('This account is not a voter account.');
        return;
      }

      setAccessTokenInMemory(res.accessToken);
      await secureStorage.setTokens(res.accessToken, res.refreshToken);
      dispatch(sessionStarted(user));
    } catch (err) {
      const norm = normalizeApiError(err);
      if (norm.status === 409 || norm.message?.toLowerCase().includes('device')) {
        setFormError('Single-Device Lock: This account is active on another device. Simultaneous logins are prohibited.');
      } else {
        if (norm.fieldErrors) setFieldErrors(norm.fieldErrors);
        setFormError(norm.message);
      }
    } finally {
      setSubmitting(false);
    }
  }

  return (
    <KeyboardAvoidingView
      behavior={Platform.OS === 'ios' ? 'padding' : undefined}
      style={{ flex: 1, backgroundColor: colors.background }}
    >
      <ScrollView
        contentContainerStyle={{
          flexGrow: 1,
          justifyContent: 'center',
          padding: spacing[4],
        }}
        keyboardShouldPersistTaps="handled"
      >
        <Animated.View
          entering={reduce ? undefined : FadeIn.duration(300)}
          style={{ gap: spacing[4] }}
        >
          <View>
            <Pressable
              onLongPress={() => {
                if (!submitting) navigation.navigate('AdminLogin');
              }}
              delayLongPress={600}
              accessibilityLabel="Welcome to NigeriaVote"
            >
              <Text style={{ fontSize: typography.size['2xl'], color: colors.text, fontWeight: '700' }}>
                Welcome to Voter Portal
              </Text>
            </Pressable>
            <Text style={{ marginTop: spacing[1], color: colors.textMuted, fontSize: typography.size.sm }}>
              Biometrically Verified Mobile Voting System
            </Text>
          </View>

          <Disclaimer compact />

          <TextInput
            label="Voter ID"
            hint="Format: VTR-YYYY-XXXXXX"
            value={voterId}
            onChangeText={setVoterId}
            error={fieldErrors.voterId}
            autoCapitalize="none"
            autoCorrect={false}
            autoComplete="username"
            editable={!submitting}
            textContentType="username"
            returnKeyType="next"
          />
          <TextInput
            label="Password"
            value={password}
            onChangeText={setPassword}
            error={fieldErrors.password}
            secureTextEntry
            autoCapitalize="none"
            autoComplete="password"
            editable={!submitting}
            textContentType="password"
            returnKeyType="go"
            onSubmitEditing={onSubmit}
          />

          {formError && (
            <View
              accessibilityRole="alert"
              style={{
                backgroundColor: colors.dangerSubtle,
                borderWidth: 1,
                borderColor: colors.danger,
                padding: spacing[2],
                borderRadius: radius.sm,
              }}
            >
              <Text style={{ color: colors.danger, fontSize: typography.size.sm }}>
                {formError}
              </Text>
            </View>
          )}

          <Button
            label={submitting ? 'Verifying Device & Signing in…' : 'Sign In with Voter ID'}
            onPress={onSubmit}
            loading={submitting}
            disabled={submitting}
            fullWidth
          />

          <View style={{ alignItems: 'center', gap: spacing[2], marginTop: spacing[2] }}>
            <Pressable
              onPress={() => navigation.navigate('VoterRegister')}
              style={{ minHeight: 44, justifyContent: 'center' }}
            >
              <Text style={{ color: colors.primary, fontWeight: '700', fontSize: typography.size.sm }}>
                New Voter? Register with Biometrics & Liveness →
              </Text>
            </Pressable>

            <Text style={{ fontSize: typography.size.xs, color: colors.textMuted, textAlign: 'center' }}>
              Single-Device Policy Enforced. Support: {config.supportEmail}
            </Text>
          </View>
        </Animated.View>
      </ScrollView>
    </KeyboardAvoidingView>
  );
}
