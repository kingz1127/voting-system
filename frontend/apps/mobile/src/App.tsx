import React, { useEffect } from 'react';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Provider as ReduxProvider, useDispatch } from 'react-redux';
import { store } from './store';
import { AppNavigator } from './navigation/AppNavigator';
import { registerLogoutHandler } from './api/client';
import { loggedOut } from './store/authSlice';

const queryClient = new QueryClient({
  defaultOptions: { queries: { retry: 1, refetchOnWindowFocus: false } },
});

function LogoutBridge() {
  const dispatch = useDispatch();
  useEffect(() => {
    registerLogoutHandler(() => dispatch(loggedOut()));
  }, [dispatch]);
  return null;
}

export default function App() {
  return (
    <ReduxProvider store={store}>
      <QueryClientProvider client={queryClient}>
        <SafeAreaProvider>
          <LogoutBridge />
          <AppNavigator />
        </SafeAreaProvider>
      </QueryClientProvider>
    </ReduxProvider>
  );
}