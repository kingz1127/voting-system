# Batch 10: Super Admin "Elections" + force-close screen, and a fix for unreadable admin screens
Apply after batches 1-9 and the backend patch. Copy `src/` over `mobile/src/` (overwrites). No new packages or permissions.

## 1. Fix: admin screens were unreadable since batch 1
Batch 1 made the theme dark (light text), but `AdminStack` and `SuperAdminStack` still forced a WHITE screen background, so every admin and
Super Admin screen showed pale text on white. Both navigators now use the dark background and header colours.

## 2. New: Super Admin > Elections
- Lists every election (live, upcoming, closed, force-closed) with its dates and, for closed ones, how and when it closed and why.
- "Close early..." (only on live/upcoming elections) opens the force-close sheet. The call is `POST /elections/{id}/force-close {reason}`.
- Safeguards before the button unlocks, all three required:
  1. a written reason, 10 to 500 characters (shown publicly),
  2. typing the phrase `CLOSE <year>` (e.g. CLOSE 2027; a typo does not unlock),
  3. holding the red button for 3 seconds (releasing early cancels). Screen-reader users get a yes/no confirmation instead.
- The sheet states exactly what is permanently deleted (votes and "has voted" marks, the hash-chained tally, live results, candidates and
  their photos) and what is kept (the election record with the reason and closer, and a permanent audit log).
- After success it explains the wipe runs in the background (usually seconds) and refreshes the list.

## Files
navigation/{AdminStack,SuperAdminStack}.tsx, screens/superadmin/{SuperAdminDashboardScreen,ElectionsScreen,ForceCloseSheet}.tsx,
components/HoldToConfirmButton.tsx, api/electionAdminApi.ts, utils/forceClose.ts

## Password re-entry (done): the server now requires it too
The sheet asks for the Super Admin's PASSWORD. Closing is two calls:
1. `POST /auth/step-up {password, action, resourceId}` -> auth-service checks the password and returns a 2-minute token valid only for
   THIS election and THIS user. After 5 wrong passwords in 15 minutes it answers 429.
2. `POST /elections/{id}/force-close` with header `X-Step-Up-Token`. election-service rejects (403) a missing, expired, forged, or
   someone-else's / another-election's token. The password never reaches election-service.
The sheet clears the password as soon as it is used. All FOUR safeguards must be satisfied: reason, typed phrase, password, 3-second hold.
Backend switch: off by default; see backend-patch/README.md "Part 4" to turn it on (needs the same STEPUP_SECRET in auth and election).
A second-approver workflow was not built; say if you want it.

## Not restyled
The other admin screens (candidate list/registration, assignments, admin dashboard) keep their old layout; they are now readable on the dark
theme but not redesigned. Creating an election is still API-only: this batch adds viewing and closing, not creating.
