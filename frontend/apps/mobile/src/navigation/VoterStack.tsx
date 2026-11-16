import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { VoterHomeScreen } from '../screens/voter/VoterHomeScreen';
import { ChangePasswordRoute } from '../screens/auth/ChangePasswordScreen';
import { colors } from '../theme';

/** VoteConfirm / VoteReceipt were folded into the Ballot tab (hold-to-cast + receipt sheet). */
export type VoterStackParamList = {
  VoterHome: undefined;
  ChangePassword: undefined;
};

const Stack = createNativeStackNavigator<VoterStackParamList>();

export function VoterStack() {
  return (
    <Stack.Navigator
      initialRouteName="VoterHome"
      screenOptions={{
        headerShown: false,
        animation: 'slide_from_right',
        contentStyle: { backgroundColor: colors.background },
      }}
    >
      <Stack.Screen name="VoterHome" component={VoterHomeScreen} />
      <Stack.Screen name="ChangePassword" component={ChangePasswordRoute} />
    </Stack.Navigator>
  );
}
