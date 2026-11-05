import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { VoterLoginScreen } from '../screens/auth/VoterLoginScreen';
import { AdminLoginScreen } from '../screens/auth/AdminLoginScreen';
import { VoterRegisterScreen } from '../screens/auth/VoterRegisterScreen';
import { RecoveryBiometricConfirmScreen } from '../screens/auth/RecoveryBiometricConfirmScreen';

export type AuthStackParamList = {
  VoterLogin: undefined;
  VoterRegister: undefined;
  AdminLogin: undefined;
  RecoveryBiometric: { recoveryId: string };
};

const Stack = createNativeStackNavigator<AuthStackParamList>();

export function AuthStack() {
  return (
    <Stack.Navigator
      initialRouteName="VoterLogin"
      screenOptions={{
        headerShown: false,
        animation: 'fade_from_bottom',
        contentStyle: { backgroundColor: '#FFFFFF' },
      }}
    >
      <Stack.Screen name="VoterLogin" component={VoterLoginScreen} />
      <Stack.Screen name="VoterRegister" component={VoterRegisterScreen} />
      <Stack.Screen name="AdminLogin" component={AdminLoginScreen} />
      <Stack.Screen name="RecoveryBiometric" component={RecoveryBiometricConfirmScreen} />
    </Stack.Navigator>
  );
}