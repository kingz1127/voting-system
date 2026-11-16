import React, { useEffect, useRef, useState } from 'react';
import { Alert, PermissionsAndroid, Platform, Text, View } from 'react-native';
import { ActionButton } from '../../../components/ActionButton';
import { Icon } from '../../../components/Icon';
import { Notice } from '../../../components/AuthScaffold';
import { LivenessSensorView, type LivenessChallenge } from '../../../components/LivenessSensorView';
import { colors } from '../../../theme';
import type { Errors, RegisterForm } from './form';

const sleep = (ms: number) => new Promise<void>((r) => setTimeout(r, ms));

async function requestCameraPermission(): Promise<boolean> {
  if (Platform.OS !== 'android') return true;
  try {
    const granted = await PermissionsAndroid.request(PermissionsAndroid.PERMISSIONS.CAMERA, {
      title: 'Camera access for the face check',
      message: 'VoteNaija needs the camera to confirm you are a live person.',
      buttonPositive: 'Allow camera',
    });
    return granted === PermissionsAndroid.RESULTS.GRANTED;
  } catch {
    return false;
  }
}

export function FaceStep({
  form,
  update,
  errors,
  busy,
}: {
  form: RegisterForm;
  update: (p: Partial<RegisterForm>) => void;
  errors: Errors;
  busy: boolean;
}) {
  const [active, setActive] = useState(false);
  const [challenge, setChallenge] = useState<LivenessChallenge>('FRAME_FACE');
  const alive = useRef(true);
  useEffect(() => {
    alive.current = true;
    return () => {
      alive.current = false;
    };
  }, []);

  const verified = !!form.selfieRef;

  async function start() {
    if (!(await requestCameraPermission())) {
      Alert.alert('Camera permission denied', 'Enable the camera in Settings to continue.');
      return;
    }
    setActive(true);
    // NOTE: simulated challenge sequence (same as before). Replace with a real
    // camera capture + upload; selfieRef below is then the stored image key.
    for (const c of ['FRAME_FACE', 'BLINK', 'STABILIZE', 'SUCCESS'] as LivenessChallenge[]) {
      if (!alive.current) return;
      setChallenge(c);
      await sleep(c === 'SUCCESS' ? 800 : 1600);
    }
    if (!alive.current) return;
    update({ selfieRef: `s3://mobile-captures/${Date.now()}-face.jpg` });
    setActive(false);
  }

  return (
    <View style={{ gap: 16 }}>
      <View
        style={{
          padding: 16,
          gap: 12,
          borderRadius: 16,
          alignItems: 'center',
          backgroundColor: verified ? colors.successSubtle : colors.surface,
          borderWidth: 1.5,
          borderColor: verified ? colors.success : errors.selfieRef ? colors.danger : colors.border,
        }}
      >
        {active ? (
          <LivenessSensorView challenge={challenge} />
        ) : verified ? (
          <>
            <View style={{ width: 64, height: 64, borderRadius: 32, backgroundColor: colors.primaryContainer, alignItems: 'center', justifyContent: 'center' }}>
              <Icon name="check" size={36} color={colors.textOnContainer} />
            </View>
            <Text style={{ color: colors.success, fontSize: 16, fontWeight: '700' }}>Live person verified</Text>
            <Text style={{ color: colors.textMuted, fontSize: 13, textAlign: 'center' }}>Your face check is saved with this application.</Text>
          </>
        ) : (
          <>
            <Icon name="face" size={48} color={colors.primary} />
            <Text style={{ color: colors.text, fontSize: 15, fontWeight: '600' }}>Ready for your face check</Text>
            <Text style={{ color: colors.textMuted, fontSize: 13, textAlign: 'center', lineHeight: 19 }}>
              Find good light, remove sunglasses, and look at the camera. You will be asked to blink once.
            </Text>
          </>
        )}
      </View>

      {!!errors.selfieRef && !verified && <Notice icon="info" tone="danger">{errors.selfieRef}</Notice>}

      {!active && (
        <ActionButton
          label={verified ? 'Retake' : 'Start face check'}
          icon="photo_camera"
          tone={verified ? 'ghost' : 'solid'}
          disabled={busy}
          onPress={() => {
            update({ selfieRef: '' });
            start();
          }}
        />
      )}
    </View>
  );
}
