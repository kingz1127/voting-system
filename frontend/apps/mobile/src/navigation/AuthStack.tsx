import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { VoterLoginScreen } from '../screens/auth/VoterLoginScreen';
import { AdminLoginScreen } from '../screens/auth/AdminLoginScreen';

export type AuthStackParamList = {
  VoterLogin: undefined;
  AdminLogin: undefined;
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
      <Stack.Screen name="AdminLogin" component={AdminLoginScreen} />
    </Stack.Navigator>
  );
}