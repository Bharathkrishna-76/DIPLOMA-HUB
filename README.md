# Diploma Study Hub

[![Android CI](../../actions/workflows/android-ci.yml/badge.svg)](../../actions/workflows/android-ci.yml)
[![Automated Test Suite](../../actions/workflows/testing.yml/badge.svg)](../../actions/workflows/testing.yml)
[![Security & Secret Scan](../../actions/workflows/security.yml/badge.svg)](../../actions/workflows/security.yml)
[![CodeQL Analysis](../../actions/workflows/codeql.yml/badge.svg)](../../actions/workflows/codeql.yml)
[![Deploy Firestore Rules](../../actions/workflows/deploy-firestore-rules.yml/badge.svg)](../../actions/workflows/deploy-firestore-rules.yml)
[![Backend Uptime Monitor](../../actions/workflows/uptime-monitor.yml/badge.svg)](../../actions/workflows/uptime-monitor.yml)
[![Deploy GitHub Pages](../../actions/workflows/pages.yml/badge.svg)](../../actions/workflows/pages.yml)

Centralized digital learning platform for Diploma / Polytechnic students across all 28 Indian States and 8 Union Territories.

- **Releases & Signed APKs:** [GitHub Releases](../../releases)
- **Download Website, QR Code, Changelog & Status Dashboard:** Published automatically to GitHub Pages via [`3. Deploy GitHub Pages`](../../actions/workflows/pages.yml) from `docs/`

## Key Capabilities

- **National-to-College Academic Hierarchy**: `India > State/UT > Diploma Education Board > College > Branch > Semester > Subject > Material` with configurable visibility scopes (`NATIONAL`, `STATE`, `BOARD`, `COLLEGE`).
- **Strict 3-Role Access Control**:
  - **Student**: Google Sign-In, onboarding & editable academic preferences, browse/search/filter published materials, in-app authenticated PDF reader, Firestore + Room synced bookmarks, notifications, Light/Dark/System themes.
  - **Staff**: Dedicated Staff Dashboard with bottom navigation, animated upload progress, uploading PDFs within assigned branch/state/board/college scopes, tracking pending/approved/rejected submissions, and editing or resubmitting rejected documents (cannot self-approve).
  - **Super Admin**: Complete Governance Console organized into clean category navigation with live analytics, one-tap India academic catalog seeding (all 28 States + 8 UTs, boards, colleges, branches, semesters, subjects), staff provisioning, approval queue, announcements, immutable audit logs, and global configuration (`appConfig/global`).
- **Trusted Cloud Run Backend (`backend/`)**: Verifies Firebase ID tokens and Firebase App Check tokens, enforces all 7 PDF streaming authorization gates, stores PDFs privately in Google Drive (`DiplomaStudyHub/States/<State>/<Board>/<College>/<Branch>/<Semester>/<Category>/`) via OAuth 2.0 credentials loaded from Google Cloud Secret Manager, and dispatches deduplicated FCM topic notifications.
- **Automated CI/CD, Security & Distribution**:
  - Gated release pipeline: every Test Release (`release-test.yml`, retaining the latest 7 successful test builds) and Production Rollout (`release.yml`) requires Security Scan, Backend Tests, and Firestore Rules Emulator Tests to pass first.
  - Continuous security: Gitleaks secret scanning, custom Android security/Play policy audit (`audit-android-security.sh`), backend `npm audit`, CodeQL static analysis, Dependabot updates, and automated security issue creation on failure.
  - GitHub Pages distribution site (`docs/`): direct APK download, scannable offline-generated QR code, live Stable + Test Track changelog, real-time CI/security status dashboard, Privacy Policy, Terms of Service, and Play-compliant Account & Data Deletion page.

## Repository Layout

- `app/` — Android Kotlin + Jetpack Compose + Material 3 + Room + DataStore + Firebase Auth/Firestore client
- `backend/` — Node.js + TypeScript Cloud Run service (Firebase Admin SDK, Google Drive API v3, Secret Manager, FCM)
- `firestore.rules`, `firestore.indexes.json`, `firebase-blueprint.json`, `firestore.test.js` — Hardened zero-trust database schema, rules, and emulator test suite
- `.github/workflows/` — `android-ci.yml`, `testing.yml`, `security.yml`, `codeql.yml`, `deploy-firestore-rules.yml`, `uptime-monitor.yml`, `release-test.yml`, `release.yml`, `pages.yml`, `rollback.yml`
- `.github/scripts/` — `audit-android-security.sh`
- `.github/ISSUE_TEMPLATE/` & `.github/PULL_REQUEST_TEMPLATE.md` — Structured bug/feature forms and PR verification checklist
- `docs/` — GitHub Pages site (`index.html`, `changelog.html`, `status.html`, `privacy.html`, `terms.html`, `delete-account.html`, `site.js`, `styles.css`, `uptime-status.json`) and guides (`SETUP.md`, `DEPLOYMENT.md`, `TESTING_CHECKLIST.md`)

## Documentation

- [Setup Guide](docs/SETUP.md)
- [Cloud Run & GitHub Deployment Guide](docs/DEPLOYMENT.md)
- [Verification & Testing Checklist](docs/TESTING_CHECKLIST.md)
