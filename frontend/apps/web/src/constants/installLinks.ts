// ── EAS install targets ────────────────────────────────────────────────────
// Update these two URLs after each successful EAS build.
//
//   Android: expo.dev → your project → Builds → the finished build →
//            "Artifacts" → copy the .apk download URL
//   iOS:     expo.dev → Builds → the finished build → after it's processed by
//            App Store Connect, TestFlight → external group → "Public Link"
//
// Example after your first Android build:
//   android: 'https://expo.dev/artifacts/eas/abc123def456.apk'
//
// Until you paste a real URL, the buttons link to your EAS builds page so
// nobody lands on a broken link.
// ──────────────────────────────────────────────────────────────────────────

const EAS_PROJECT_BUILDS =
  'https://expo.dev/accounts/kingz1127/projects/nigerian-voting-app/builds';

export const INSTALL_LINKS = {
  android: EAS_PROJECT_BUILDS,
  ios: EAS_PROJECT_BUILDS,
} as const;

// export const INSTALL_LINKS = {
//   android: 'https://expo.dev/artifacts/eas/abc123.apk',
//   ios: 'https://testflight.apple.com/join/XXXXXXXX',
// } as const;