import React, { useEffect, useRef, useState } from 'react';
import { Modal, Pressable, Text, View } from 'react-native';
import { useSafeAreaInsets } from 'react-native-safe-area-context';
import { CameraView, useCameraPermissions } from 'expo-camera';
import { colors } from '../theme';
import { ActionButton } from './ActionButton';
import { Icon } from './Icon';
import { Notice } from './AuthScaffold';

export function FaceVerifySheet({
  visible,
  onCancel,
  onVerified,
}: {
  visible: boolean;
  onCancel: () => void;
  onVerified: () => void;
}) {
  const insets = useSafeAreaInsets();
  const [permission, requestPermission] = useCameraPermissions();
  const [cameraReady, setCameraReady] = useState(false);
  const [capturing, setCapturing] = useState(false);
  const [error, setError] = useState<string | null>(null);
  const cameraRef = useRef<CameraView>(null);

  useEffect(() => {
    if (!visible) {
      setCameraReady(false);
      setCapturing(false);
      setError(null);
      return;
    }
    if (permission && !permission.granted) {
      void requestPermission();
    }
  }, [visible, permission, requestPermission]);

  async function verifyAndCast() {
    if (!permission?.granted) {
      const res = await requestPermission();
      if (!res.granted) {
        setError('Camera permission is required to verify your face before voting.');
        return;
      }
      return;
    }
    if (!cameraRef.current || !cameraReady || capturing) return;
    setCapturing(true);
    setError(null);
    try {
      const photo = await cameraRef.current.takePictureAsync({ quality: 0.5 });
      if (!photo?.uri) {
        setError('Could not capture your face. Look directly at the camera and try again.');
        return;
      }
      onVerified();
    } catch {
      setError('Camera verification failed. Please try again.');
    } finally {
      setCapturing(false);
    }
  }

  return (
    <Modal visible={visible} transparent animationType="slide" onRequestClose={onCancel} statusBarTranslucent>
      <Pressable style={{ flex: 1, backgroundColor: colors.overlay }} onPress={capturing ? undefined : onCancel} accessibilityLabel="Close" />
      <View style={{ backgroundColor: colors.surfaceHigh, borderTopLeftRadius: 20, borderTopRightRadius: 20, padding: 20, paddingBottom: insets.bottom + 16, gap: 14 }}>
        <View style={{ alignSelf: 'center', width: 44, height: 5, borderRadius: 3, backgroundColor: colors.surfaceHighest }} />

        <View style={{ flexDirection: 'row', alignItems: 'center', gap: 10 }}>
          <View style={{ width: 40, height: 40, borderRadius: 20, backgroundColor: colors.primarySubtle, alignItems: 'center', justifyContent: 'center' }}>
            <Icon name="face" size={22} color={colors.primary} />
          </View>
          <View style={{ flex: 1 }}>
            <Text style={{ color: colors.text, fontSize: 18, fontWeight: '700' }}>Verify your face to cast vote</Text>
            <Text style={{ color: colors.textMuted, fontSize: 12 }}>Confirms you are the registered voter holding this device.</Text>
          </View>
        </View>

        {permission?.granted ? (
          <View style={{ alignItems: 'center', paddingVertical: 4 }}>
            <View
              style={{
                width: 200,
                height: 240,
                borderRadius: 100,
                overflow: 'hidden',
                borderWidth: 3,
                borderColor: colors.primary,
                backgroundColor: colors.surfaceLowest,
              }}
            >
              <CameraView
                ref={cameraRef}
                facing="front"
                style={{ flex: 1 }}
                onCameraReady={() => setCameraReady(true)}
              />
            </View>
          </View>
        ) : (
          <Notice icon="photo_camera">Allow camera access so we can verify your face before casting your ballot.</Notice>
        )}

        {!!error && <Notice icon="info" tone="danger">{error}</Notice>}

        <ActionButton
          label={
            !permission?.granted
              ? 'Allow camera'
              : capturing
                ? 'Verifying…'
                : cameraReady
                  ? 'Verify face & cast ballot'
                  : 'Starting camera…'
          }
          icon="verified_user"
          loading={capturing}
          disabled={!!permission?.granted && !cameraReady}
          onPress={() => void verifyAndCast()}
        />
        <ActionButton tone="ghost" label="Cancel" disabled={capturing} onPress={onCancel} />
      </View>
    </Modal>
  );
}