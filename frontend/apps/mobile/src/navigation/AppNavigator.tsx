import React from 'react';
import { NavigationContainer } from '@react-navigation/native';
import { useSelector } from 'react-redux';
import type { RootState } from '../store';
import { AuthStack } from './AuthStack';
import { VoterStack } from './VoterStack';

export function AppNavigator() {
  const isAuthenticated = useSelector((s: RootState) => s.auth.isAuthenticated);
  const user = useSelector((s: RootState) => s.auth.user);

  return (
    <NavigationContainer>
      {isAuthenticated && user?.role === 'VOTER' ? (
        <VoterStack />
      ) : (
        <AuthStack />
      )}
    </NavigationContainer>
  );
}