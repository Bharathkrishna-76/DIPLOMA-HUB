# Diploma Study Hub

Centralized digital learning platform for Diploma / Polytechnic students across all 28 Indian States and 8 Union Territories.

## Key Capabilities

- **National-to-College Academic Hierarchy**: `India > State/UT > Diploma Education Board > College > Branch > Semester > Subject > Material` with configurable visibility scopes (`NATIONAL`, `STATE`, `BOARD`, `COLLEGE`).
- **Strict 3-Role Access Control**:
  - **Student**: Google Sign-In, onboarding & editable academic preferences, browse/search/filter published materials, in-app authenticated PDF reader, Firestore + Room synced bookmarks, notifications, Light/Dark/System themes.
  - **Staff**: Dedicated Staff Dashboard for uploading PDFs within assigned branch/state/board/college scopes, tracking pending/approved/rejected submissions, and editing or resubmitting rejected documents (cannot self-approve).
  - **Super Admin**: Complete 18-module Governance Console with live analytics, one-tap India academic catalog seeding (all 28 States + 8 UTs, boards, colleges, branches, semesters, subjects), staff provisioning, approval queue, announcements, immutable audit logs, and global configuration (`appConfig/global`).
- **Trusted Cloud Run Backend (`backend/`)**: Verifies Firebase ID tokens and Firebase App Check tokens, enforces all 7 PDF streaming authorization gates, stores PDFs privately in Google Drive (`DiplomaStudyHub/States/<State>/<Board>/<College>/<Branch>/<Semester>/<Category>/`) via OAuth 2.0 credentials loaded from Google Cloud Secret Manager, and dispatches deduplicated FCM topic notifications.
- **CI/CD & Distribution**: GitHub Actions workflows for Android CI, signed tag releases with SHA-256 checksums, secret/security scanning, automated unit + Firestore rules emulator tests, and a GitHub Pages informational & download site (`docs/`).

## Repository Layout

- `app/` — Android Kotlin + Jetpack Compose + Material 3 + Room + DataStore + Firebase Auth/Firestore client
- `backend/` — Node.js + TypeScript Cloud Run service (Firebase Admin SDK, Google Drive API v3, Secret Manager, FCM)
- `firestore.rules`, `firestore.indexes.json`, `firebase-blueprint.json`, `firestore.test.js` — Hardened zero-trust database schema, rules, and emulator test suite
- `.github/workflows/` — `android-ci.yml`, `release.yml`, `security.yml`, `testing.yml`
- `docs/` — GitHub Pages site (`index.html`, `styles.css`, `privacy.html`) and guides (`SETUP.md`, `DEPLOYMENT.md`, `TESTING_CHECKLIST.md`)

## Documentation

- [Setup Guide](docs/SETUP.md)
- [Cloud Run & GitHub Deployment Guide](docs/DEPLOYMENT.md)
- [Verification & Testing Checklist](docs/TESTING_CHECKLIST.md)
