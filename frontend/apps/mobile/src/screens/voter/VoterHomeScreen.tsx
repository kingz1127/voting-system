import React, { useEffect, useRef, useState } from 'react';
import { Alert, View } from 'react-native';
import { useDispatch } from 'react-redux';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { authApi } from '../../api/authApi';
import { setAccessTokenInMemory } from '../../api/client';
import { loggedOut } from '../../store/authSlice';
import { AppHeader } from '../../components/AppHeader';
import { BottomTabBar, type TabItem } from '../../components/BottomTabBar';
import { ScreenBackground } from '../../components/ScreenBackground';
import { useVoterHub } from '../../hooks/useVoterHub';
import { initials } from '../../utils/format';
import type { VoterStackParamList } from '../../navigation/VoterStack';
// import { AuditScreen } from './AuditScreen';
import { AuditScreen } from './audit/AuditScreen';
import { BallotScreen } from './BallotScreen';
import { LiveResultsScreen } from './LiveResultsScreen';
import { VoterHubScreen } from './home/VoterHubScreen';

type Props = NativeStackScreenProps<VoterStackParamList, 'VoterHome'>;
type TabKey = 'home' | 'ballot' | 'results' | 'audit';

const TABS: TabItem<TabKey>[] = [
  { key: 'home', label: 'Home/Card', icon: 'badge' },
  { key: 'ballot', label: 'Ballot', icon: 'how_to_vote' },
  { key: 'results', label: 'Live Results', icon: 'analytics' },
  { key: 'audit', label: 'Audit', icon: 'lock_reset' },
];

export function VoterHomeScreen(props: Props) {
  const dispatch = useDispatch();
  const hub = useVoterHub();
  const [active, setActive] = useState<TabKey>('home');
  // Mount a tab on first visit and keep it mounted (no reload flicker when switching back).
  const [visited, setVisited] = useState<Set<TabKey>>(new Set(['home']));

  function go(k: TabKey) {
    setVisited((v) => (v.has(k) ? v : new Set(v).add(k)));
    setActive(k);
  }

  const first = useRef(true);
  useEffect(() => {
    return props.navigation.addListener('focus', () => {
      if (first.current) {
        first.current = false;
        return;
      }
      hub.reload();
    });
  }, [props.navigation, hub.reload]); // eslint-disable-line react-hooks/exhaustive-deps

  async function signOut() {
    await authApi.logout().catch(() => undefined);
    setAccessTokenInMemory(null);
    dispatch(loggedOut());
  }

  function openMenu() {
    Alert.alert('Account', hub.profile.data?.fullName ?? undefined, [
      { text: 'Change password', onPress: () => props.navigation.navigate('ChangePassword') },
      { text: 'Sign out', style: 'destructive', onPress: signOut },
      { text: 'Cancel', style: 'cancel' },
    ]);
  }

  const pane = (k: TabKey, node: React.ReactNode) =>
    visited.has(k) ? <View style={{ flex: 1, display: active === k ? 'flex' : 'none' }}>{node}</View> : null;

  return (
    <ScreenBackground>
      <AppHeader initials={initials(hub.profile.data?.fullName ?? '')} onAvatarPress={openMenu} />
      <View style={{ flex: 1 }}>
        {pane('home', <VoterHubScreen hub={hub} onGoToBallot={() => go('ballot')} onGoToResults={() => go('results')} />)}
        {pane('ballot', <BallotScreen hub={hub} onVoteCast={hub.reload} />)}
        {pane('results', <LiveResultsScreen hub={hub} visible={active === 'results'} />)}
        {pane('audit', <AuditScreen hub={hub} visible={active === 'audit'} />)}
      </View>
      <BottomTabBar tabs={TABS} active={active} onChange={go} />
    </ScreenBackground>
  );
}
