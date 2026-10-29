function required(name: string, value: string | undefined): string {
  if (!value || value.trim() === '') {
    throw new Error(
      `Missing required environment variable ${name}. ` +
        `Copy .env.example to .env and fill it in.`,
    );
  }
  return value;
}

export const config = {
  apiBaseUrl: required('VITE_API_BASE_URL', import.meta.env.VITE_API_BASE_URL),
  wsBaseUrl: required('VITE_WS_BASE_URL', import.meta.env.VITE_WS_BASE_URL),
  appName: 'Nigerian Political Voting System — Demo',
  disclaimer:
    'This is a personal/portfolio project. It is not affiliated with INEC and is not an official election platform.',
  supportEmail: 'support@example.com',
} as const;