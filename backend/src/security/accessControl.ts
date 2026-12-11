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
  allowedBranchIds?: string[];
  canAccessAllBranches?: boolean;
  canUploadAnyBranch?: boolean;
  canPublishDirectly?: boolean;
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

  // Enforce Admin/Staff assigned Student branch scope when restricted
  if (
    user.canAccessAllBranches === false &&
    Array.isArray(user.allowedBranchIds) &&
    user.allowedBranchIds.length > 0 &&
    material.branchId &&
    !user.allowedBranchIds.includes(material.branchId)
  ) {
    return { allowed: false, statusCode: 403, reason: 'Material is outside student assigned branch scope' };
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
  if (!user.canUploadAnyBranch) {
    if (user.assignedBranchIds.length === 0 || !user.assignedBranchIds.includes(targetBranchId)) {
      return {
        allowed: false,
        statusCode: 403,
        reason: 'Staff can only upload to their registered/assigned branch unless Admin enables Any Branch upload',
      };
    }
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

export const APP_DRIVE_ROOT_FOLDER = 'Diploma Study Hub';
export const LOCKED_ADMIN_DRIVE_EMAIL = 'echo.cloud76@gmail.com';

const ZIP_LOCAL_MAGIC = Buffer.from([0x50, 0x4b, 0x03, 0x04]);
const ZIP_EMPTY_MAGIC = Buffer.from([0x50, 0x4b, 0x05, 0x06]);

export interface DocumentValidationResult {
  valid: boolean;
  error?: string;
  resolvedMimeType?: string;
  resolvedExtension?: '.pdf' | '.docx' | '.pptx' | '.ipynb';
  sanitizedFileName?: string;
}

const FORMAT_SPECS: Record<
  '.pdf' | '.docx' | '.pptx' | '.ipynb',
  { primaryMime: string; acceptedMimes: string[] }
> = {
  '.pdf': {
    primaryMime: 'application/pdf',
    acceptedMimes: ['application/pdf'],
  },
  '.docx': {
    primaryMime: 'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
    acceptedMimes: [
      'application/vnd.openxmlformats-officedocument.wordprocessingml.document',
      'application/octet-stream',
      'application/zip',
    ],
  },
  '.pptx': {
    primaryMime: 'application/vnd.openxmlformats-officedocument.presentationml.presentation',
    acceptedMimes: [
      'application/vnd.openxmlformats-officedocument.presentationml.presentation',
      'application/octet-stream',
      'application/zip',
    ],
  },
  '.ipynb': {
    primaryMime: 'application/x-ipynb+json',
    acceptedMimes: [
      'application/x-ipynb+json',
      'application/json',
      'text/plain',
      'application/octet-stream',
    ],
  },
};

export function detectDocumentExtension(
  fileName: string,
  mimeType?: string,
): '.pdf' | '.docx' | '.pptx' | '.ipynb' | null {
  const lower = (fileName ?? '').trim().toLowerCase();
  if (lower.endsWith('.pdf')) return '.pdf';
  if (lower.endsWith('.docx')) return '.docx';
  if (lower.endsWith('.pptx')) return '.pptx';
  if (lower.endsWith('.ipynb')) return '.ipynb';

  const cleanMime = (mimeType ?? '').split(';')[0].trim().toLowerCase();
  if (cleanMime === 'application/pdf') return '.pdf';
  if (cleanMime === 'application/vnd.openxmlformats-officedocument.wordprocessingml.document') return '.docx';
  if (cleanMime === 'application/vnd.openxmlformats-officedocument.presentationml.presentation') return '.pptx';
  if (cleanMime === 'application/x-ipynb+json' || cleanMime === 'application/json') return '.ipynb';
  return null;
}

export function resolveMimeTypeForFile(fileName: string, mimeType?: string): string {
  const ext = detectDocumentExtension(fileName, mimeType) ?? '.pdf';
  return FORMAT_SPECS[ext].primaryMime;
}

export function sanitizeDocumentFileName(
  fileName: string,
  extension: '.pdf' | '.docx' | '.pptx' | '.ipynb',
): string {
  const stripped = (fileName ?? '').replace(/\.(pdf|docx|pptx|ipynb)$/i, '');
  return sanitizeFolderSegment(stripped, 'document') + extension;
}

export function validateDocumentPayload(
  buffer: Buffer,
  fileName: string,
  mimeType: string,
  maxBytes: number,
): DocumentValidationResult {
  const ext = detectDocumentExtension(fileName);
  if (!ext) {
    return {
      valid: false,
      error: 'Only .pdf, .docx, .pptx, and .ipynb study documents are permitted',
    };
  }

  const spec = FORMAT_SPECS[ext];
  const cleanMime = (mimeType ?? '').split(';')[0].trim().toLowerCase();
  if (cleanMime && !spec.acceptedMimes.includes(cleanMime)) {
    return {
      valid: false,
      error: `Invalid MIME type '${cleanMime}' for ${ext} file`,
    };
  }

  if (!buffer || buffer.length < 4) {
    return { valid: false, error: 'Document file is empty or corrupted' };
  }
  if (buffer.length > maxBytes) {
    return { valid: false, error: `Document exceeds maximum allowed size of ${maxBytes} bytes` };
  }

  if (ext === '.pdf') {
    if (buffer.length < 5 || !buffer.subarray(0, 5).equals(PDF_MAGIC_HEADER)) {
      return { valid: false, error: 'Invalid PDF header signature (%PDF- required)' };
    }
  } else if (ext === '.docx' || ext === '.pptx') {
    const header = buffer.subarray(0, 4);
    if (!header.equals(ZIP_LOCAL_MAGIC) && !header.equals(ZIP_EMPTY_MAGIC)) {
      return { valid: false, error: `Invalid ${ext} container signature (OOXML ZIP required)` };
    }
  } else if (ext === '.ipynb') {
    try {
      const parsed = JSON.parse(buffer.toString('utf8').replace(/^\uFEFF/, '')) as Record<string, unknown>;
      if (!parsed || typeof parsed !== 'object' || !Array.isArray(parsed.cells)) {
        return { valid: false, error: 'Invalid Jupyter Notebook (.ipynb): missing cells array' };
      }
    } catch {
      return { valid: false, error: 'Invalid Jupyter Notebook (.ipynb): malformed JSON content' };
    }
  }

  return {
    valid: true,
    resolvedMimeType: spec.primaryMime,
    resolvedExtension: ext,
    sanitizedFileName: sanitizeDocumentFileName(fileName, ext),
  };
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
  return validateDocumentPayload(buffer, fileName, mimeType, maxBytes);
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
  subjectName?: string;
  category: string;
}): string[] {
  const segments = [APP_DRIVE_ROOT_FOLDER];
  const cleanCollege = (params.collegeName ?? '').trim();
  if (
    cleanCollege.length > 0 &&
    cleanCollege.toLowerCase() !== 'general' &&
    cleanCollege.toLowerCase() !== 'allcolleges' &&
    cleanCollege.toLowerCase() !== 'all institutions'
  ) {
    segments.push(sanitizeFolderSegment(cleanCollege, 'Institution'));
  }
  const cleanSem = (params.semesterName ?? '').trim();
  const formattedSem = /^\d+$/.test(cleanSem) ? `Semester ${cleanSem}` : cleanSem || 'Semester 1';
  segments.push(
    sanitizeFolderSegment(params.branchName, 'General Branch'),
    sanitizeFolderSegment(formattedSem, 'Semester 1'),
  );
  const cleanSubject = (params.subjectName ?? '').trim();
  if (cleanSubject.length > 0 && cleanSubject.toLowerCase() !== 'general') {
    segments.push(sanitizeFolderSegment(cleanSubject, 'General Subject'));
  }
  segments.push(sanitizeFolderSegment(params.category, 'Study Notes'));
  return segments;
}
