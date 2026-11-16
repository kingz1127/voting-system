import { Platform } from 'react-native';

/**
 * In dev, Android emulator needs 10.0.2.2 to reach host localhost.
 * In release builds these come from native config (react-native-config)
 * — that's a Phase 5 concern. For Phase 1 the dev defaults are hardcoded.
 */




const DEV_API_BASE_URL = Platform.select({
  android: 'http://10.77.73.102:8080',
  ios: 'http://localhost:8080',
  default: 'http://localhost:8080',
})!;

const DEV_WS_BASE_URL = Platform.select({
  android: 'ws://10.0.2.2:8089',
  ios: 'ws://localhost:8089',
  default: 'ws://localhost:8089',
})!;

export const config = {
  apiBaseUrl: DEV_API_BASE_URL,
  wsBaseUrl: DEV_WS_BASE_URL,
  appName: 'Nigerian Political Voting System — Demo',
  disclaimer:
    'This is a personal/portfolio project. It is not affiliated with INEC and is not an official election platform.',
  supportEmail: 'support@example.com',
} as const;