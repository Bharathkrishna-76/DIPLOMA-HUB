# Diploma Study Hub — Deployment Guide

## 1. Deploy Firestore Rules & Indexes

```bash
firebase deploy --only firestore:rules,firestore:indexes
```

## 2. Deploy Trusted Backend to Google Cloud Run

```bash
cd backend
gcloud run deploy diploma-study-hub-api \
  --source . \
  --region asia-south1 \
  --no-allow-unauthenticated=false \
  --allow-unauthenticated \
  --set-env-vars "NODE_ENV=production,GCP_PROJECT_ID=YOUR_PROJECT_ID,FIRESTORE_DATABASE_ID=ai-studio-android-diplomas-8fd53a9a-c50e-481a-ba53-680facfdb5fd,ENFORCE_APP_CHECK=true,ALLOWED_ORIGINS=https://YOUR_ORG.github.io"
```

> Note: Cloud Run `--allow-unauthenticated` permits HTTPS ingress from the Android app while Express middleware strictly enforces Firebase ID Tokens, Firebase App Check, and Firestore active-user RBAC on every `/api/v1/*` route.

## 3. Configure GitHub Secrets for Signed APK Releases

In your GitHub repository under **Settings > Secrets and variables > Actions**, add:

- `RELEASE_KEYSTORE_BASE64`: Base64-encoded `.jks` upload keystore (`base64 -w 0 my-upload-key.jks`)
- `STORE_PASSWORD`: Keystore password
- `KEY_PASSWORD`: Upload key password

Create and push an annotated semantic tag to trigger `.github/workflows/release.yml`:

```bash
git tag -a v1.0.0 -m "Initial release of Diploma Study Hub"
git push origin v1.0.0
```

## 4. Publish GitHub Pages Site

1. Edit `GITHUB_REPO` inside `docs/index.html` to `"<your-org>/<your-repo>"`.
2. In GitHub repository **Settings > Pages**, set Source to **Deploy from a branch**, select `main` and folder `/docs`.
3. Your informational and latest APK download site will automatically pull the newest release and `.sha256` checksum from GitHub Releases.

## 5. Enable Automatic In-App Updates (No Play Store Needed)

1. Sign in as **Super Admin** (`echo.cloud76@gmail.com`) and open **Admin Console > Settings**.
2. Enter your GitHub repository slug in **GitHub Releases Repo (owner/repo)** (e.g., `your-org/diploma-study-hub`) and tap **Save Global Configuration**.
   - Alternatively, you can bake a default slug into `app/build.gradle.kts` (`GITHUB_RELEASES_REPO`).
3. Whenever you push a new signed release tag (`v1.1.0`, etc.) via `.github/workflows/release.yml`, users automatically see an **Update Available Pop-Up** on the **Home screen** that downloads the APK, verifies its `.sha256` checksum, and launches Android's package installer right inside the app.
4. Set **Minimum Required App Version Code** higher than older APKs to make the Home screen update pop-up mandatory.


## 5. Enable Automatic In-App Updates (No Play Store Needed)

1. Sign in as **Super Admin** (`echo.cloud76@gmail.com`) and open **Admin Console > Settings**.
2. Enter your GitHub repository slug in **GitHub Releases Repo (owner/repo)** (e.g., `your-org/diploma-study-hub`) and tap **Save Global Configuration**.
   - Alternatively, you can bake a default slug into `app/build.gradle.kts` (`GITHUB_RELEASES_REPO`).
3. Whenever you push a new signed release tag (`v1.1.0`, etc.) via `.github/workflows/release.yml`, users automatically see an **Update Available Pop-Up** on the **Home screen** that downloads the APK, verifies its `.sha256` checksum, and launches Android's package installer right inside the app.
4. Set **Minimum Required App Version Code** higher than older APKs to make the Home screen update pop-up mandatory.

