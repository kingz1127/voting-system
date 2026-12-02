import React from 'react';
import { render, screen } from '@testing-library/react-native';
import { NavigationContainer } from '@react-navigation/native';
import { Provider } from 'react-redux';
import { configureStore } from '@reduxjs/toolkit';
import { authReducer } from '../store/authSlice';
import { AuthStack } from './AuthStack';

jest.mock('expo-camera', () => ({
  CameraView: () => null,
  useCameraPermissions: () => [{ granted: false }, jest.fn()],
}));

jest.mock('../services/secureStorage', () => ({
  secureStorage: {
    setTokens: jest.fn(),
    getTokens: jest.fn().mockResolvedValue(null),
    clearTokens: jest.fn(),
    getOrCreateDeviceId: jest.fn().mockResolvedValue('test-device'),
  },
  onboardingFlag: {
    isSeen: jest.fn().mockResolvedValue(true),
    markSeen: jest.fn().mockResolvedValue(undefined),
  },
}));

function renderStack() {
  const store = configureStore({ reducer: { auth: authReducer } });
  return render(
    <Provider store={store}>
      <NavigationContainer>
        <AuthStack />
      </NavigationContainer>
    </Provider>,
  );
}

describe('AuthStack', () => {
  it('mounts VoterLogin as the initial screen (regression: RolePicker must not appear)', async () => {
    renderStack();
    expect(await screen.findByText(/welcome/i)).toBeTruthy();
    expect(screen.queryByText(/i'm a voter/i)).toBeNull();
    expect(screen.queryByText(/i'm an administrator/i)).toBeNull();
    expect(screen.getByText('AIN, Voter ID or email')).toBeTruthy();
  });

  it('does not render "Admin username" until navigated to AdminLogin', async () => {
    renderStack();
    await screen.findByText(/welcome/i);
    expect(screen.queryByText(/admin username/i)).toBeNull();
  });
});