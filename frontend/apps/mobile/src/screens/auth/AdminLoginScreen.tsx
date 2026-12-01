// import React, { useState } from 'react';
// import {
//   KeyboardAvoidingView,
//   Platform,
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
//
// type Props = NativeStackScreenProps<AuthStackParamList, 'AdminLogin'>;
//
// /**
//  * Admin + Super Admin login — username + password only.
//  * Always sends `{ username, ... }`, never `voterId`.
//  */
// export function AdminLoginScreen({ navigation }: Props) {
//   const reduce = useReducedMotion();
//   const dispatch = useDispatch();
//
//   const [username, setUsername] = useState('');
//   const [password, setPassword] = useState('');
//   const [submitting, setSubmitting] = useState(false);
//   const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
//   const [formError, setFormError] = useState<string | null>(null);
//
//   function validate(): boolean {
//     const errs: Record<string, string> = {};
//     if (!username.trim()) errs.username = 'Enter your admin username.';
//     if (!password) errs.password = 'Enter your password.';
//     setFieldErrors(errs);
//     return Object.keys(errs).length === 0;
//   }
//
//   async function onSubmit() {
//     if (submitting) return;
//     setFormError(null);
//     if (!validate()) return;
//
//     setSubmitting(true);
//     try {
//       const deviceId = await secureStorage.getOrCreateDeviceId();
//             const payload: any = {
//               loginId: username.trim(),
//               username: username.trim(),
//               password,
//               deviceId,
//               forceLogout: true,
//             };
//             const res = await authApi.login(payload);
//
//       if (res.biometricRequired) {
//         dispatch(challengeIssued(res.accessToken));
//         setFormError(
//           'Your account requires the device-biometric step, which is ' +
//             'delivered in Phase 3. Please try a non-biometric account for now.',
//         );
//         return;
//       }
//
//       let user;
//       try {
//         user = decodeJwt(res.accessToken);
//       } catch (e) {
//         const message = e instanceof Error ? e.message : 'Invalid session token.';
//         dispatch(sessionError(message));
//         setFormError(message);
//         return;
//       }
//
//       // Refuse a VOTER token on the admin screen — same reasoning as the
//       // voter screen. This is a UX guard, not an authorization gate.
//       if (user.role !== 'ADMIN' && user.role !== 'SUPER_ADMIN') {
//         dispatch(sessionError(`Expected an admin account, got ${user.role}.`));
//         setFormError(
//           'This account is not an administrator account. If you are a voter, ' +
//             'please use the voter sign-in.',
//         );
//         return;
//       }
//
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
//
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
//             <Text
//               style={{
//                 fontSize: typography.size.xs,
//                 color: colors.primary,
//                 textTransform: 'uppercase',
//                 letterSpacing: 0.5,
//                 fontWeight: '600',
//               }}
//             >
//               Administrator
//             </Text>
//             <Text
//               style={{
//                 fontSize: typography.size['2xl'],
//                 color: colors.text,
//                 fontWeight: '700',
//               }}
//             >
//               Admin sign in
//             </Text>
//             <Text
//               style={{
//                 marginTop: spacing[1],
//                 color: colors.textMuted,
//                 fontSize: typography.size.sm,
//               }}
//             >
//               For Admin and Super Admin accounts only.
//             </Text>
//           </View>
//
//           <Disclaimer compact />
//
//           <TextInput
//             label="Admin username"
//             hint="Provided by a Super Admin when your account was created."
//             value={username}
//             onChangeText={setUsername}
//             error={fieldErrors.username}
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
//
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
//
//           <Button
//             label={submitting ? 'Signing in…' : 'Sign in as admin'}
//             onPress={onSubmit}
//             loading={submitting}
//             disabled={submitting}
//             fullWidth
//           />
//
//           <Button
//             label="← Use a different account type"
//             variant="secondary"
//             onPress={() => navigation.goBack()}
//             disabled={submitting}
//             fullWidth
//           />
//
//           <Text
//             style={{
//               fontSize: typography.size.xs,
//               color: colors.textMuted,
//               textAlign: 'center',
//             }}
//           >
//             Lost your admin credentials? Contact {config.supportEmail}.
//           </Text>
//         </Animated.View>
//       </ScrollView>
//     </KeyboardAvoidingView>
//   );
// }



import React, { useState } from 'react';
import { KeyboardAvoidingView, Platform, Pressable, ScrollView, Text, View } from 'react-native';
import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useDispatch } from 'react-redux';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { authApi } from '../../api/authApi';
import { normalizeApiError, setAccessTokenInMemory } from '../../api/client';
import { decodeJwt } from '../../api/jwt';
import type { LoginRequest } from '@nv/shared';
import { sessionError, sessionStarted } from '../../store/authSlice';
import { ActionButton } from '../../components/ActionButton';
import { Field } from '../../components/Field';
import { Icon } from '../../components/Icon';
import { Notice } from '../../components/AuthScaffold';
import { ScreenBackground } from '../../components/ScreenBackground';
import { colors } from '../../theme';
import { config } from '../../constants/config';
import { secureStorage } from '../../services/secureStorage';
import type { AuthStackParamList } from '../../navigation/AuthStack';

import { mustChangePasswordSet } from '../../store/authSlice';


type Props = NativeStackScreenProps<AuthStackParamList>;

export function AdminLoginScreen({ navigation }: Props) {
  const reduce = useReducedMotion();
  const insets = useSafeAreaInsets();
  const dispatch = useDispatch();

  const [username, setUsername] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<Record<string, string>>({});
  const [formError, setFormError] = useState<string | null>(null);

  function validate(): boolean {
    const errs: Record<string, string> = {};
    if (!username.trim()) errs.username = 'Enter your admin username.';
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
            loginId: username.trim(),
            password,
            deviceId,
            forceLogout: true,
          };
          const res = await authApi.login(payload);

          // ↓↓↓ ADD THIS ↓↓↓
          if (res.requiresPasswordChange) {
            dispatch(mustChangePasswordSet(true));
          }
          // ↑↑↑

          let user;
          try {
            const decoded = decodeJwt(res.accessToken);
            user = { ...decoded, role: res.role };
          } catch (e) {
            const msg = e instanceof Error ? e.message : 'Invalid session token.';
            dispatch(sessionError(msg));
            setFormError(msg);
            return;
          }

          if (user.role !== 'ADMIN' && user.role !== 'SUPER_ADMIN') {
            dispatch(sessionError(`Expected an admin account, got ${user.role}.`));
            setFormError('This account is not an administrator account. If you are a voter, please use the voter sign-in.');
            return;
          }

          setAccessTokenInMemory(res.accessToken);
          await secureStorage.setTokens({
            accessToken: res.accessToken,
            refreshToken: res.refreshToken,
            sessionId: res.sessionId,
          });

          dispatch(sessionStarted(user)); // ← MUST be last
        } catch (err) {
          const n = normalizeApiError(err);
          if (n.fieldErrors) setFieldErrors(n.fieldErrors);
          setFormError(n.message);
        } finally {
          setSubmitting(false);
        }
      }

  return (
    <ScreenBackground grid>
      <KeyboardAvoidingView behavior={Platform.OS === 'ios' ? 'padding' : undefined} style={{ flex: 1 }}>
        <ScrollView
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}
          contentContainerStyle={{ flexGrow: 1, justifyContent: 'center', paddingTop: insets.top + 16, paddingBottom: insets.bottom + 24, paddingHorizontal: 16 }}
        >
          <Animated.View entering={reduce ? undefined : FadeIn.duration(300)} style={{ alignItems: 'center', paddingBottom: 20 }}>
            <View style={{ width: 64, height: 64, borderRadius: 32, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="verified_user" size={30} color={colors.primary} />
            </View>
            <Text style={{ marginTop: 14, color: colors.text, fontSize: 24, lineHeight: 30, fontWeight: '800', textAlign: 'center' }}>
              Administrator Sign In
            </Text>
            <Text style={{ marginTop: 4, color: colors.textMuted, fontSize: 13, textAlign: 'center', maxWidth: 300 }}>
              For Admin and Super Admin accounts only. Credentials are issued by a Super Admin.
            </Text>
          </Animated.View>

          <Animated.View
            entering={reduce ? undefined : FadeIn.duration(250)}
            style={{ padding: 20, gap: 16, borderRadius: 16, backgroundColor: 'rgba(25,33,31,0.85)', borderWidth: 1, borderColor: colors.border }}
          >
            <Field
              label="Admin username"
              icon="person"
              value={username}
              onChangeText={setUsername}
              error={fieldErrors.username}
              autoCapitalize="none"
              autoCorrect={false}
              autoComplete="username"
              textContentType="username"
              editable={!submitting}
              returnKeyType="next"
            />
            <Field
              label="Password"
              icon="lock"
              value={password}
              onChangeText={setPassword}
              error={fieldErrors.password}
              revealable
              autoCapitalize="none"
              autoComplete="password"
              textContentType="password"
              editable={!submitting}
              returnKeyType="go"
              onSubmitEditing={onSubmit}
            />

            {!!formError && <Notice icon="info" tone="danger">{formError}</Notice>}

            <ActionButton
              label={submitting ? 'Signing in…' : 'Sign in as admin'}
              icon="admin_panel_settings"
              loading={submitting}
              onPress={onSubmit}
            />

            <Pressable
              onPress={() => navigation.goBack()}
              accessibilityRole="button"
              disabled={submitting}
              style={{ minHeight: 44, alignItems: 'center', justifyContent: 'center' }}
            >
              <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>← Use a different account type</Text>
            </Pressable>
          </Animated.View>

          <Text style={{ marginTop: 20, fontSize: 11, color: colors.textDisabled, textAlign: 'center' }}>
            Lost your admin credentials? Contact {config.supportEmail}.
          </Text>
        </ScrollView>
      </KeyboardAvoidingView>
    </ScreenBackground>
  );
}