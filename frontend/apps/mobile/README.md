# Nigerian Voting System — Mobile Client

React Native (Expo) mobile application for voter identity registration, ballot casting, vote receipts, live results, and admin dashboards. Built with EAS Build for iOS and Android.

## Screens

| Screen | Status | Notes |
|--------|--------|-------|
| Login | ✅ | Voter ID + password; admin login via long-press on "Welcome" |
| Forgot Password | ❌ | Web-side verification page exists at `/auth/verify-otp`; mobile deferred |
| Identity Registration (selfie) | ⚠️ | Blocked on backend selfie upload endpoint |
| Email Verification | ✅ | Mobile-side rendering; web page at `/auth/verify-otp` |
| Voter Registration | ⚠️ | Blocked on same selfie-upload gap |
| Ballot | ✅ | Ballot selection and vote casting |
| Vote Confirmation | ✅ | Review and confirm vote before casting |
| Vote Receipt | ✅ | Ballot token receipt after successful vote |
| Live Results | ✅ | Real-time results via REST polling + STOMP-over-SockJS |
| Profile | ❌ | Deferred to Phase 5 |
| Device Settings | ❌ | Deferred to Phase 5 |
| Admin Dashboard | ✅ | Role-scoped admin dashboard |
| Candidate Registration | ✅ | Photo upload not available (backend blocker) |
| Verification Queue | ⚠️ | Web-only on mobile; candidate review available |
| Super Admin Dashboard | ✅ | Full aggregate dashboard |
| Election Setup | ❌ | Web-only via Super Admin dashboard |
| Force-Close Election | ❌ | Deferred |
| Admin Assignment | ⚠️ | Read-only on mobile; create/edit is web-only |
| Audit Log Viewer | ❌ | Deferred |

See `frontend/docs/frontend-completion-report.md` for the full screen-by-screen status.

## Live Results

The live results screen shows aggregate candidate counts for the selected election cycle and office:

- **REST polling:** `GET /live-results/{cycleId}/{officeId}/snapshot` as fallback
- **WebSocket push:** STOMP-over-SockJS to the tally-service WS endpoint
- **Auto-reconnect:** Exponential backoff with jitter, capped at 30 seconds
- **Socket give-up:** Falls back to polling after 12 seconds if WebSocket unavailable

## Selfie / Face Photo

Selfie capture during voter registration requires:

- **Format:** JPEG or PNG only
- **Size:** Under 2 MB
- **Dimensions:** Minimum 300×300 pixels, maximum 4000×4000 pixels
- **Aspect ratio:** Between 0.75 and 1.33 (roughly square or portrait)

Client-side validation runs before upload to give immediate feedback. The backend also validates file type (magic bytes), dimensions, and aspect ratio, returning HTTP 400 with a descriptive message on failure.

**Note:** Selfie upload to identity-service is currently blocked — the backend has no `POST /identity/selfies` presigned URL endpoint. See `frontend/docs/frontend-completion-report.md` for details.

## Prerequisites

- Node 20 LTS
- For iOS: Xcode 15 + CocoaPods
- For Android: Android Studio + SDK 34
- Backend gateway running (see `docs/local-development.md`)
- Expo account for EAS builds

## Install

```bash
cd frontend/apps/mobile
npm install
```

## Develop

```bash
# Start Metro bundler
npm start

# Run on Android
npm run android

# Run on iOS
npm run ios

# Type-check
npm run typecheck

# Run tests
npm test

# Lint
npm run lint
```

## Build (EAS)

One-time setup:

```bash
npx eas init   # Links to your Expo account
```

Then build:

```bash
npx eas build --platform android   # Produces APK/AAB
npx eas build --platform ios       # Produces IPA (Apple Developer account needed for store builds)
```

After the first build, update the download URLs in `frontend/apps/web/public/install.html` so the QR codes point to your real APK/TestFlight links.

## Environment

Copy `.env.example` to `.env` and fill in values for the API base URL and WebSocket base URL.

## Tech Stack

- React Native 0.74.5 + Expo 51
- TypeScript 5.3
- React Navigation 6 + Redux Toolkit 2.2
- TanStack Query 5.59 + Axios 1.7.7
- @stomp/stompjs 7 + sockjs-client (STOMP WebSocket)
- expo-camera (selfie capture)
- react-native-keychain (secure token storage)
- react-native-geolocation-service (jurisdiction checks)
- react-native-html-to-pdf (vote receipts)
- Jest 29 + React Native Testing Library (unit tests)

## Related Docs

- `frontend/docs/frontend-guide.md` — Local setup, coding conventions, backend contract
- `frontend/docs/frontend-completion-report.md` — Screen-by-screen implementation status
- `docs/api-reference.md` — Backend REST + WebSocket contract
- `docs/local-development.md` — Backend local runtime setup