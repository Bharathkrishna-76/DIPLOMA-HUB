## Summary

Briefly describe what this pull request changes and why.

## Area Changed

- [ ] Android App (`app/`)
- [ ] Cloud Run Backend (`backend/`)
- [ ] Firestore Rules / Indexes (`firestore.rules`, `firestore.indexes.json`)
- [ ] GitHub Pages Website (`docs/`)
- [ ] CI/CD Workflows (`.github/workflows/`)

## Verification Checklist

- [ ] Android compiles cleanly (`./gradlew assembleDebug`) and unit tests pass (`./gradlew :app:testDebugUnitTest`)
- [ ] Backend builds and tests pass (`npm --prefix backend run build && npm --prefix backend test`)
- [ ] Firestore security rules tests pass (`firestore.test.js`) if rules changed
- [ ] Security audit passes (`bash .github/scripts/audit-android-security.sh`) with no hardcoded secrets or forbidden permissions
- [ ] No changes to `debug.keystore`, `signingConfigs`, or unrelated user data
- [ ] Screenshots attached (required for UI changes)

## Screenshots / Notes

_Add before/after screenshots or testing notes here._
