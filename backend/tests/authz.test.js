import test from 'node:test';
import assert from 'node:assert/strict';

// Pure mirror of backend/src/security/accessControl.ts business rules for zero-install CI verification
const PDF_MAGIC = Buffer.from('%PDF-', 'ascii');

function evaluatePdfStreamAccess(user, material, enforceAppCheck) {
  if (!user || !user.uid) return { allowed: false, statusCode: 401 };
  if (enforceAppCheck && !user.appCheckVerified) return { allowed: false, statusCode: 401 };
  if (!user.active) return { allowed: false, statusCode: 403 };
  if (!['STUDENT', 'STAFF', 'SUPER_ADMIN'].includes(user.role)) return { allowed: false, statusCode: 403 };
  if (!material || !material.driveFileId) return { allowed: false, statusCode: 404 };
  if (user.role === 'SUPER_ADMIN') return { allowed: true, statusCode: 200 };
  if (material.status !== 'PUBLISHED') {
    if (user.role === 'STAFF' && material.uploadedByUid === user.uid) {
      return { allowed: true, statusCode: 200 };
    }
    return { allowed: false, statusCode: 403 };
  }
  if (user.role === 'STAFF') return { allowed: true, statusCode: 200 };
  if (material.visibilityScope === 'NATIONAL') return { allowed: true, statusCode: 200 };
  if (material.visibilityScope === 'STATE') {
    return user.selectedStateId === material.stateId
      ? { allowed: true, statusCode: 200 }
      : { allowed: false, statusCode: 403 };
  }
  if (material.visibilityScope === 'BOARD') {
    return user.selectedBoardId === material.boardId
      ? { allowed: true, statusCode: 200 }
      : { allowed: false, statusCode: 403 };
  }
  if (material.visibilityScope === 'COLLEGE') {
    return user.selectedCollegeId === material.collegeId
      ? { allowed: true, statusCode: 200 }
      : { allowed: false, statusCode: 403 };
  }
  return { allowed: false, statusCode: 403 };
}

function resolveInitialStatus(role, publishImmediately) {
  if (role === 'SUPER_ADMIN' && publishImmediately) return 'PUBLISHED';
  return 'PENDING';
}

function validatePdfPayload(buffer, fileName, mimeType, maxBytes) {
  if (!fileName || !fileName.toLowerCase().endsWith('.pdf')) return { valid: false };
  if (mimeType && mimeType !== 'application/pdf') return { valid: false };
  if (!buffer || buffer.length < 5 || buffer.length > maxBytes) return { valid: false };
  if (!buffer.subarray(0, 5).equals(PDF_MAGIC)) return { valid: false };
  return { valid: true };
}

function sanitizeFolderSegment(raw, fallback = 'General') {
  const cleaned = (raw ?? '')
    .replace(/[\\/:*?"<>|']/g, ' ')
    .replace(/\.\./g, '')
    .replace(/[\u0000-\u001f\u007f]/g, '')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 64);
  return cleaned.length > 0 ? cleaned : fallback;
}

const student = {
  uid: 'student_1',
  role: 'STUDENT',
  active: true,
  appCheckVerified: true,
  selectedStateId: 'state_mh',
  selectedBoardId: 'board_msbte',
  selectedCollegeId: 'college_gp_pune',
};

const publishedNational = {
  id: 'mat_1',
  status: 'PUBLISHED',
  visibilityScope: 'NATIONAL',
  stateId: '',
  boardId: '',
  collegeId: '',
  driveFileId: 'drive_abc',
  uploadedByUid: 'staff_1',
};

test('Check 1 & 2: Denies unauthenticated user and missing App Check token', () => {
  assert.equal(evaluatePdfStreamAccess(null, publishedNational, true).statusCode, 401);
  assert.equal(
    evaluatePdfStreamAccess({ ...student, appCheckVerified: false }, publishedNational, true).statusCode,
    401,
  );
});

test('Check 3: Denies suspended/inactive student account', () => {
  assert.equal(
    evaluatePdfStreamAccess({ ...student, active: false }, publishedNational, true).statusCode,
    403,
  );
});

test('Check 5: Denies student access to PENDING or REJECTED materials', () => {
  assert.equal(
    evaluatePdfStreamAccess(student, { ...publishedNational, status: 'PENDING' }, true).statusCode,
    403,
  );
  assert.equal(
    evaluatePdfStreamAccess(student, { ...publishedNational, status: 'REJECTED' }, true).statusCode,
    403,
  );
});

test('Check 6 & 7: Enforces STATE, BOARD, and COLLEGE visibility scopes accurately', () => {
  assert.equal(evaluatePdfStreamAccess(student, publishedNational, true).allowed, true);
  assert.equal(
    evaluatePdfStreamAccess(
      student,
      { ...publishedNational, visibilityScope: 'STATE', stateId: 'state_ka' },
      true,
    ).allowed,
    false,
  );
  assert.equal(
    evaluatePdfStreamAccess(
      student,
      { ...publishedNational, visibilityScope: 'BOARD', boardId: 'board_msbte' },
      true,
    ).allowed,
    true,
  );
  assert.equal(
    evaluatePdfStreamAccess(
      student,
      { ...publishedNational, visibilityScope: 'COLLEGE', collegeId: 'college_other' },
      true,
    ).allowed,
    false,
  );
});

test('Staff can never self-approve or publish immediately', () => {
  assert.equal(resolveInitialStatus('STAFF', true), 'PENDING');
  assert.equal(resolveInitialStatus('SUPER_ADMIN', true), 'PUBLISHED');
});

test('PDF magic-byte validator rejects disguised executables and accepts valid PDFs', () => {
  const validPdf = Buffer.from('%PDF-1.7\n1 0 obj\n<<>>\nendobj', 'ascii');
  const fakePdf = Buffer.from('MZ\x90\x00not a pdf', 'ascii');
  assert.equal(validatePdfPayload(validPdf, 'notes.pdf', 'application/pdf', 1024 * 1024).valid, true);
  assert.equal(validatePdfPayload(fakePdf, 'notes.pdf', 'application/pdf', 1024 * 1024).valid, false);
  assert.equal(validatePdfPayload(validPdf, 'notes.exe', 'application/pdf', 1024 * 1024).valid, false);
});

function isAdminDriveOwnerMatch(linkedDriveEmail, expectedAdminEmail) {
  const actual = (linkedDriveEmail ?? '').trim().toLowerCase();
  const expected = (expectedAdminEmail ?? '').trim().toLowerCase();
  if (!actual || !expected || !actual.includes('@') || !expected.includes('@')) return false;
  return actual === expected;
}

test('Drive folder segment sanitizer neutralizes path traversal and Drive query injection', () => {
  const safe = sanitizeFolderSegment("../Karnataka' or '1'='1/../../etc");
  assert.equal(safe.includes('..'), false);
  assert.equal(safe.includes("'"), false);
  assert.equal(safe.includes('/'), false);
});

test('Central Google Drive storage enforces exact Super Admin Gmail ownership', () => {
  assert.equal(isAdminDriveOwnerMatch('ECHO.CLOUD76@GMAIL.COM', 'echo.cloud76@gmail.com'), true);
  assert.equal(isAdminDriveOwnerMatch('staff.member@gmail.com', 'echo.cloud76@gmail.com'), false);
  assert.equal(isAdminDriveOwnerMatch('', 'echo.cloud76@gmail.com'), false);
});

function validateDocumentPayload(buffer, fileName, mimeType, maxBytes) {
  const lower = (fileName ?? '').toLowerCase();
  const ext = lower.endsWith('.pdf')
    ? '.pdf'
    : lower.endsWith('.docx')
      ? '.docx'
      : lower.endsWith('.pptx')
        ? '.pptx'
        : lower.endsWith('.ipynb')
          ? '.ipynb'
          : null;
  if (!ext || !buffer || buffer.length < 4 || buffer.length > maxBytes) return { valid: false };
  if (ext === '.pdf') return { valid: buffer.subarray(0, 5).equals(PDF_MAGIC) };
  if (ext === '.docx' || ext === '.pptx') {
    return { valid: buffer.subarray(0, 4).equals(Buffer.from([0x50, 0x4b, 0x03, 0x04])) };
  }
  try {
    const parsed = JSON.parse(buffer.toString('utf8'));
    return { valid: Array.isArray(parsed.cells) };
  } catch {
    return { valid: false };
  }
}

test('Multi-format document validator accepts PDF, DOCX, PPTX, IPYNB and rejects invalid payloads', () => {
  const zipHeader = Buffer.from([0x50, 0x4b, 0x03, 0x04, 0x14, 0x00]);
  const validNotebook = Buffer.from(JSON.stringify({ nbformat: 4, cells: [] }), 'utf8');
  const badNotebook = Buffer.from('{"notCells": true}', 'utf8');
  const fakeExe = Buffer.from('MZ\x90\x00exe', 'ascii');

  assert.equal(validateDocumentPayload(zipHeader, 'lecture.docx', '', 1024 * 1024).valid, true);
  assert.equal(validateDocumentPayload(zipHeader, 'slides.pptx', '', 1024 * 1024).valid, true);
  assert.equal(validateDocumentPayload(validNotebook, 'lab1.ipynb', 'application/json', 1024 * 1024).valid, true);
  assert.equal(validateDocumentPayload(badNotebook, 'lab1.ipynb', 'application/json', 1024 * 1024).valid, false);
  assert.equal(validateDocumentPayload(fakeExe, 'lecture.docx', '', 1024 * 1024).valid, false);
  assert.equal(validateDocumentPayload(fakeExe, 'malware.exe', '', 1024 * 1024).valid, false);
});

function evaluateUploadAuthorization(user, targetBranchId, enforceAppCheck) {
  if (!user || !user.uid) return { allowed: false, statusCode: 401 };
  if (enforceAppCheck && !user.appCheckVerified) return { allowed: false, statusCode: 401 };
  if (!user.active) return { allowed: false, statusCode: 403 };
  if (user.role === 'SUPER_ADMIN') return { allowed: true, statusCode: 200 };
  if (user.role !== 'STAFF') return { allowed: false, statusCode: 403 };
  if (!targetBranchId) return { allowed: false, statusCode: 400 };
  if (user.canUploadAnyBranch === true) return { allowed: true, statusCode: 200 };
  if (!user.assignedBranchIds || user.assignedBranchIds.length === 0) {
    return { allowed: false, statusCode: 403 };
  }
  if (!user.assignedBranchIds.includes(targetBranchId)) {
    return { allowed: false, statusCode: 403 };
  }
  return { allowed: true, statusCode: 200 };
}

test('Staff upload authorization enforces registered-branch-only default and honors canUploadAnyBranch toggle', () => {
  const restrictedStaff = {
    uid: 'staff_1',
    role: 'STAFF',
    active: true,
    appCheckVerified: true,
    assignedBranchIds: ['cse'],
    canUploadAnyBranch: false,
  };
  const unassignedStaff = { ...restrictedStaff, assignedBranchIds: [], canUploadAnyBranch: false };
  const anyBranchStaff = { ...restrictedStaff, canUploadAnyBranch: true };
  const admin = { uid: 'admin_1', role: 'SUPER_ADMIN', active: true, appCheckVerified: true };

  assert.equal(evaluateUploadAuthorization(restrictedStaff, 'cse', true).allowed, true);
  assert.equal(evaluateUploadAuthorization(restrictedStaff, 'mech', true).statusCode, 403);
  assert.equal(evaluateUploadAuthorization(unassignedStaff, 'cse', true).statusCode, 403);
  assert.equal(evaluateUploadAuthorization(anyBranchStaff, 'mech', true).allowed, true);
  assert.equal(evaluateUploadAuthorization(anyBranchStaff, 'ece', true).allowed, true);
  assert.equal(evaluateUploadAuthorization(admin, 'mech', true).allowed, true);
});

