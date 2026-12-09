# Diploma Study Hub — Verification & Testing Checklist

## Automated Tests

- **Android JVM Unit Tests**: `./gradlew :app:testDebugUnitTest`
  - Verifies `RoleGuard` RBAC matrix (Student, Staff, Super Admin, suspended users, visibility scopes, edit permissions)
  - Verifies `FileUploadValidator` (`%PDF-` magic header, MIME type, `.pdf` extension, max size, visibility hierarchy)
  - Verifies `IndiaAcademicCatalogSeed` contains all 28 Indian States + 8 Union Territories (36 total)
- **Firestore Security Rules Emulator Tests**: `FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`
  - Verifies default-deny, PII isolation, Student role self-escalation block, Staff anti-self-approval, Student unpublished read block, and Super Admin governance writes
- **Backend Authorization Tests**: `node --test backend/tests/authz.test.js`
  - Verifies all 7 PDF streaming authorization checks, Staff anti-self-approval, PDF magic-byte rejection, and Google Drive folder path sanitization

## Manual End-to-End QA Checklist

1. **Student Onboarding & Catalog**: Sign in with Google, select State/UT > Board > College > Branch > Semester, verify personalized Home feed and semester switching.
2. **Search, Filters & Bookmarks**: Search by subject code/title, filter by category, bookmark a material, restart app, confirm Room cache + Firestore sync.
3. **In-App PDF Viewer**: Open a published PDF, verify inline streaming, zoom/page controls, absence of any external download button, and that screen capture protection is best-effort (`FLAG_SECURE` note: screenshots/external recording cannot be completely prevented on all devices).
4. **Staff Upload & Approval Workflow**: Upload a PDF via SAF picker, verify status starts as `PENDING`, confirm Student cannot see it until Super Admin approves it in Pending Approvals.
5. **Super Admin Governance**: Seed India catalog, add a custom Board/College/Subject, disable a user and verify immediate revocation, inspect immutable Audit Logs, toggle maintenance/config settings in `appConfig/global`.
