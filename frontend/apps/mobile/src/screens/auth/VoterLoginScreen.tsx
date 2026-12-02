// import React, { useEffect, useRef, useState } from 'react';
// import { Alert, KeyboardAvoidingView, Platform, Pressable, ScrollView, Text, Vibration, View } from 'react-native';
// import Animated, { FadeIn, FadeInDown, useReducedMotion } from 'react-native-reanimated';
// import { useSafeAreaInsets } from 'react-native-safe-area-context';
// import { useDispatch } from 'react-redux';
// import type { NativeStackScreenProps } from '@react-navigation/native-stack';
// import { api, normalizeApiError, setAccessTokenInMemory } from '../../api/client';
// import { authApi } from '../../api/authApi';
// import { decodeJwt } from '../../api/jwt';
// import type { LogoutRequest } from '../../api/types';
// import { mustChangePasswordSet, sessionError, sessionStarted } from '../../store/authSlice';
// import { secureStorage } from '../../services/secureStorage';
// import { ScreenBackground } from '../../components/ScreenBackground';
// import { ActionButton } from '../../components/ActionButton';
// import { Field } from '../../components/Field';
// import { Icon } from '../../components/Icon';
// import { colors, radius } from '../../theme';
// import type { AuthStackParamList } from '../../navigation/AuthStack';
//
// type Props = NativeStackScreenProps<AuthStackParamList, 'VoterLogin'>;
// type Tab = 'voter' | 'admin';
//
// export function VoterLoginScreen({ navigation }: Props) {
//   const reduce = useReducedMotion();
//   const insets = useSafeAreaInsets();
//   const dispatch = useDispatch();
//
//   const [tab, setTab] = useState<Tab>('voter');
//   const [loginId, setLoginId] = useState('');
//   const [password, setPassword] = useState('');
//   const [submitting, setSubmitting] = useState(false);
//   const [fieldErrors, setFieldErrors] = useState<{ loginId?: string; password?: string }>({});
//   const [formError, setFormError] = useState<string | null>(null);
//
//   const taps = useRef(0);
//   const tapTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
//   useEffect(
//     () => () => {
//       if (tapTimer.current) clearTimeout(tapTimer.current);
//     },
//     [],
//   );
//
//   function onWelcomeTap() {
//     if (submitting) return;
//     taps.current += 1;
//     if (tapTimer.current) clearTimeout(tapTimer.current);
//     if (taps.current >= 5) {
//       taps.current = 0;
//       Vibration.vibrate(40);
//       switchTab(tab === 'voter' ? 'admin' : 'voter');
//       return;
//     }
//     tapTimer.current = setTimeout(() => {
//       taps.current = 0;
//     }, 1500);
//   }
//
//   function switchTab(t: Tab) {
//     if (submitting) return;
//     setTab(t);
//     setLoginId('');
//     setPassword('');
//     setFieldErrors({});
//     setFormError(null);
//   }
//
//   function validate(): boolean {
//     const e: { loginId?: string; password?: string } = {};
//     if (!loginId.trim()) e.loginId = tab === 'voter' ? 'Enter your AIN, Voter ID or email.' : 'Enter your login ID.';
//     if (!password) e.password = 'Enter your password.';
//     setFieldErrors(e);
//     return Object.keys(e).length === 0;
//   }
//
//   async function signIn(forceLogout: boolean) {
//     setSubmitting(true);
//     setFormError(null);
//     try {
//       const deviceId = await secureStorage.getOrCreateDeviceId();
//
//       // Voter tab sends `voterId`; staff tab sends `username`. Never both.
//       const payload =
//         tab === 'voter'
//           ? { voterId: loginId.trim(), password, deviceId, forceLogout }
//           : { username: loginId.trim(), password, deviceId, forceLogout };
//
//       const res = await authApi.login(payload);
//
//       // A session now exists server-side. If we reject the account, close it.
//       const abort = async (message: string) => {
//         const out: LogoutRequest = { sessionId: res.sessionId, refreshToken: res.refreshToken };
//         await api.post('/auth/logout', out).catch(() => undefined);
//         dispatch(sessionError(message));
//         setFormError(message);
//       };
//
//       let user;
//       try {
//         user = decodeJwt(res.accessToken);
//       } catch (e) {
//         await abort(e instanceof Error ? e.message : 'Invalid session token.');
//         return;
//       }
//
//       const isAdmin = user.role === 'ADMIN' || user.role === 'SUPER_ADMIN';
//       if (tab === 'voter' && user.role !== 'VOTER') {
//         await abort('These details do not match a voter account. Check your AIN, Voter ID or email.');
//         return;
//       }
//       if (tab === 'admin' && !isAdmin) {
//         await abort('This account does not have staff access.');
//         return;
//       }
//       setAccessTokenInMemory(res.accessToken);
//       await secureStorage.setTokens({
//         accessToken: res.accessToken,
//         refreshToken: res.refreshToken,
//         sessionId: res.sessionId,
//       });
//       if (res.requiresPasswordChange) dispatch(mustChangePasswordSet(true));
//       dispatch(sessionStarted(user));
//
//       // `forceLogout` is handled by the 409 retry branch below; the happy-path
//       // payload intentionally stays minimal.
//       void forceLogout;
//     } catch (err) {
//       const n = normalizeApiError(err);
//       if (n.status === 409 && n.fieldErrors?.forceAllowed === 'false') {
//         const secs = Number(n.fieldErrors.retryAfterSeconds);
//         const mins = Number.isFinite(secs) && secs > 0 ? Math.max(1, Math.ceil(secs / 60)) : null;
//         setFormError(
//           `This account is already signed in on another device. Sign out there first${
//             mins ? `, or try again in about ${mins} minute${mins === 1 ? '' : 's'}` : ''
//           }.`,
//         );
//       } else if (n.status === 409 && n.existingSessionId) {
//         Alert.alert(
//           'Already signed in elsewhere',
//           'This account is active on another device. Sign out the other device and continue here?',
//           [
//             { text: 'Cancel', style: 'cancel' },
//             {
//               text: 'Sign out other device',
//               style: 'destructive',
//               onPress: () => {
//                 // Retry once with forceLogout=true so the server closes the other session.
//                 void (async () => {
//                   try {
//                     setSubmitting(true);
//                     setFormError(null);
//                     const deviceId = await secureStorage.getOrCreateDeviceId();
//                     const payload =
//                       tab === 'voter'
//                         ? { voterId: loginId.trim(), password, deviceId, forceLogout: true }
//                         : { username: loginId.trim(), password, deviceId, forceLogout: true };
//                     await authApi.login(payload as Parameters<typeof authApi.login>[0]);
//                   } catch (e2) {
//                     setFormError(normalizeApiError(e2).message);
//                   } finally {
//                     setSubmitting(false);
//                   }
//                 })();
//               },
//             },
//           ],
//         );
//       } else {
//         if (n.status === 400 && n.fieldErrors) {
//           setFieldErrors({ loginId: n.fieldErrors.loginId, password: n.fieldErrors.password });
//         }
//         setFormError(n.message);
//       }
//     } finally {
//       setSubmitting(false);
//     }
//   }
//
//   function onSubmit() {
//     if (submitting || !validate()) return;
//     signIn(false);
//   }
//
//   return (
//     <ScreenBackground grid>
//       <KeyboardAvoidingView behavior={Platform.OS === 'ios' ? 'padding' : undefined} style={{ flex: 1 }}>
//         <ScrollView
//           keyboardShouldPersistTaps="handled"
//           showsVerticalScrollIndicator={false}
//           contentContainerStyle={{ flexGrow: 1, paddingTop: insets.top + 16, paddingBottom: insets.bottom + 24, paddingHorizontal: 16 }}
//         >
//           <Pressable onPress={onWelcomeTap} accessible={false} style={{ paddingBottom: 20 }}>
//             <Animated.View key={tab} entering={reduce ? undefined : FadeIn.duration(350)} style={{ alignItems: 'center' }}>
//               <View style={{ width: 64, height: 64, borderRadius: 32, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
//                 <Icon name={tab === 'admin' ? 'admin_panel_settings' : 'how_to_vote'} size={30} color={tab === 'admin' ? colors.secondary : colors.primary} />
//               </View>
//               {tab === 'admin' && (
//                 <View style={{ marginTop: 10, paddingHorizontal: 10, paddingVertical: 3, borderRadius: 999, backgroundColor: colors.warningSubtle }}>
//                   <Text style={{ color: colors.secondary, fontSize: 10, fontWeight: '800', letterSpacing: 1 }}>STAFF SIGN-IN</Text>
//                 </View>
//               )}
//               <Text style={{ marginTop: 14, color: colors.text, fontSize: 24, fontWeight: '700' }}>
//                 {tab === 'admin' ? 'Staff Access' : 'Welcome Back'}
//               </Text>
//               <Text style={{ marginTop: 4, color: colors.textMuted, fontSize: 14, textAlign: 'center', maxWidth: 280 }}>
//                 {tab === 'admin' ? 'For authorised administrators and observers.' : 'Sign in to access your voting portal.'}
//               </Text>
//             </Animated.View>
//           </Pressable>
//
//           <Animated.View
//             key={tab}
//             entering={reduce ? undefined : FadeInDown.duration(250)}
//             style={{ padding: 20, gap: 16, borderRadius: 16, backgroundColor: 'rgba(25,33,31,0.85)' }}
//           >
//             <Field
//               label={tab === 'voter' ? 'AIN, Voter ID or email' : 'Login ID'}
//               icon="badge"
//               value={loginId}
//               onChangeText={setLoginId}
//               error={fieldErrors.loginId}
//               autoCapitalize="none"
//               autoCorrect={false}
//               autoComplete="username"
//               textContentType="username"
//               editable={!submitting}
//               returnKeyType="next"
//             />
//             <Field
//               label="Password"
//               icon="lock"
//               value={password}
//               onChangeText={setPassword}
//               error={fieldErrors.password}
//               revealable
//               autoCapitalize="none"
//               autoComplete="password"
//               textContentType="password"
//               editable={!submitting}
//               returnKeyType="go"
//               onSubmitEditing={onSubmit}
//             />
//
//             <Pressable
//               onPress={() => navigation.navigate('ForgotPassword')}
//               accessibilityRole="button"
//               hitSlop={8}
//               style={{ alignSelf: 'flex-end', marginTop: -6 }}
//             >
//               <Text style={{ color: colors.secondary, fontSize: 12, fontWeight: '600' }}>Forgot password?</Text>
//             </Pressable>
//
//             {!!formError && (
//               <Animated.View
//                 entering={reduce ? undefined : FadeIn.duration(200)}
//                 accessibilityRole="alert"
//                 style={{ flexDirection: 'row', gap: 8, padding: 12, borderRadius: radius.md, backgroundColor: colors.dangerSubtle }}
//               >
//                 <Icon name="info" size={18} color={colors.danger} />
//                 <Text style={{ flex: 1, color: colors.danger, fontSize: 13, lineHeight: 18 }}>{formError}</Text>
//               </Animated.View>
//             )}
//
//             <ActionButton
//               label={submitting ? 'Signing in…' : 'Sign In'}
//               icon="lock_open"
//               loading={submitting}
//               onPress={onSubmit}
//               style={{ marginTop: 4 }}
//             />
//           </Animated.View>
//
//           <View style={{ alignItems: 'center', marginTop: 20, gap: 4 }}>
//             {tab === 'admin' && (
//               <Pressable
//                 onPress={() => switchTab('voter')}
//                 accessibilityRole="button"
//                 style={{ minHeight: 44, flexDirection: 'row', alignItems: 'center', gap: 4 }}
//               >
//                 <Icon name="arrow_back" size={16} color={colors.primary} />
//                 <Text style={{ color: colors.primary, fontSize: 14, fontWeight: '700' }}>Back to voter sign-in</Text>
//               </Pressable>
//             )}
//             {tab === 'voter' && (
//               <Pressable
//                 onPress={() => navigation.navigate('VoterRegister')}
//                 accessibilityRole="button"
//                 style={{ minHeight: 44, flexDirection: 'row', alignItems: 'center', gap: 4 }}
//               >
//                 <Text style={{ color: colors.textMuted, fontSize: 14 }}>New voter?</Text>
//                 <Text style={{ color: colors.primary, fontSize: 14, fontWeight: '700' }}>Register for AIN</Text>
//                 <Icon name="arrow_forward" size={16} color={colors.primary} />
//               </Pressable>
//             )}
//             <Text style={{ color: colors.textDisabled, fontSize: 11, textAlign: 'center' }}>
//               One active device per account. Civic demo project, not affiliated with INEC.
//             </Text>
//           </View>
//         </ScrollView>
//       </KeyboardAvoidingView>
//     </ScreenBackground>
//   );
// }

import React, { useEffect, useRef, useState } from 'react';
import { Alert, KeyboardAvoidingView, Platform, Pressable, ScrollView, Text, Vibration, View } from 'react-native';
import Animated, { FadeIn, FadeInDown, useReducedMotion } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useDispatch } from 'react-redux';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { api, normalizeApiError, setAccessTokenInMemory } from '../../api/client';
import { authApi } from '../../api/authApi';
import { decodeJwt } from '../../api/jwt';
import type { LogoutRequest } from '../../api/types';
import { mustChangePasswordSet, sessionError, sessionStarted } from '../../store/authSlice';
import { secureStorage } from '../../services/secureStorage';
import { ScreenBackground } from '../../components/ScreenBackground';
import { ActionButton } from '../../components/ActionButton';
import { Field } from '../../components/Field';
import { Icon } from '../../components/Icon';
import { colors, radius } from '../../theme';
import type { AuthStackParamList } from '../../navigation/AuthStack';

type Props = NativeStackScreenProps<AuthStackParamList, 'VoterLogin'>;
type Tab = 'voter' | 'admin';

export function VoterLoginScreen({ navigation }: Props) {
  const reduce = useReducedMotion();
  const insets = useSafeAreaInsets();
  const dispatch = useDispatch();

  const [tab, setTab] = useState<Tab>('voter');
  const [loginId, setLoginId] = useState('');
  const [password, setPassword] = useState('');
  const [submitting, setSubmitting] = useState(false);
  const [fieldErrors, setFieldErrors] = useState<{ loginId?: string; password?: string }>({});
  const [formError, setFormError] = useState<string | null>(null);

  const taps = useRef(0);
  const tapTimer = useRef<ReturnType<typeof setTimeout> | null>(null);
  useEffect(
    () => () => {
      if (tapTimer.current) clearTimeout(tapTimer.current);
    },
    [],
  );

  function onWelcomeTap() {
    if (submitting) return;
    taps.current += 1;
    if (tapTimer.current) clearTimeout(tapTimer.current);
    if (taps.current >= 5) {
      taps.current = 0;
      Vibration.vibrate(40);
      switchTab(tab === 'voter' ? 'admin' : 'voter');
      return;
    }
    tapTimer.current = setTimeout(() => {
      taps.current = 0;
    }, 1500);
  }

  function switchTab(t: Tab) {
    if (submitting) return;
    setTab(t);
    setLoginId('');
    setPassword('');
    setFieldErrors({});
    setFormError(null);
  }

  function validate(): boolean {
    const e: { loginId?: string; password?: string } = {};
    if (!loginId.trim()) e.loginId = tab === 'voter' ? 'Enter your AIN, Voter ID or email.' : 'Enter your login ID.';
    if (!password) e.password = 'Enter your password.';
    setFieldErrors(e);
    return Object.keys(e).length === 0;
  }

  async function signIn(forceLogout: boolean) {
    setSubmitting(true);
    setFormError(null);
    try {
      const deviceId = await secureStorage.getOrCreateDeviceId();

      // Voter tab sends `voterId`; staff tab sends `username`. Never both.
      // `forceLogout` is only present when actually forcing, so the happy-path
      // payload stays minimal.
      const payload =
        tab === 'voter'
          ? { voterId: loginId.trim(), password, deviceId, ...(forceLogout ? { forceLogout } : {}) }
          : { username: loginId.trim(), password, deviceId, ...(forceLogout ? { forceLogout } : {}) };

      const res = await authApi.login(payload);

      // A session now exists server-side. If we reject the account, surface the
      // reason immediately and then best-effort close the session.
      const abort = async (message: string) => {
        dispatch(sessionError(message));
        setFormError(message);
        const out: LogoutRequest = { sessionId: res.sessionId, refreshToken: res.refreshToken };
        await api.post('/auth/logout', out).catch(() => undefined);
      };

      let user;
      try {
        user = decodeJwt(res.accessToken);
      } catch (e) {
        await abort(e instanceof Error ? e.message : 'Invalid session token.');
        return;
      }

      const isAdmin = user.role === 'ADMIN' || user.role === 'SUPER_ADMIN';
      if (tab === 'voter' && user.role !== 'VOTER') {
        await abort('This account is not a voter account. Please use the admin sign-in.');
        return;
      }
      if (tab === 'admin' && !isAdmin) {
        await abort('This account does not have staff access.');
        return;
      }
      setAccessTokenInMemory(res.accessToken);
      await secureStorage.setTokens({
        accessToken: res.accessToken,
        refreshToken: res.refreshToken,
        sessionId: res.sessionId,
      });
      if (res.requiresPasswordChange) dispatch(mustChangePasswordSet(true));
      dispatch(sessionStarted(user));
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 409 && n.fieldErrors?.forceAllowed === 'false') {
        const secs = Number(n.fieldErrors.retryAfterSeconds);
        const mins = Number.isFinite(secs) && secs > 0 ? Math.max(1, Math.ceil(secs / 60)) : null;
        setFormError(
          `This account is already signed in on another device. Sign out there first${
            mins ? `, or try again in about ${mins} minute${mins === 1 ? '' : 's'}` : ''
          }.`,
        );
      } else if (n.status === 409 && n.existingSessionId) {
        Alert.alert(
          'Already signed in elsewhere',
          'This account is active on another device. Sign out the other device and continue here?',
          [
            { text: 'Cancel', style: 'cancel' },
            { text: 'Sign out other device', style: 'destructive', onPress: () => signIn(true) },
          ],
        );
      } else {
        if (n.status === 400 && n.fieldErrors) {
          setFieldErrors({ loginId: n.fieldErrors.loginId, password: n.fieldErrors.password });
        }
        setFormError(n.message);
      }
    } finally {
      setSubmitting(false);
    }
  }

  function onSubmit() {
    if (submitting || !validate()) return;
    signIn(false);
  }

  return (
    <ScreenBackground grid>
      <KeyboardAvoidingView behavior={Platform.OS === 'ios' ? 'padding' : undefined} style={{ flex: 1 }}>
        <ScrollView
          keyboardShouldPersistTaps="handled"
          showsVerticalScrollIndicator={false}
          contentContainerStyle={{ flexGrow: 1, paddingTop: insets.top + 16, paddingBottom: insets.bottom + 24, paddingHorizontal: 16 }}
        >
          <Pressable onPress={onWelcomeTap} accessible={false} style={{ paddingBottom: 20 }}>
            <Animated.View key={tab} entering={reduce ? undefined : FadeIn.duration(350)} style={{ alignItems: 'center' }}>
              <View style={{ width: 64, height: 64, borderRadius: 32, backgroundColor: colors.surfaceHigh, alignItems: 'center', justifyContent: 'center' }}>
                <Icon name={tab === 'admin' ? 'admin_panel_settings' : 'how_to_vote'} size={30} color={tab === 'admin' ? colors.secondary : colors.primary} />
              </View>
              {tab === 'admin' && (
                <View style={{ marginTop: 10, paddingHorizontal: 10, paddingVertical: 3, borderRadius: 999, backgroundColor: colors.warningSubtle }}>
                  <Text style={{ color: colors.secondary, fontSize: 10, fontWeight: '800', letterSpacing: 1 }}>STAFF SIGN-IN</Text>
                </View>
              )}
              <Text style={{ marginTop: 14, color: colors.text, fontSize: 24, fontWeight: '700' }}>
                {tab === 'admin' ? 'Staff Access' : 'Welcome Back'}
              </Text>
              <Text style={{ marginTop: 4, color: colors.textMuted, fontSize: 14, textAlign: 'center', maxWidth: 280 }}>
                {tab === 'admin' ? 'For authorised administrators and observers.' : 'Sign in to access your voting portal.'}
              </Text>
            </Animated.View>
          </Pressable>

          <Animated.View
            key={tab}
            entering={reduce ? undefined : FadeInDown.duration(250)}
            style={{ padding: 20, gap: 16, borderRadius: 16, backgroundColor: 'rgba(25,33,31,0.85)' }}
          >
            <Field
              label={tab === 'voter' ? 'AIN, Voter ID or email' : 'Login ID'}
              icon="badge"
              value={loginId}
              onChangeText={setLoginId}
              error={fieldErrors.loginId}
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

            <Pressable
              onPress={() => navigation.navigate('ForgotPassword')}
              accessibilityRole="button"
              hitSlop={8}
              style={{ alignSelf: 'flex-end', marginTop: -6 }}
            >
              <Text style={{ color: colors.secondary, fontSize: 12, fontWeight: '600' }}>Forgot password?</Text>
            </Pressable>

            {!!formError && (
              <Animated.View
                entering={reduce ? undefined : FadeIn.duration(200)}
                accessibilityRole="alert"
                style={{ flexDirection: 'row', gap: 8, padding: 12, borderRadius: radius.md, backgroundColor: colors.dangerSubtle }}
              >
                <Icon name="info" size={18} color={colors.danger} />
                <Text style={{ flex: 1, color: colors.danger, fontSize: 13, lineHeight: 18 }}>{formError}</Text>
              </Animated.View>
            )}

            <ActionButton
              label={submitting ? 'Signing in…' : 'Sign In'}
              icon="lock_open"
              loading={submitting}
              onPress={onSubmit}
              style={{ marginTop: 4 }}
            />
          </Animated.View>

          <View style={{ alignItems: 'center', marginTop: 20, gap: 4 }}>
            {tab === 'admin' && (
              <Pressable
                onPress={() => switchTab('voter')}
                accessibilityRole="button"
                style={{ minHeight: 44, flexDirection: 'row', alignItems: 'center', gap: 4 }}
              >
                <Icon name="arrow_back" size={16} color={colors.primary} />
                <Text style={{ color: colors.primary, fontSize: 14, fontWeight: '700' }}>Back to voter sign-in</Text>
              </Pressable>
            )}
            {tab === 'voter' && (
              <Pressable
                onPress={() => navigation.navigate('VoterRegister')}
                accessibilityRole="button"
                style={{ minHeight: 44, flexDirection: 'row', alignItems: 'center', gap: 4 }}
              >
                <Text style={{ color: colors.textMuted, fontSize: 14 }}>New voter?</Text>
                <Text style={{ color: colors.primary, fontSize: 14, fontWeight: '700' }}>Register for AIN</Text>
                <Icon name="arrow_forward" size={16} color={colors.primary} />
              </Pressable>
            )}
            <Text style={{ color: colors.textDisabled, fontSize: 11, textAlign: 'center' }}>
              One active device per account. Civic demo project, not affiliated with INEC.
            </Text>
          </View>
        </ScrollView>
      </KeyboardAvoidingView>
    </ScreenBackground>
  );
}