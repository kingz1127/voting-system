import React, { useEffect, useState } from 'react';
import { Alert, Pressable, Text, View } from 'react-native';
import Animated, { FadeInRight, useReducedMotion } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { normalizeApiError } from '../../api/client';
import { registrationApi } from '../../api/registrationApi';
import { registrationStore, type PendingRegistration } from '../../services/secureStorage';
import { SELFIE_UPLOAD_MARKER } from '../../utils/selfie';
import type { NigerianState } from '../../constants/nigeria';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { Icon } from '../../components/Icon';
import { colors } from '../../theme';
import type { AuthStackParamList } from '../../navigation/AuthStack';
import { EMPTY_FORM, FIELD_STEP, STEP_LABELS, residenceState, validateStep, type Errors, type RegisterForm } from './register/form';
import { IdentityStep } from './register/IdentityStep';
import { LocationStep } from './register/LocationStep';
import { FaceStep } from './register/FaceStep';
import { ReviewStep } from './register/ReviewStep';

type Props = NativeStackScreenProps<AuthStackParamList, 'VoterRegister'>;

const TITLES = [
  { title: 'Create your civic identity', subtitle: 'Your details must match your official records.', icon: 'badge' },
  { title: 'Where do you vote?', subtitle: 'This places you in the right polling jurisdiction.', icon: 'location_on' },
  { title: 'Face check', subtitle: 'A quick live check confirms you are a real person.', icon: 'face' },
  { title: 'Review and submit', subtitle: 'Check everything before you send your application.', icon: 'fact_check' },
];

export function VoterRegisterScreen({ navigation }: Props) {
  const reduce = useReducedMotion();
  const [loaded, setLoaded] = useState(false);
  const [pending, setPending] = useState<PendingRegistration | null>(null);
  const [step, setStep] = useState(0);
  const [form, setForm] = useState<RegisterForm>(EMPTY_FORM);
  const [errors, setErrors] = useState<Errors>({});
  const [busy, setBusy] = useState(false);
  const [formError, setFormError] = useState<string | null>(null);

  useEffect(() => {
    registrationStore
      .get()
      .then((p) => {
        if (p?.stage === 'VERIFY_EMAIL') {
          navigation.replace('VerifyEmail');
          return;
        }
        setPending(p);
        setLoaded(true);
      })
      .catch(() => setLoaded(true));
  }, [navigation]);

  function update(patch: Partial<RegisterForm>) {
    setForm((f) => ({ ...f, ...patch }));
    // clear errors for the fields being edited
    setErrors((e) => {
      const next = { ...e };
      for (const k of Object.keys(patch)) delete next[k];
      if ('password' in patch || 'confirm' in patch) {
        delete next.password;
        delete next.confirm;
      }
      return next;
    });
  }

  function back() {
    if (busy) return;
    if (step > 0) setStep(step - 1);
    else navigation.goBack();
  }

  function next() {
    const e = validateStep(step, form);
    setErrors(e);
    if (Object.keys(e).length === 0) {
      setFormError(null);
      setStep(step + 1);
    }
  }

  /** Voter profile step. 409 = already submitted (e.g. an earlier attempt timed out): continue. */
  async function submitVoter(p: PendingRegistration) {
    try {
      await registrationApi.registerVoter({
        userId: p.userId,
        appIdentityNumber: p.appIdentityNumber,
        fullName: p.fullName,
        registeredState: p.registeredState as NigerianState,
        registeredLga: p.registeredLga,
        registeredWard: p.registeredWard,
        email: p.email,
        dateOfBirth: p.dateOfBirth,
      }, p.selfieRef); // p.selfieRef holds the LOCAL photo file URI; it is uploaded, never sent as text
    } catch (err) {
      if (normalizeApiError(err).status !== 409) throw err;
    }
    await registrationStore.set({ ...p, stage: 'VERIFY_EMAIL' });
    navigation.replace('VerifyEmail');
  }

  async function retryVoter() {
    if (!pending || busy) return;
    setBusy(true);
    setFormError(null);
    try {
      await submitVoter(pending);
    } catch (err) {
      setFormError(normalizeApiError(err).message);
    } finally {
      setBusy(false);
    }
  }

  async function submit() {
    if (busy) return;
    const state = residenceState(form);
    if (!form.stateOfOrigin || !state) return;
    setBusy(true);
    setFormError(null);

    let p: PendingRegistration;
    try {
      const res = await registrationApi.registerIdentity({
        fullName: form.fullName.trim(),
        dateOfBirth: form.dateOfBirth,
        stateOfOrigin: form.stateOfOrigin,
        lgaOfOrigin: form.lgaOfOrigin.trim(),
        stateOfResidence: state,
        email: form.email.trim().toLowerCase(),
        selfieRef: SELFIE_UPLOAD_MARKER, // never send the device file path to the server
        password: form.password,
      });
      p = {
        identityId: res.id,
        userId: res.userId,
        appIdentityNumber: res.appIdentityNumber,
        email: form.email.trim().toLowerCase(),
        fullName: form.fullName.trim(),
        selfieRef: form.selfieRef,
        registeredState: state,
        registeredLga: form.registeredLga.trim(),
        registeredWard: form.registeredWard.trim(),
        dateOfBirth: form.dateOfBirth,
        stage: 'VOTER',
      };
      await registrationStore.set(p);
    } catch (err) {
      const n = normalizeApiError(err);
      if (n.status === 400 && n.fieldErrors) {
        const fe: Errors = {};
        let first = 99;
        for (const [k, v] of Object.entries(n.fieldErrors)) {
          if (k in FIELD_STEP) {
            fe[k === 'registeredState' ? 'stateOfResidence' : k] = v;
            first = Math.min(first, FIELD_STEP[k]);
          }
        }
        if (first !== 99) {
          setErrors(fe);
          setStep(first);
        }
      }
      setFormError(
        n.status === 0
          ? 'No response from the server. If you already received an email code, use "I already have a code" below.'
          : n.message,
      );
      setBusy(false);
      return;
    }

    try {
      await submitVoter(p);
    } catch (err) {
      setPending(p);
      setFormError(
        `Your identity ${p.appIdentityNumber} was created, but sending your voter application failed: ${normalizeApiError(err).message}`,
      );
    } finally {
      setBusy(false);
    }
  }

  function discard() {
    Alert.alert(
      'Discard this registration?',
      'Your email is already registered, so you would need to use a different email to start again.',
      [
        { text: 'Keep', style: 'cancel' },
        {
          text: 'Discard',
          style: 'destructive',
          onPress: async () => {
            await registrationStore.clear();
            setPending(null);
            setFormError(null);
          },
        },
      ],
    );
  }

  const footer = (
    <View style={{ alignItems: 'center', gap: 2 }}>
      <Pressable onPress={() => navigation.navigate('VerifyEmail')} style={{ minHeight: 40, justifyContent: 'center' }} accessibilityRole="button">
        <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>I already have a code</Text>
      </Pressable>
      <Pressable onPress={() => navigation.navigate('VoterLogin')} style={{ minHeight: 40, flexDirection: 'row', alignItems: 'center', gap: 4 }} accessibilityRole="button">
        <Text style={{ color: colors.textMuted, fontSize: 13 }}>Already registered?</Text>
        <Text style={{ color: colors.primary, fontSize: 13, fontWeight: '700' }}>Sign in</Text>
      </Pressable>
    </View>
  );

  if (!loaded) return <AuthScaffold title="Register for AIN"><View /></AuthScaffold>;

  // Identity exists but the voter application was not sent yet.
  if (pending) {
    return (
      <AuthScaffold
        title="Finish your application"
        subtitle={`Your identity ${pending.appIdentityNumber} is created. One step is left.`}
        icon="pending_actions"
        onBack={() => navigation.goBack()}
      >
        <GlassCard>
          {!!formError && <Notice icon="info" tone="danger">{formError}</Notice>}
          <ActionButton label="Send application" icon="send" loading={busy} onPress={retryVoter} />
          <Pressable onPress={discard} style={{ alignItems: 'center', minHeight: 36, justifyContent: 'center' }} accessibilityRole="button">
            <Text style={{ color: colors.textMuted, fontSize: 13, fontWeight: '600' }}>Discard and start over</Text>
          </Pressable>
        </GlassCard>
      </AuthScaffold>
    );
  }

  const meta = TITLES[step];
  const last = step === STEP_LABELS.length - 1;

  return (
    <AuthScaffold
      title={meta.title}
      subtitle={meta.subtitle}
      icon={meta.icon}
      onBack={back}
      track={{ labels: STEP_LABELS, current: step }}
      footer={footer}
    >
      <Animated.View key={step} entering={reduce ? undefined : FadeInRight.duration(240)} style={{ gap: 16 }}>
        {step === 0 && <IdentityStep form={form} update={update} errors={errors} busy={busy} />}
        {step === 1 && <LocationStep form={form} update={update} errors={errors} busy={busy} />}
        {step === 2 && <FaceStep form={form} update={update} errors={errors} busy={busy} />}
        {step === 3 && <ReviewStep form={form} onEdit={setStep} />}

        {!!formError && <Notice icon="info" tone="danger">{formError}</Notice>}

        <ActionButton
          label={last ? 'Submit application' : 'Continue'}
          icon={last ? 'send' : undefined}
          trailingIcon={last ? undefined : 'arrow_forward'}
          loading={busy}
          disabled={step === 2 && !form.selfieRef}
          onPress={last ? submit : next}
        />
        {last && (
          <View style={{ flexDirection: 'row', gap: 6, justifyContent: 'center', alignItems: 'center' }}>
            <Icon name="lock" size={12} color={colors.textDisabled} />
            <Text style={{ color: colors.textDisabled, fontSize: 11 }}>Your password is never stored on this device.</Text>
          </View>
        )}
      </Animated.View>
    </AuthScaffold>
  );
}