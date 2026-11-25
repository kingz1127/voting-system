import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { colors } from '../theme';
import { SuperAdminDashboardScreen } from '../screens/superadmin/SuperAdminDashboardScreen';
import { CandidateListScreen } from '../screens/admin/CandidateListScreen';
import { CandidateRegistrationScreen } from '../screens/admin/CandidateRegistrationScreen';
import { AssignmentsScreen } from '../screens/admin/AssignmentsScreen';
import { ElectionsScreen } from '../screens/superadmin/ElectionsScreen';

export type SuperAdminStackParamList = {
  SuperAdminDashboard: undefined;
  CandidateList: undefined;
  CandidateRegistration: undefined;
  Assignments: undefined;
  Elections: undefined;
};

const Stack = createNativeStackNavigator<SuperAdminStackParamList>();

export function SuperAdminStack() {
  return (
    <Stack.Navigator
      initialRouteName="SuperAdminDashboard"
      screenOptions={{
        headerShown: true,
        headerStyle: { backgroundColor: colors.background },
        headerTintColor: colors.text,
        headerTitleStyle: { color: colors.text, fontWeight: '700' },
        headerShadowVisible: false,
        contentStyle: { backgroundColor: colors.background },
        animation: 'slide_from_right',
      }}
    >
      <Stack.Screen name="SuperAdminDashboard" component={SuperAdminDashboardScreen} options={{ title: 'Super Admin' }} />
      <Stack.Screen name="CandidateList" component={CandidateListScreen} options={{ title: 'Candidates' }} />
      <Stack.Screen name="CandidateRegistration" component={CandidateRegistrationScreen} options={{ title: 'Register candidate' }} />
      <Stack.Screen name="Assignments" component={AssignmentsScreen} options={{ title: 'My assignments' }} />
      <Stack.Screen name="Elections" component={ElectionsScreen} options={{ title: 'Elections' }} />
    </Stack.Navigator>
  );
}