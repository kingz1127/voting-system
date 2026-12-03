import React, { useRef, useState } from 'react';
import { Image, Text, View } from 'react-native';
import { CameraView, useCameraPermissions } from 'expo-camera';
import { ActionButton } from '../../../components/ActionButton';
import { Icon } from '../../../components/Icon';
import { Notice } from '../../../components/AuthScaffold';
import { colors } from '../../../theme';
import type { Errors, RegisterForm } from './form';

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
  const [permission, requestPermission] = useCameraPermissions();
  const [cameraOpen, setCameraOpen] = useState(false);
  const [cameraReady, setCameraReady] = useState(false);
  const [capturing, setCapturing] = useState(false);
  const [previewUri, setPreviewUri] = useState<string | null>(null);
  const [camError, setCamError] = useState<string | null>(null);
  const cameraRef = useRef<CameraView>(null);

  const verified = !!form.selfieRef;

  async function openCamera() {
    setCamError(null);
    if (!permission?.granted) {
      const res = await requestPermission();
      if (!res.granted) {
        setCamError('Camera permission is required for your face check. Enable it in Settings.');
        return;
      }
    }
    update({ selfieRef: '' });
    setPreviewUri(null);
    setCameraReady(false);
    setCameraOpen(true);
  }

  async function captureSelfie() {
    if (!cameraRef.current || !cameraReady || capturing) return;
    setCapturing(true);
    setCamError(null);
    try {
      const photo = await cameraRef.current.takePictureAsync({ quality: 0.6 });
      if (!photo?.uri) {
        setCamError('Could not capture photo. Hold steady and try again.');
        return;
      }
      setPreviewUri(photo.uri);
      setCameraOpen(false);
      // Local file URI of the photo. It is uploaded with the application on submit;
      // it is never sent to the server as text.
      update({ selfieRef: photo.uri });
    } catch {
      setCamError('Camera capture failed. Please try again.');
    } finally {
      setCapturing(false);
    }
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
        {cameraOpen ? (
          <>
            <View
              style={{
                width: 220,
                height: 270,
                borderRadius: 110,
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
            <Text style={{ color: colors.text, fontSize: 14, fontWeight: '600', textAlign: 'center' }}>
              Center your face inside the frame and look straight ahead.
            </Text>
          </>
        ) : verified ? (
          <>
            {previewUri ? (
              <Image
                source={{ uri: previewUri }}
                style={{ width: 110, height: 110, borderRadius: 55, borderWidth: 2, borderColor: colors.primary }}
                accessibilityLabel="Captured face preview"
              />
            ) : (
              <View style={{ width: 64, height: 64, borderRadius: 32, backgroundColor: colors.primaryContainer, alignItems: 'center', justifyContent: 'center' }}>
                <Icon name="check" size={36} color={colors.textOnContainer} />
              </View>
            )}
            <Text style={{ color: colors.success, fontSize: 16, fontWeight: '700' }}>Live face captured</Text>
            <Text style={{ color: colors.textMuted, fontSize: 13, textAlign: 'center' }}>
              Your live photo is attached to this application.
            </Text>
          </>
        ) : (
          <>
            <Icon name="face" size={48} color={colors.primary} />
            <Text style={{ color: colors.text, fontSize: 15, fontWeight: '600' }}>Ready for your face check</Text>
            <Text style={{ color: colors.textMuted, fontSize: 13, textAlign: 'center', lineHeight: 19 }}>
              Find good light, remove sunglasses or hats, and look directly into the front camera.
            </Text>
          </>
        )}
      </View>

      <Notice icon="lock">
        Your face photo is sensitive personal data. It is stored privately, shown only to you and the
        reviewers checking your application, and deleted if your application is rejected.
      </Notice>

      {!!camError && <Notice icon="info" tone="danger">{camError}</Notice>}
      {!!errors.selfieRef && !verified && !cameraOpen && <Notice icon="info" tone="danger">{errors.selfieRef}</Notice>}

      {cameraOpen ? (
        <View style={{ gap: 10 }}>
          <ActionButton
            label={capturing ? 'Capturing…' : cameraReady ? 'Capture live photo' : 'Starting camera…'}
            icon="photo_camera"
            loading={capturing}
            disabled={!cameraReady || busy}
            onPress={() => void captureSelfie()}
          />
          <ActionButton
            tone="ghost"
            label="Cancel"
            disabled={capturing || busy}
            onPress={() => setCameraOpen(false)}
          />
        </View>
      ) : (
        <ActionButton
          label={verified ? 'Retake photo' : 'Open front camera'}
          icon="photo_camera"
          tone={verified ? 'ghost' : 'solid'}
          disabled={busy}
          onPress={() => void openCamera()}
        />
      )}
    </View>
  );
}