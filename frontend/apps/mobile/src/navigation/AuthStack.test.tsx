import React from 'react';
import { render, screen } from '@testing-library/react-native';
import { NavigationContainer } from '@react-navigation/native';
import { Provider } from 'react-redux';
import { configureStore } from '@reduxjs/toolkit';
import { authReducer } from '../store/authSlice';
import { AuthStack } from './AuthStack';

jest.mock('../services/secureStorage', () => ({
  secureStorage: {
    setTokens: jest.fn(),
    getTokens: jest.fn().mockResolvedValue(null),
    clearTokens: jest.fn(),
    getOrCreateDeviceId: jest.fn().mockResolvedValue('test-device'),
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
    // VoterLogin renders "Welcome" title; RolePicker had "Welcome" too, but
    // its buttons "I'm a voter" and "I'm an administrator" must be absent.
    expect(await screen.findByText('Welcome')).toBeTruthy();
    expect(screen.queryByText(/i'm a voter/i)).toBeNull();
    expect(screen.queryByText(/i'm an administrator/i)).toBeNull();
    // And the voter field label must be present.
    expect(screen.getByText('Voter ID')).toBeTruthy();
  });

  it('does not render "Admin username" until navigated to AdminLogin', () => {
    renderStack();
    expect(screen.queryByText(/admin username/i)).toBeNull();
  });
});