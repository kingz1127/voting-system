# Frontend — Nigerian Political Voting System (Demo)

React Native (mobile) and React + Vite (web) clients for the Nigerian Political Voting System.

**This is a personal/portfolio project. It is not affiliated with INEC and is not an official election platform.** See the [root README](../README.md) for the full disclaimer and backend documentation.

---

## Prerequisites

- **Node 20 LTS**
- **Backend running** at `http://localhost:8080` — see [root README](../README.md#local-docker-stack). Without it, no screen past the landing page will work.
- For mobile:
  - iOS: **Xcode 15** + CocoaPods (macOS only)
  - Android: **Android Studio** + **SDK 34** + **JDK 17**
  - A running emulator/simulator, or a physical device on the same network as your backend

---

## Repository layout

```
frontend/
├── package.json                npm workspaces root
├── shared/                     Types and enums shared by both apps
│   ├── constants/
│   └── types/
├── apps/
│   ├── web/                    React + Vite
│   │   ├── src/
│   │   └── package.json
│   └── mobile/                 React Native 0.75.4
│       ├── src/
│       ├── android/            Generated locally (see Mobile setup)
│       ├── ios/                Generated locally (see Mobile setup)
│       └── package.json
└── docs/
```

The `apps/mobile/android/` and `apps/mobile/ios/` folders are **not committed** — they are generated on first setup (see [Mobile setup](#mobile-setup-first-time)). This is a deliberate trade-off: those folders contain ~500 machine-specific files that bloat the repo and create portability issues. They can be regenerated in under a minute.

---

## Install

```bash
cd frontend
npm install
```

---

## Web

```bash
cp apps/web/.env.example apps/web/.env
npm run web:dev
# → http://localhost:5173
```

Public routes (no login):
- `/` — landing page
- `/results` — public live results
- `/login` — voter login
- `/admin/login` — admin/super admin login

Authenticated routes (role-gated):
- `/voter/ballot` — ballot (VOTER only)
- `/voter/vote/:officeId` — vote confirmation (VOTER only) — requires live facial cross-check token
- `/voter/receipt` — vote receipt (VOTER only)
- `/admin` — admin dashboard (ADMIN only)
- `/super-admin` — super admin dashboard (SUPER_ADMIN only)
- `/support/pending` — voter verification queue (SUPPORT only) — SUPPORT can approve/reject voters, view selfies, resend OTP

---

## Mobile setup (first time)

If `apps/mobile/android/` and `apps/mobile/ios/` are absent:

```bash
cd frontend

# 1. Scaffold a clean RN 0.75.4 project in a temp dir
npx @react-native-community/cli@latest init NigerianVotingApp \
  --version 0.75.4 \
  --directory "$USERPROFILE/Temp/NigerianVotingApp" \
  --skip-install \
  --pm npm

# 2. Copy ONLY the native folders into apps/mobile
cp -r "$USERPROFILE/Temp/NigerianVotingApp/android" apps/mobile/android
cp -r "$USERPROFILE/Temp/NigerianVotingApp/ios"     apps/mobile/ios

# 3. Do NOT copy index.js, app.json, babel.config.js, metro.config.js,
#    or App.tsx from the scaffold — the committed versions in this repo
#    already include the correct monorepo resolution and reanimated
#    babel plugin. The scaffold would overwrite them with vanilla ones.

# 4. Install
cd apps/mobile
npm install

# 5. iOS only
# cd ios && pod install && cd ..
```

The committed `babel.config.js` and `metro.config.js` are load-bearing. Do not replace them with the scaffold's versions, or `@nv/shared` imports and Reanimated hooks will fail at runtime.

### Running the mobile app

**Android emulator:**
```bash
cd frontend/apps/mobile
npm start -- --reset-cache     # terminal 1
npm run android                # terminal 2
```

**iOS simulator** (macOS only):
```bash
cd frontend/apps/mobile
npm start -- --reset-cache     # terminal 1
npm run ios                    # terminal 2
```

**Physical device:** edit `apps/mobile/src/constants/config.ts` to use your machine's LAN IP in `DEV_API_BASE_URL`. For Android, `adb reverse tcp:8080 tcp:8080` is an alternative that lets you keep `localhost` as the base URL without an IP edit.

---

## Emulator / device networking

The default `config.ts` uses:

| Target | API base URL |
|---|---|
| Android emulator | `http://10.0.2.2:8080` (special alias → host's `127.0.0.1`) |
| iOS simulator | `http://localhost:8080` (shares host network) |
| Physical device | Set `DEV_API_BASE_URL` to your LAN IP, or use `adb reverse` |

If the app boots but login fails with "Network request failed", check that the backend is listening on an interface reachable from the device:

```bash
netstat -ano | findstr :8080
# 0.0.0.0:8080 or [::]:8080 → reachable from LAN
# 127.0.0.1:8080           → emulator can reach it, physical devices cannot
```

For physical devices on Windows, Windows Defender Firewall may block inbound connections to `8080` and `8089`. Allow them for the Private network profile only.

---

## Tests and typecheck

```bash
cd frontend
npm run typecheck                     # both apps
npm --workspace apps/web run test     # Vitest
npm --workspace apps/mobile run test  # Jest
```

Tests do not require the backend. They mock the API client.

---

## Backend contract assumptions

The frontend was written against `backend/docs/api-reference.md` (Batch 11.3). These assumptions are load-bearing — if the backend changes shape, typecheck will fail by design, and the fix is always in one file.

| Assumption | Location to change if wrong |
|---|---|
| `POST /auth/login` accepts `{voterId \| username, password, deviceId}`; returns `{accessToken, refreshToken, expiresIn, biometricRequired}` | `shared/types/auth.types.ts` |
| `accessToken` **is** the `challengeToken` when `biometricRequired: true` (unverified assumption — confirm with backend) | `apps/*/src/api/authApi.ts` |
| JWT contains `sub` (UUID) and `role` claims; the client decodes them locally without signature verification | `apps/*/src/api/jwt.ts` |
| Error responses follow RFC 9457 Problem Details + `correlationId` | `shared/types/common.types.ts`, `apps/*/src/api/client.ts` |
| `deviceId` is persistent per device (Keychain on mobile, localStorage on web) | `apps/mobile/src/services/secureStorage.ts`, `apps/web/src/services/deviceId.ts` |

If the backend contract changes, change `shared/types/*` first. Both apps will fail to compile — that is the signal to update the client code.

---

## Known frontend-deferred work

These are real gaps, not bugs. Each maps to a documented backend limitation or a deferred phase.

| Item | Why deferred | Resolution |
|---|---|---|
| Facial capture on identity registration | Backend has no selfie-upload endpoint — `selfieRef` field has no documented upload path | Blocked on backend |
| Vote-time selfie + `biometricProof` signing | The signature scheme for `/auth/login/biometric-confirm` is undocumented | Blocked on backend |
| Candidate list on ballot | Backend `GET /ballot/me` returns empty `candidates` arrays — candidate-service integration deferred | Backend fix required |
| Turnout chart | `votedCount` in `/voters/stats` is always `0` | Backend fix required |
| Live results before election close | Per-candidate totals are only broadcast after close; the UI handles both shapes | Not a frontend issue |
| Candidate registration (web) | Needs the exact response shape of `GET /admin/assignments/{adminId}` | Phase 4.5 once known |
| Mobile Admin / Super Admin screens | Same dependency | Phase 4.5 |
| Receipt verification ("verify my vote") | No `GET /votes/{ballotToken}` endpoint | Backend feature required |

Full list with severity and workarounds: [root README → Known Limitations](../README.md#known-limitations).

---

## Debugging tips

**Metro cache causes phantom errors.** After changing `babel.config.js`, `metro.config.js`, `index.js`, or any import path, restart Metro with `--reset-cache`:

```bash
npm start -- --reset-cache
```

Do not just hot-reload — a stale transform cache can keep serving the old bundle for minutes.

**Hot reload preserves the navigation stack.** After editing `AuthStack.tsx` or `AppNavigator.tsx`, cold-restart the app (swipe away on Android, double-home + swipe up on iOS) — not just press `r` in Metro. The mounted navigator keeps the old screen tree alive through a hot reload.

**Vite dev server port conflict.** `npm run web:dev` fails with `EADDRINUSE` if port 5173 is taken. Kill the stale process or change the port in `vite.config.ts`.

**Metro port conflict.** Same as Vite, on port 8081. `netstat -ano | grep :8081` then `taskkill //F //PID <pid>` on Windows.

---

## Backend access for development

If you are running the backend with `docker compose up` from `backend/`, the frontend will work out of the box — no configuration beyond ensuring the base URLs point at the right host for your target (see Emulator / device networking).

If the backend is running on a different machine or port, adjust:

- **Web:** `apps/web/.env` → `VITE_API_BASE_URL`, `VITE_WS_BASE_URL`
- **Mobile:** `apps/mobile/src/constants/config.ts` → `DEV_API_BASE_URL`, `DEV_WS_BASE_URL`

The live results WebSocket runs on `ws://localhost:8089/ws` directly (not the gateway at 8080). This is a documented backend gap.

---

## Disclaimer

**This is not an official Nigerian election platform.** It is not affiliated with INEC. It is not connected to NIMC. It is not suitable for legally binding elections.

All rights reserved until a license is added to the repository root.