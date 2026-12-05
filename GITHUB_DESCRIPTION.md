# Nigerian Political Voting System — GitHub Project Description

## Short Description (for GitHub repo "About" section)

A microservices-based Nigerian election simulation platform with voter selfie verification, facial cross-check at vote time, geo-jurisdiction enforcement, SUPPORT/Admin/SuperAdmin RBAC, pagination, and database indexing. Built with Java Spring Boot, React + Vite (web), and React Native (mobile). Educational/portfolio project — not affiliated with INEC.

## Full Description (for README)

The Nigerian Political Voting System is a personal, educational microservices voting platform that models Nigerian election structures: Presidential, Governor, Senate, House of Representatives, Chairman, and Councillor.

### Key Features

- **Role-Based Access Control (RBAC):** Four roles — `VOTER`, `ADMIN`, `SUPPORT`, `SUPER_ADMIN`. SUPPORT owns the voter review queue (approve/reject voters, resend OTP); ADMIN and SUPER_ADMIN are excluded from support pages. ADMIN cannot approve voters flagged as manipulation/duplicate suspects.
- **Selfie Verification:** Voters submit a selfie during registration. The photo must show full face and both eyes, no glasses/masks/objects, clear well-lit background, minimum 600×600 px. Backend validates dimensions, aspect ratio, file type, and brightness.
- **Facial Cross-Check at Vote Time:** Before casting a vote, the voter's live facial capture is cross-checked against the selfie on file.
- **Geo-Jurisdiction Enforcement:** Location is captured at vote time. Voters outside Nigeria or outside their registered state/LGA cannot vote. VPN/anonymizer detection included.
- **Election Protection:** A Super Admin cannot force-close an election that is already ACTIVE — force-close is only permitted on SCHEDULED elections.
- **Anti-Fraud:** Duplicate/manipulation-suspect detection on registration. Revoked accounts (voter, admin, support, candidate) are fully removed and cannot re-register.
- **Pagination & Filtering:** All list endpoints (voters, election cycles, pending review) are paginated with filtering by state, LGA, and verification status.
- **Database Indexing:** Strategic indexes on status, state, LGA, user ID, AIN, voter ID, and duplicate-suspect flag for query performance.
- **Architecture:** 12 Java microservices (Spring Boot 3, Java 17, PostgreSQL, Kafka), React + Vite web frontend, React Native mobile frontend, Docker Compose / Kubernetes deployment.

### Tech Stack

- **Backend:** Java 17, Spring Boot 3, Spring Data JPA, Spring Security, Kafka, PostgreSQL (Supabase), Docker, Kubernetes
- **Frontend (Web):** React 18, Vite, TypeScript, TanStack Query, Tailwind CSS
- **Frontend (Mobile):** React Native 0.75.4, TypeScript, Expo/EAS, React Navigation
- **CI/CD:** GitHub Actions, GitHub Pages, Render

### ⚠️ Disclaimer

This is NOT an official Nigerian election system. It is NOT affiliated with INEC or NIMC. It is NOT suitable for legally binding public elections. It is a personal portfolio and educational project suitable for simulations and non-official association elections (student unions, cooperatives, clubs).
