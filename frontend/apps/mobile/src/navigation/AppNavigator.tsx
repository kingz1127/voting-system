import React from 'react';
import { NavigationContainer } from '@react-navigation/native';
import { useSelector } from 'react-redux';
import type { RootState } from '../store';
import { AuthStack } from './AuthStack';
import { VoterStack } from './VoterStack';
import { AdminStack } from './AdminStack';
import { SuperAdminStack } from './SuperAdminStack';

export function AppNavigator() {
  const isAuthenticated = useSelector((s: RootState) => s.auth.isAuthenticated);
  const user = useSelector((s: RootState) => s.auth.user);

  let inner: React.ReactNode;
  if (!isAuthenticated || !user) {
    inner = <AuthStack />;
  } else if (user.role === 'VOTER') {
    inner = <VoterStack />;
  } else if (user.role === 'SUPER_ADMIN') {
    inner = <SuperAdminStack />;
  } else {
    inner = <AdminStack />;
  }

  return <NavigationContainer>{inner}</NavigationContainer>;
}