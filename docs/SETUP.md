# Diploma Study Hub — Setup Guide

## 1. Firebase Project & Named Firestore Database

1. The Android app is configured to use the named Firestore database ID stored in `app/src/main/res/values/firebase_applet_config.xml` (`R.string.firestore_database_id`).
2. Ensure Google Sign-In is enabled in **Firebase Console > Authentication > Sign-in method**, with your debug and release SHA-1/SHA-256 fingerprints registered under Project Settings.
3. Optional Firebase Console enablements for full production workflow:
   - **Email/Password Authentication**: Enable in Firebase Console if you want Staff members to also sign in via Email/Password links provisioned by the Cloud Run backend (`POST /api/v1/admin/staff`).
   - **Firebase App Check**: Register Play Integrity for Android in Firebase Console and enable enforcement when deploying `backend/`.
   - **Firebase Cloud Messaging (FCM)**: Enabled by default on Firebase projects; used by `backend/src/routes/admin.ts` to broadcast topic notifications.

## 2. Central Admin Gmail Google Drive & Secret Manager Setup (Backend Only)

All files uploaded by **any Staff member or Super Admin** are routed through `backend/` and stored privately inside **one central Super Admin Google Drive account** (`ADMIN_DRIVE_EMAIL=echo.cloud76@gmail.com`). Never place Google Drive OAuth credentials or refresh tokens inside the Android app, `.env`, Firestore, or Git.

1. The Google Drive OAuth 2.0 scope (`https://www.googleapis.com/auth/drive.file`) is enabled in GCP project `gen-lang-client-0916654373`.
2. In Cloud Run, set `ADMIN_DRIVE_EMAIL=echo.cloud76@gmail.com`, `GOOGLE_DRIVE_REDIRECT_URI=https://<your-cloud-run-url>/api/v1/admin/drive/oauth-callback`, and store your OAuth client credentials in **Google Cloud Secret Manager**:
   - `diploma-hub-drive-client-id`
   - `diploma-hub-drive-client-secret`
   - `diploma-hub-drive-refresh-token` (automatically updated with a new Secret Manager version when the Super Admin completes **Admin Console > Settings > Link Admin Drive**)
   - `diploma-hub-super-admin-bootstrap-token` (random 32+ byte secret used once to bootstrap the first Super Admin)
3. Grant the Cloud Run service account `roles/secretmanager.secretAccessor` and `roles/secretmanager.secretVersionAdder` on `diploma-hub-drive-refresh-token`.
4. Open the Android app as Super Admin (`echo.cloud76@gmail.com`), go to **Settings > Central Admin Google Drive Storage**, and tap **Link Admin Drive**. The backend verifies that the signed-in Google Drive owner matches `echo.cloud76@gmail.com` before saving the token or accepting any Staff/Admin uploads.

## 3. Android Build Configuration

1. Update `BACKEND_BASE_URL` in `app/build.gradle.kts` to point to your deployed Cloud Run HTTPS URL (e.g., `https://diploma-study-hub-api-xxxx-el.a.run.app`).
2. Do not modify `debug.keystore` or signing configurations in `app/build.gradle.kts`.

## 4. Bootstrapping the First Super Admin

- **In-app**: The first login with the configured verified bootstrap admin account provisions `/admins/{uid}` and unlocks the 18-module Super Admin Governance Console, including the one-tap **Seed India Academic Catalog** tool (all 28 States, 8 Union Territories, boards, colleges, branches, semesters, and subjects).
- **Server-side (Production Cloud Run)**: Call `POST /api/v1/admin/bootstrap-super-admin` with header `X-Bootstrap-Token` matching the Secret Manager value. The endpoint refuses execution once any document exists in `/admins`.
