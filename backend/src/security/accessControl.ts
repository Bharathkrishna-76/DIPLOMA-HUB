export type UserRole = 'STUDENT' | 'STAFF' | 'SUPER_ADMIN';
export type MaterialStatus = 'PENDING' | 'PUBLISHED' | 'REJECTED' | 'ARCHIVED';
export type VisibilityScope = 'NATIONAL' | 'STATE' | 'BOARD' | 'COLLEGE';

export interface AuthUserProfile {
  uid: string;
  email: string;
  displayName: string;
  role: UserRole;
  active: boolean;
  emailVerified: boolean;
  appCheckVerified: boolean;
  selectedStateId: string;
  selectedBoardId: string;
  selectedCollegeId: string;
  assignedStateIds: string[];
  assignedBoardIds: string[];
  assignedCollegeIds: string[];
  assignedBranchIds: string[];
}

export interface MaterialRecord {
  id: string;
  title: string;
  status: MaterialStatus;
  visibilityScope: VisibilityScope;
  stateId: string;
  boardId: string;
  collegeId: string;
  branchId: string;
  semesterId: string;
  subjectId: string;
  category: string;
  driveFileId: string;
  uploadedByUid: string;
  fileName: string;
}

export interface AccessDecision {
  allowed: boolean;
  statusCode: number;
  reason: string;
}

const PDF_MAGIC_HEADER = Buffer.from('%PDF-', 'ascii');

/**
 * Evaluates all 7 mandatory backend checks for inline PDF streaming.
 */
export function evaluatePdfStreamAccess(
  user: AuthUserProfile | null,
  material: MaterialRecord | null,
  enforceAppCheck: boolean,
): AccessDecision {
  // Check 1: Valid Firebase ID token
  if (!user || !user.uid) {
    return { allowed: false, statusCode: 401, reason: 'Authentication required' };
  }

  // Check 2: Valid Firebase App Check token
  if (enforceAppCheck && !user.appCheckVerified) {
    return { allowed: false, statusCode: 401, reason: 'Valid App Check token required' };
  }

  // Check 3: Active account check
  if (!user.active) {
    return { allowed: false, statusCode: 403, reason: 'Account is suspended or inactive' };
  }

  // Check 4: Valid role check
  if (user.role !== 'STUDENT' && user.role !== 'STAFF' && user.role !== 'SUPER_ADMIN') {
    return { allowed: false, statusCode: 403, reason: 'Unrecognized role' };
  }

  if (!material || !material.driveFileId) {
    return { allowed: false, statusCode: 404, reason: 'Material not found' };
  }

  // Super Admin has full governance access
  if (user.role === 'SUPER_ADMIN') {
    return { allowed: true, statusCode: 200, reason: 'Super Admin access granted' };
  }

  // Check 5: Publication status check
  if (material.status !== 'PUBLISHED') {
    const isOwnerStaff = user.role === 'STAFF' && material.uploadedByUid === user.uid;
    if (!isOwnerStaff) {
      return { allowed: false, statusCode: 403, reason: 'Unpublished document cannot be accessed' };
    }
    return { allowed: true, statusCode: 200, reason: 'Staff owner preview granted' };
  }

  // Check 6 & 7: Visibility scope & permitted access check
  if (user.role === 'STAFF') {
    return { allowed: true, statusCode: 200, reason: 'Published document accessible to active staff' };
  }

  switch (material.visibilityScope) {
    case 'NATIONAL':
      return { allowed: true, statusCode: 200, reason: 'National scope access granted' };
    case 'STATE':
      return user.selectedStateId && user.selectedStateId === material.stateId
        ? { allowed: true, statusCode: 200, reason: 'State scope access granted' }
        : { allowed: false, statusCode: 403, reason: 'Material restricted to a different state' };
    case 'BOARD':
      return user.selectedBoardId && user.selectedBoardId === material.boardId
        ? { allowed: true, statusCode: 200, reason: 'Board scope access granted' }
        : { allowed: false, statusCode: 403, reason: 'Material restricted to a different board' };
    case 'COLLEGE':
      return user.selectedCollegeId && user.selectedCollegeId === material.collegeId
        ? { allowed: true, statusCode: 200, reason: 'College scope access granted' }
        : { allowed: false, statusCode: 403, reason: 'Material restricted to a different college' };
    default:
      return { allowed: false, statusCode: 403, reason: 'Unknown visibility scope' };
  }
}

export function evaluateUploadAuthorization(
  user: AuthUserProfile | null,
  targetBranchId: string,
  targetStateId: string,
  targetBoardId: string,
  targetCollegeId: string,
): AccessDecision {
  if (!user || !user.active) {
    return { allowed: false, statusCode: 403, reason: 'Active account required' };
  }
  if (user.role === 'SUPER_ADMIN') {
    return { allowed: true, statusCode: 200, reason: 'Super Admin upload allowed' };
  }
  if (user.role !== 'STAFF') {
    return { allowed: false, statusCode: 403, reason: 'Students cannot upload documents' };
  }
  if (user.assignedBranchIds.length > 0 && !user.assignedBranchIds.includes(targetBranchId)) {
    return { allowed: false, statusCode: 403, reason: 'Branch is outside assigned staff scope' };
  }
  if (
    user.assignedStateIds.length > 0 &&
    targetStateId &&
    !user.assignedStateIds.includes(targetStateId)
  ) {
    return { allowed: false, statusCode: 403, reason: 'State is outside assigned staff scope' };
  }
  if (
    user.assignedBoardIds.length > 0 &&
    targetBoardId &&
    !user.assignedBoardIds.includes(targetBoardId)
  ) {
    return { allowed: false, statusCode: 403, reason: 'Board is outside assigned staff scope' };
  }
  if (
    user.assignedCollegeIds.length > 0 &&
    targetCollegeId &&
    !user.assignedCollegeIds.includes(targetCollegeId)
  ) {
    return { allowed: false, statusCode: 403, reason: 'College is outside assigned staff scope' };
  }
  return { allowed: true, statusCode: 200, reason: 'Staff upload allowed' };
}

export function resolveInitialStatus(role: UserRole, publishImmediately: boolean): MaterialStatus {
  // Staff can NEVER self-approve or publish directly.
  if (role === 'SUPER_ADMIN' && publishImmediately) {
    return 'PUBLISHED';
  }
  return 'PENDING';
}

export function validatePdfPayload(
  buffer: Buffer,
  fileName: string,
  mimeType: string,
  maxBytes: number,
): { valid: boolean; error?: string } {
  if (!fileName || !fileName.toLowerCase().endsWith('.pdf')) {
    return { valid: false, error: 'Only .pdf files are permitted' };
  }
  if (mimeType && mimeType !== 'application/pdf') {
    return { valid: false, error: 'MIME type must be application/pdf' };
  }
  if (!buffer || buffer.length < 5) {
    return { valid: false, error: 'PDF file is empty or corrupted' };
  }
  if (buffer.length > maxBytes) {
    return { valid: false, error: `PDF exceeds maximum allowed size of ${maxBytes} bytes` };
  }
  if (!buffer.subarray(0, 5).equals(PDF_MAGIC_HEADER)) {
    return { valid: false, error: 'Invalid PDF header signature (%PDF- required)' };
  }
  return { valid: true };
}

export function sanitizeFolderSegment(raw: string, fallback = 'General'): string {
  const cleaned = (raw ?? '')
    .replace(/[\\/:*?"<>|']/g, ' ')
    .replace(/\.\./g, '')
    .replace(/[\u0000-\u001f\u007f]/g, '')
    .replace(/\s+/g, ' ')
    .trim()
    .slice(0, 64);
  return cleaned.length > 0 ? cleaned : fallback;
}

export function isAdminDriveOwnerMatch(
  linkedDriveEmail: string,
  expectedAdminEmail: string,
): boolean {
  const actual = (linkedDriveEmail ?? '').trim().toLowerCase();
  const expected = (expectedAdminEmail ?? '').trim().toLowerCase();
  if (!actual || !expected || !actual.includes('@') || !expected.includes('@')) {
    return false;
  }
  return actual === expected;
}

export function buildDriveFolderSegments(params: {
  stateName: string;
  boardName: string;
  collegeName: string;
  branchName: string;
  semesterName: string;
  category: string;
}): string[] {
  const segments = ['DiplomaStudyHub'];
  const cleanCollege = (params.collegeName ?? '').trim();
  if (
    cleanCollege.length > 0 &&
    cleanCollege.toLowerCase() !== 'general' &&
    cleanCollege.toLowerCase() !== 'allcolleges'
  ) {
    segments.push(sanitizeFolderSegment(cleanCollege, 'Institution'));
  }
  segments.push(
    sanitizeFolderSegment(params.branchName, 'GeneralBranch'),
    sanitizeFolderSegment(params.semesterName, 'Semester_1'),
    sanitizeFolderSegment(params.category, 'StudyNotes'),
  );
  return segments;
}
