import React from 'react';
import { render } from '@testing-library/react-native';
import { NavigationContainer } from '@react-navigation/native';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Provider } from 'react-redux';
import { configureStore } from '@reduxjs/toolkit';
import { authReducer } from '../store/authSlice';
import { VoterStack } from './VoterStack';

jest.mock('../api/electionApi', () => ({
  electionApi: { listCycles: jest.fn().mockResolvedValue([]), listOffices: jest.fn() },
}));
jest.mock('expo-camera', () => ({
  CameraView: () => null,
  useCameraPermissions: () => [{ granted: false }, jest.fn()],
}));

describe('VoterStack', () => {
  it('mounts without crashing', () => {
    const store = configureStore({ reducer: { auth: authReducer } });
    const qc = new QueryClient({ defaultOptions: { queries: { retry: false } } });
    const tree = render(
      <Provider store={store}>
        <QueryClientProvider client={qc}>
          <NavigationContainer>
            <VoterStack />
          </NavigationContainer>
        </QueryClientProvider>
      </Provider>,
    );
    expect(tree).toBeTruthy();
  });
});