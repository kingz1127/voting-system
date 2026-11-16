import React from 'react';
import { NavigationContainer, type LinkingOptions } from '@react-navigation/native';
import { useSelector } from 'react-redux';
import type { RootState } from '../store';
import { AuthStack } from './AuthStack';
import { VoterStack } from './VoterStack';
import { AdminStack } from './AdminStack';
import { SuperAdminStack } from './SuperAdminStack';
import { ChangePasswordScreen } from '../screens/auth/ChangePasswordScreen';

const linking: LinkingOptions<any> = {
  prefixes: ['nvoting://', 'https://votingapp.local'],
  config: {
    screens: {
      VoterLogin: 'login',
      RecoveryBiometric: 'recovery',
    },
  },
};

export function AppNavigator() {
  const isAuthenticated = useSelector((s: RootState) => s.auth.isAuthenticated);
  const user = useSelector((s: RootState) => s.auth.user);
  const mustChangePassword = useSelector((s: RootState) => s.auth.mustChangePassword);

  let inner: React.ReactNode;
  if (!isAuthenticated || !user) {
    inner = <AuthStack />;
  } else if (mustChangePassword) {
    // Login returned requiresPasswordChange: nothing else is reachable until done.
    inner = <ChangePasswordScreen forced />;
  } else if (user.role === 'VOTER') {
    inner = <VoterStack />;
  } else if (user.role === 'SUPER_ADMIN') {
    inner = <SuperAdminStack />;
  } else {
    inner = <AdminStack />;
  }

  return <NavigationContainer linking={linking}>{inner}</NavigationContainer>;
}
