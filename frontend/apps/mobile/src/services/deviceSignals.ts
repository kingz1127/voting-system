import { Platform } from 'react-native';
import NetInfo, { NetInfoStateType } from '@react-native-community/netinfo';

/**
 * Is a VPN the active network on this phone?
 *  - Android: true / false (NetInfo reports type "vpn").
 *  - iOS: null = unknown (iOS does not expose it to apps).
 * A phone can lie about this, so the server never treats "false" as proof of
 * innocence: it also checks the request's real IP address.
 */
export async function isVpnActive(): Promise<boolean | null> {
  if (Platform.OS !== 'android') return null;
  try {
    const state = await NetInfo.fetch();
    return state.type === NetInfoStateType.vpn;
  } catch {
    return null;
  }
}
