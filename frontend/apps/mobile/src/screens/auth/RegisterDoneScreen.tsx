import React from 'react';
import { Text, View } from 'react-native';
import Animated, { ZoomIn } from 'react-native-reanimated';
import type { NativeStackScreenProps } from '@react-navigation/native-stack';
import { AuthScaffold, GlassCard, Notice } from '../../components/AuthScaffold';
import { ActionButton } from '../../components/ActionButton';
import { Icon } from '../../components/Icon';
import { colors } from '../../theme';
import type { AuthStackParamList } from '../../navigation/AuthStack';

type Props = NativeStackScreenProps<AuthStackParamList, 'RegisterDone'>;

export function RegisterDoneScreen({ route, navigation }: Props) {
  const { ain, email } = route.params;
  return (
    <AuthScaffold title="Application submitted" subtitle="Your email is verified and your application is with our review team.">
      <GlassCard tone="success">
        <Animated.View entering={ZoomIn.duration(350)} style={{ alignItems: 'center', paddingVertical: 8 }}>
          <View style={{ width: 72, height: 72, borderRadius: 36, backgroundColor: colors.primaryContainer, alignItems: 'center', justifyContent: 'center' }}>
            <Icon name="check" size={40} color={colors.textOnContainer} />
          </View>
        </Animated.View>
        <View style={{ alignItems: 'center', gap: 4 }}>
          <Text style={{ color: colors.textMuted, fontSize: 12, fontWeight: '600', letterSpacing: 0.8 }}>YOUR APP IDENTITY NUMBER</Text>
          <Text selectable style={{ color: colors.secondary, fontSize: 22, fontWeight: '800', letterSpacing: 1 }}>{ain}</Text>
          <Text style={{ color: colors.textMuted, fontSize: 11 }}>Press and hold to copy</Text>
        </View>
      </GlassCard>
      <Notice icon="info">
        {`Your official Voter ID will be emailed${email ? ` to ${email}` : ''} once a support officer approves your application. You can sign in with your AIN or email.`}
      </Notice>
      <ActionButton label="Go to Sign In" icon="lock_open" onPress={() => navigation.reset({ index: 0, routes: [{ name: 'VoterLogin' }] })} />
    </AuthScaffold>
  );
}
