import React, { useEffect, useState } from 'react';
import { AppState, Platform, StatusBar, Text, View } from 'react-native';
import Animated, { FadeIn, FadeOut } from 'react-native-reanimated';
import * as NavigationBar from 'expo-navigation-bar';
import { SafeAreaProvider } from 'react-native-safe-area-context';
import { QueryClient, QueryClientProvider } from '@tanstack/react-query';
import { Provider as ReduxProvider, useDispatch } from 'react-redux';
import { store } from './store';
import { AppNavigator } from './navigation/AppNavigator';
import { registerLogoutHandler } from './api/client';
import { loggedOut } from './store/authSlice';
import { Icon } from './components/Icon';
import { colors } from './theme';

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

function LaunchSplash() {
  return (
    <Animated.View
      entering={FadeIn.duration(350)}
      exiting={FadeOut.duration(300)}
      style={{
        flex: 1,
        backgroundColor: colors.background,
        alignItems: 'center',
        justifyContent: 'center',
        paddingHorizontal: 32,
      }}
    >
      {/* VoteNaija Emblem */}
      <View
        style={{
          width: 116,
          height: 116,
          borderRadius: 58,
          backgroundColor: colors.surfaceHigh,
          borderWidth: 2,
          borderColor: colors.primary,
          alignItems: 'center',
          justifyContent: 'center',
        }}
      >
        <View style={{ flexDirection: 'row', gap: 4, marginBottom: 6 }}>
          <View style={{ width: 7, height: 14, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
          <View style={{ width: 7, height: 14, borderRadius: 1, backgroundColor: colors.textOnContainer }} />
          <View style={{ width: 7, height: 14, borderRadius: 1, backgroundColor: colors.primaryContainer }} />
        </View>
        <Icon name="how_to_vote" size={38} color={colors.primary} />
      </View>

      {/* Text underneath */}
      <Text style={{ marginTop: 22, color: colors.text, fontSize: 28, fontWeight: '800', letterSpacing: 0.5 }}>
        VoteNaija
      </Text>
      <Text style={{ marginTop: 6, color: colors.primary, fontSize: 12, fontWeight: '700', letterSpacing: 1.5, textTransform: 'uppercase' }}>
        Nigerian Digital Voting System
      </Text>
      <Text style={{ marginTop: 12, color: colors.textMuted, fontSize: 13, textAlign: 'center', lineHeight: 19 }}>
        Encrypted Ballots · Verifiable Tally · Secret Vote
      </Text>
    </Animated.View>
  );
}

export default function App() {
  const [showSplash, setShowSplash] = useState(true);

  useEffect(() => {
    const t = setTimeout(() => setShowSplash(false), 3000);
    return () => clearTimeout(t);
  }, []);

  useEffect(() => {
    if (Platform.OS !== 'android') return;
    const hideSystemBars = async () => {
      await NavigationBar.setPositionAsync('absolute');
      await NavigationBar.setVisibilityAsync('hidden');
      await NavigationBar.setBehaviorAsync('overlay-swipe');
    };
    void hideSystemBars();
    const sub = AppState.addEventListener('change', (state) => {
      if (state === 'active') void hideSystemBars();
    });
    return () => sub.remove();
  }, []);

  return (
    <ReduxProvider store={store}>
      <QueryClientProvider client={queryClient}>
        <SafeAreaProvider>
          <StatusBar hidden translucent backgroundColor="transparent" />
          <LogoutBridge />
          {showSplash ? <LaunchSplash /> : <AppNavigator />}
        </SafeAreaProvider>
      </QueryClientProvider>
    </ReduxProvider>
  );
}