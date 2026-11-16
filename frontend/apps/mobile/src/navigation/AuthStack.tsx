import React, { useEffect, useState } from 'react';
import { View } from 'react-native';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { OnboardingScreen } from '../screens/auth/OnboardingScreen';
import { VoterLoginScreen } from '../screens/auth/VoterLoginScreen';
import { VoterRegisterScreen } from '../screens/auth/VoterRegisterScreen';
import { ForgotPasswordScreen } from '../screens/auth/ForgotPasswordScreen';
import { RecoveryOtpScreen } from '../screens/auth/RecoveryOtpScreen';
import { RecoveryBiometricConfirmScreen } from '../screens/auth/RecoveryBiometricConfirmScreen';
import { RecoveryCompleteScreen } from '../screens/auth/RecoveryCompleteScreen';
import { VerifyEmailScreen } from '../screens/auth/VerifyEmailScreen';
import { RegisterDoneScreen } from '../screens/auth/RegisterDoneScreen';
import { onboardingFlag } from '../services/secureStorage';
import { colors } from '../theme';

export type AuthStackParamList = {
  Onboarding: undefined;
  VoterLogin: undefined;
  VoterRegister: undefined;
  VerifyEmail: undefined;
  RegisterDone: { ain: string; email?: string };
  ForgotPassword: undefined;
  RecoveryOtp: undefined;
  RecoveryBiometric: { recoveryId: string };
  RecoveryComplete: undefined;
};

const Stack = createNativeStackNavigator<AuthStackParamList>();

export function AuthStack() {
  const [initial, setInitial] = useState<'Onboarding' | 'VoterLogin' | null>(null);

  useEffect(() => {
    onboardingFlag
      .isSeen()
      .then((seen) => setInitial(seen ? 'VoterLogin' : 'Onboarding'))
      .catch(() => setInitial('VoterLogin'));
  }, []);

  if (!initial) return <View style={{ flex: 1, backgroundColor: colors.background }} />;

  return (
    <Stack.Navigator
      initialRouteName={initial}
      screenOptions={{
        headerShown: false,
        animation: 'fade_from_bottom',
        contentStyle: { backgroundColor: colors.background },
      }}
    >
      <Stack.Screen name="Onboarding" component={OnboardingScreen} />
      <Stack.Screen name="VoterLogin" component={VoterLoginScreen} />
      <Stack.Screen name="VoterRegister" component={VoterRegisterScreen} />
      <Stack.Screen name="VerifyEmail" component={VerifyEmailScreen} />
      <Stack.Screen name="RegisterDone" component={RegisterDoneScreen} options={{ gestureEnabled: false }} />
      <Stack.Screen name="ForgotPassword" component={ForgotPasswordScreen} />
      <Stack.Screen name="RecoveryOtp" component={RecoveryOtpScreen} />
      <Stack.Screen name="RecoveryBiometric" component={RecoveryBiometricConfirmScreen} />
      <Stack.Screen name="RecoveryComplete" component={RecoveryCompleteScreen} />
    </Stack.Navigator>
  );
}
