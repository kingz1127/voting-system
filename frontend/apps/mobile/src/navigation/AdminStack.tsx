import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { AdminDashboardScreen } from '../screens/admin/AdminDashboardScreen';
import { CandidateListScreen } from '../screens/admin/CandidateListScreen';
import { CandidateRegistrationScreen } from '../screens/admin/CandidateRegistrationScreen';
import { AssignmentsScreen } from '../screens/admin/AssignmentsScreen';

export type AdminStackParamList = {
  AdminDashboard: undefined;
  CandidateList: undefined;
  CandidateRegistration: undefined;
  Assignments: undefined;
};

const Stack = createNativeStackNavigator<AdminStackParamList>();

export function AdminStack() {
  return (
    <Stack.Navigator
      initialRouteName="AdminDashboard"
      screenOptions={{
        headerShown: true,
        contentStyle: { backgroundColor: '#FFFFFF' },
        animation: 'slide_from_right',
      }}
    >
      <Stack.Screen name="AdminDashboard" component={AdminDashboardScreen} options={{ title: 'Admin' }} />
      <Stack.Screen name="CandidateList" component={CandidateListScreen} options={{ title: 'Candidates' }} />
      <Stack.Screen name="CandidateRegistration" component={CandidateRegistrationScreen} options={{ title: 'Register candidate' }} />
      <Stack.Screen name="Assignments" component={AssignmentsScreen} options={{ title: 'My assignments' }} />
    </Stack.Navigator>
  );
}