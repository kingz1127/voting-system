# Nigerian Voting System — Web Client

React + Vite single-page application for public election information, voter services, and admin dashboards. Deployed to GitHub Pages.

## Screens

| Screen | Path | Description |
|--------|------|-------------|
| Landing | `/` | Project overview, disclaimer, role-based entry points |
| Live Results (public) | `/results` | Real-time election results via REST polling + STOMP-over-SockJS WebSocket |
| Voter Lookup | `/lookup` | AIN-based voter lookup (displays "no matching record" until backend public endpoint exists) |
| Voter Login | `/login` | Voter authentication (Voter ID + password) |
| Voter Profile | `/voter/profile` | Voter registration details + download/share demo voter ID card (PDF) |
| Voter Ballot | `/voter/ballot` | Ballot selection and vote casting |
| Vote Confirmation | `/voter/confirm` | Review and confirm vote before casting |
| Vote Receipt | `/voter/receipt` | Ballot token receipt after successful vote |
| Admin Login | `/admin/login` | Super Admin / Admin authentication |
| Admin Dashboard | `/admin` | Role-scoped admin dashboard |
| Super Admin | `/super-admin` | Election management, admin assignment, audit log viewer |

## Live Results

The live results page (`/results`) shows aggregate candidate counts for the selected election cycle and office:

- **REST polling:** `GET /live-results/{cycleId}/{officeId}/snapshot` every 5 seconds as fallback
- **WebSocket push:** STOMP-over-SockJS to `wss://<tally-service>/ws`, subscribing to `/topic/live-results/{cycleId}/{officeId}`
- **No votes yet:** Gracefully shows "No votes tallied yet for this race"
- **Force-closed:** Purges candidate listings and displays termination banner
- **Naturally ended:** Shows final verified aggregates with "WINNER / ELECTED" badge

See `frontend/docs/frontend-completion-report.md` for the full screen-by-screen status.

## Prerequisites

- Node 20 LTS
- Backend gateway reachable (default `http://localhost:8080` in dev)

## Install

```bash
cd frontend/apps/web
npm install
```

## Develop

```bash
# Start dev server (proxies API to backend gateway via Vite)
npm run dev

# Type-check
npm run typecheck

# Build for production
npm run build

# Preview production build locally
npm run preview

# Run tests
npm run test
```

## Environment

| Variable | Default | Description |
|----------|---------|-------------|
| `VITE_API_BASE_URL` | `''` | Empty in dev (Vite proxy handles routing); set to gateway origin in production |
| `VITE_WS_BASE_URL` | `ws://localhost:8089` | WebSocket base URL for live results STOMP connection |

Copy `.env.example` to `.env` and fill in production values.

## Deployment

### GitHub Pages (primary)

Push to `main` triggers `.github/workflows/deploy-pages.yml`, which builds `frontend/apps/web` and deploys the `dist/` folder.

One-time: in GitHub repo Settings → Pages, set **Build and deployment → Source = GitHub Actions**.

### Install page (QR codes)

`<pages-url>/install.html` serves `frontend/apps/web/public/install.html`. Update the APK/TestFlight download URLs there after your first mobile EAS build.

## Tech Stack

- React 18.2 + TypeScript 5.6
- Vite 5.4 + TanStack Query 5.59
- Tailwind CSS 3.4 + Framer Motion 11.11
- Axios 1.7.7 (HTTP client)
- Zustand 5.0.1 (lightweight state)
- Vitest 2.1.4 + Testing Library (unit tests)

## Voter ID Card (Demo)

Signed-in voters can download and share their demo voter ID card at `/voter/profile`:

- **Download:** Generates a print-friendly 2-page card (front + back) using the browser's print dialog. Choose "Save as PDF" to download.
- **Share:** Uses the Web Share API if available; otherwise copies the App Identity Number (AIN) to the clipboard.
- **Contents:** VIN, AIN, full name, state, LGA, ward, date of birth, registration status, senatorial district, federal constituency, and optional face photo.
- **Disclaimer:** Every card is clearly marked "DEMO — NOT AN OFFICIAL DOCUMENT — NOT AFFILIATED WITH INEC." It cannot be used for voting or official identification.

## Related Docs

- `frontend/docs/frontend-guide.md` — Local setup, coding conventions, backend contract
- `frontend/docs/frontend-completion-report.md` — Screen-by-screen implementation status
- `docs/api-reference.md` — Backend REST + WebSocket contract
- `docs/local-development.md` — Backend local runtime setup