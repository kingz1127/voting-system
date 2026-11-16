// import React from 'react';
// import { createNativeStackNavigator } from '@react-navigation/native-stack';
// import { SuperAdminDashboardScreen } from '../screens/superadmin/SuperAdminDashboardScreen';
// import { CandidateListScreen } from '../screens/admin/CandidateListScreen';
// import { CandidateRegistrationScreen } from '../screens/admin/CandidateRegistrationScreen';
// import { AssignmentsScreen } from '../screens/admin/AssignmentsScreen';
//
// export type SuperAdminStackParamList = {
//   SuperAdminDashboard: undefined;
//   CandidateList: undefined;
//   CandidateRegistration: undefined;
//   Assignments: undefined;
// };
//
// const Stack = createNativeStackNavigator<SuperAdminStackParamList>();
//
// export function SuperAdminStack() {
//   return (
//     <Stack.Navigator
//       initialRouteName="SuperAdminDashboard"
//       screenOptions={{
//         headerShown: true,
//         contentStyle: { backgroundColor: '#FFFFFF' },
//         animation: 'slide_from_right',
//       }}
//     >
//       <Stack.Screen name="SuperAdminDashboard" component={SuperAdminDashboardScreen} options={{ title: 'Super Admin' }} />
//       <Stack.Screen name="CandidateList" component={CandidateListScreen} options={{ title: 'Candidates' }} />
//       <Stack.Screen name="CandidateRegistration" component={CandidateRegistrationScreen} options={{ title: 'Register candidate' }} />
//       <Stack.Screen name="Assignments" component={AssignmentsScreen} options={{ title: 'My assignments' }} />
//     </Stack.Navigator>
//   );
// }


import React from 'react';
import { createNativeStackNavigator } from '@react-navigation/native-stack';
import { SuperAdminDashboardScreen } from '../screens/superadmin/SuperAdminDashboardScreen';
import { CandidateListScreen } from '../screens/admin/CandidateListScreen';
import { CandidateRegistrationScreen } from '../screens/admin/CandidateRegistrationScreen';
import { AssignmentsScreen } from '../screens/admin/AssignmentsScreen';
import { colors } from '../theme';

export type SuperAdminStackParamList = {
  SuperAdminDashboard: undefined;
  CandidateList: undefined;
  CandidateRegistration: undefined;
  Assignments: undefined;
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
        headerTitleStyle: { fontWeight: '700' },
        headerBackTitle: 'Back',
        animation: 'slide_from_right',
        contentStyle: { backgroundColor: colors.background },
      }}
    >
      <Stack.Screen name="SuperAdminDashboard" component={SuperAdminDashboardScreen} options={{ title: 'Super Admin' }} />
      <Stack.Screen name="CandidateList" component={CandidateListScreen} options={{ title: 'Candidate Review' }} />
      <Stack.Screen name="CandidateRegistration" component={CandidateRegistrationScreen} options={{ title: 'Register Candidate' }} />
      <Stack.Screen name="Assignments" component={AssignmentsScreen} options={{ title: 'Scope & Assignments' }} />
    </Stack.Navigator>
  );
}