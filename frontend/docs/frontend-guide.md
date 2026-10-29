# Frontend Guide

**Backend contract version this guide is verified against:** Batch 11.3
(`docs/api-reference.md`).

If the backend changes shape, update `shared/types/*.ts` FIRST — a compile
error in both apps is the fastest way to catch drift.

---

## Local setup

### Prerequisites

- Node 20 LTS
- For mobile: Xcode 15 + CocoaPods (iOS), Android Studio + SDK 34 (Android),
  and a running backend (see `docs/local-development.md` in the backend repo)
- The backend gateway reachable at `http://localhost:8080`

### Install

```bash
cd nigerian-voting-system-frontend
npm install