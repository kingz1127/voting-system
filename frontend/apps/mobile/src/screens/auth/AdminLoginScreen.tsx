import React, { useState } from 'react';
import { KeyboardAvoidingView, Platform, Pressable, ScrollView, Text, View } from 'react-native';
import Animated, { FadeIn, useReducedMotion } from 'react-native-reanimated';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { useDispatch } from 'react-redux';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { authApi } from '../../api/authApi';
import { normalizeApiError, setAccessTokenInMemory } from '../../api/client';
import { decodeJwt } from '../../api/jwt';
import { mustChangePasswordSet, sessionError, sessionStarted } from '../../store/authSlice';
import { ActionButton } from '../../components/ActionButton';
import { Field } from '../../components/Field';
import { Icon } from '../../components/Icon';
import { Notice } from '../../components/AuthScaffold';
import { ScreenBackground } from '../../components/ScreenBackground';
import { colors } from '../../theme';
import { config } from '../../constants/config';
import { secureStorage } from '../../services/secureStorage';
import type { AuthStackParamList } from '../../navigation/AuthStack';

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

      // auth-service reads a single identifier field: `loginId` (admin username).
      const payload = {
        loginId: username.trim(),
        password,
        deviceId,
      };
      const res = await authApi.login(payload);

      if (res.requiresPasswordChange) {
        dispatch(mustChangePasswordSet(true));
      }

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

      dispatch(sessionStarted(user));
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.fieldErrors) {
        const { loginId, ...rest } = n.fieldErrors;
        setFieldErrors(loginId ? { ...rest, username: loginId } : rest);
      }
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