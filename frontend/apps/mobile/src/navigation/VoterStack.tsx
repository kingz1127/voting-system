import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { BallotScreen } from '../screens/voter/BallotScreen';
import { VoteConfirmScreen } from '../screens/voter/VoteConfirmScreen';
import { VoteReceiptScreen } from '../screens/voter/VoteReceiptScreen';
import { LiveResultsScreen } from '../screens/voter/LiveResultsScreen';

export type VoterStackParamList = {
  Ballot: undefined;
  VoteConfirm: { officeId: string; candidateId: string; cycleId: string };
  VoteReceipt: { ballotToken: string; acceptedAt: string };
  LiveResults: undefined;
};

const Stack = createNativeStackNavigator<VoterStackParamList>();

export function VoterStack() {
  return (
    <Stack.Navigator
      initialRouteName="Ballot"
      screenOptions={{
        headerShown: true,
        headerBackTitle: 'Back',
        animation: 'slide_from_right',
        contentStyle: { backgroundColor: '#FFFFFF' },
      }}
    >
      <Stack.Screen
        name="Ballot"
        component={BallotScreen}
        options={{ title: 'Ballot' }}
      />
      <Stack.Screen
        name="VoteConfirm"
        component={VoteConfirmScreen}
        options={{ title: 'Confirm vote' }}
      />
      <Stack.Screen
        name="VoteReceipt"
        component={VoteReceiptScreen}
        options={{ title: 'Receipt', headerBackVisible: false }}
      />
      <Stack.Screen name="LiveResults" component={LiveResultsScreen} options={{ title: 'Live results' }} />
    </Stack.Navigator>
  );
}