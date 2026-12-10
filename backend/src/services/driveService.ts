import { createHmac, timingSafeEqual } from 'node:crypto';
import { Readable } from 'node:stream';
import { google, type drive_v3 } from 'googleapis';
import { loadBackendSecrets, persistAdminDriveRefreshToken } from '../config/secrets.js';
import {
  APP_DRIVE_ROOT_FOLDER,
  buildDriveFolderSegments,
  detectDocumentExtension,
  isAdminDriveOwnerMatch,
  resolveMimeTypeForFile,
  sanitizeDocumentFileName,
  sanitizeFolderSegment,
} from '../security/accessControl.js';

export interface DriveUploadInput {
  fileBuffer: Buffer;
  fileName: string;
  mimeType?: string;
  stateName: string;
  boardName: string;
  collegeName: string;
  branchName: string;
  semesterName: string;
  subjectName?: string;
  category: string;
  expectedAdminEmail?: string;
}

export interface DriveUploadResult {
  driveFileId: string;
  driveFolderId: string;
  driveFolderPath: string;
  driveOwnerEmail: string;
}

export interface AdminDriveStatus {
  connected: boolean;
  expectedAdminEmail: string;
  linkedEmail: string;
  linkedDisplayName: string;
  matchesExpectedAdmin: boolean;
  rootFolderName: string;
  quotaUsedBytes: number;
  quotaLimitBytes: number;
  message: string;
}

const DRIVE_OAUTH_SCOPE = ['https://www.googleapis.com/auth/drive.file'];
const STATE_TTL_MS = 10 * 60 * 1000;

function createOAuth2Client(clientId: string, clientSecret: string, redirectUri: string) {
  return new google.auth.OAuth2(clientId, clientSecret, redirectUri);
}

export async function generateAdminDriveConnectUrl(
  adminUid: string,
  expectedAdminEmail?: string,
  redirectUriOverride?: string,
): Promise<{ authUrl: string; expectedAdminEmail: string }> {
  const secrets = await loadBackendSecrets();
  if (!secrets.driveClientId || !secrets.driveClientSecret) {
    throw new Error('Google Drive OAuth client ID/secret are not configured on the backend.');
  }

  const targetEmail = (expectedAdminEmail?.trim() || secrets.adminDriveEmail).toLowerCase();
  const redirectUri = redirectUriOverride?.trim() || secrets.driveRedirectUri;
  const payload = Buffer.from(
    JSON.stringify({
      uid: adminUid,
      email: targetEmail,
      redirectUri,
      exp: Date.now() + STATE_TTL_MS,
    }),
    'utf8',
  ).toString('base64url');
  const sig = createHmac('sha256', secrets.driveOAuthStateSecret)
    .update(payload)
    .digest('base64url');
  const state = `${payload}.${sig}`;

  const oauth2Client = createOAuth2Client(
    secrets.driveClientId,
    secrets.driveClientSecret,
    redirectUri,
  );
  const authUrl = oauth2Client.generateAuthUrl({
    access_type: 'offline',
    prompt: 'consent',
    scope: DRIVE_OAUTH_SCOPE,
    login_hint: targetEmail,
    state,
  });

  return { authUrl, expectedAdminEmail: targetEmail };
}

export async function verifySignedOAuthState(
  stateParam: string,
): Promise<{ uid: string; email: string; redirectUri?: string }> {
  const secrets = await loadBackendSecrets();
  const parts = stateParam.split('.');
  if (parts.length !== 2) {
    throw new Error('Malformed OAuth state parameter.');
  }
  const [payload, providedSig] = parts;
  const expectedSig = createHmac('sha256', secrets.driveOAuthStateSecret)
    .update(payload)
    .digest('base64url');

  const a = Buffer.from(providedSig, 'utf8');
  const b = Buffer.from(expectedSig, 'utf8');
  if (a.length !== b.length || !timingSafeEqual(a, b)) {
    throw new Error('Invalid OAuth state signature.');
  }

  const decoded = JSON.parse(Buffer.from(payload, 'base64url').toString('utf8')) as {
    uid?: string;
    email?: string;
    redirectUri?: string;
    exp?: number;
  };
  if (!decoded.uid || !decoded.email || !decoded.exp || Date.now() > decoded.exp) {
    throw new Error('OAuth state has expired. Please start linking again from Admin Settings.');
  }
  return {
    uid: decoded.uid,
    email: decoded.email.toLowerCase(),
    redirectUri: decoded.redirectUri,
  };
}

export async function completeAdminDriveOAuthCallback(
  code: string,
  stateParam: string,
  redirectUriOverride?: string,
): Promise<{ status: AdminDriveStatus; adminUid: string; savedToSecretManager: boolean }> {
  const { uid, email: expectedEmail, redirectUri: stateRedirectUri } = await verifySignedOAuthState(stateParam);
  const secrets = await loadBackendSecrets();
  if (!secrets.driveClientId || !secrets.driveClientSecret) {
    throw new Error('Google Drive OAuth client credentials are not configured.');
  }

  const resolvedRedirectUri =
    stateRedirectUri?.trim() || redirectUriOverride?.trim() || secrets.driveRedirectUri;
  const oauth2Client = createOAuth2Client(
    secrets.driveClientId,
    secrets.driveClientSecret,
    resolvedRedirectUri,
  );
  const { tokens } = await oauth2Client.getToken(code);
  if (!tokens.refresh_token && !secrets.driveRefreshToken) {
    throw new Error(
      'Google did not return a refresh token. Revoke previous app consent and retry with consent prompt.',
    );
  }

  oauth2Client.setCredentials(tokens);
  const drive = google.drive({ version: 'v3', auth: oauth2Client });
  const about = await drive.about.get({
    fields: 'user(emailAddress,displayName),storageQuota(usage,limit)',
  });

  const linkedEmail = (about.data.user?.emailAddress ?? '').trim().toLowerCase();
  const linkedDisplayName = (about.data.user?.displayName ?? '').trim();

  // Fail closed if someone signed in with a non-admin Gmail account.
  if (!isAdminDriveOwnerMatch(linkedEmail, expectedEmail)) {
    throw new Error(
      `Account mismatch: signed in as ${linkedEmail || 'unknown'}, but central storage must be linked to Admin Gmail ${expectedEmail}.`,
    );
  }

  let savedToSecretManager = false;
  if (tokens.refresh_token) {
    savedToSecretManager = await persistAdminDriveRefreshToken(tokens.refresh_token);
  }

  // Ensure root "Diploma Study Hub" app folder exists inside echo.cloud76@gmail.com's Drive
  await ensureFolder(drive, APP_DRIVE_ROOT_FOLDER, secrets.driveRootFolderId || undefined);

  return {
    adminUid: uid,
    savedToSecretManager,
    status: {
      connected: true,
      expectedAdminEmail: expectedEmail,
      linkedEmail,
      linkedDisplayName,
      matchesExpectedAdmin: true,
      rootFolderName: APP_DRIVE_ROOT_FOLDER,
      quotaUsedBytes: Number(about.data.storageQuota?.usage ?? 0),
      quotaLimitBytes: Number(about.data.storageQuota?.limit ?? 0),
      message: `Connected centrally to ${linkedEmail} → '${APP_DRIVE_ROOT_FOLDER}'. All uploads now store here automatically.`,
    },
  };
}

async function createDriveClient(expectedAdminEmail?: string): Promise<{
  drive: drive_v3.Drive;
  rootFolderId: string;
  adminOwnerEmail: string;
}> {
  const secrets = await loadBackendSecrets();
  const targetAdminEmail = (expectedAdminEmail?.trim() || secrets.adminDriveEmail).toLowerCase();

  if (!secrets.driveClientId || !secrets.driveClientSecret || !secrets.driveRefreshToken) {
    throw new Error(
      `Admin Google Drive (${targetAdminEmail}) is not linked yet. Super Admin must connect Google Drive in Admin Settings or configure Secret Manager credentials.`,
    );
  }

  const oauth2Client = createOAuth2Client(
    secrets.driveClientId,
    secrets.driveClientSecret,
    secrets.driveRedirectUri,
  );
  oauth2Client.setCredentials({
    refresh_token: secrets.driveRefreshToken,
  });

  const drive = google.drive({ version: 'v3', auth: oauth2Client });

  // Always verify that the active Drive token belongs to the designated Admin Gmail
  const about = await drive.about.get({ fields: 'user(emailAddress)' });
  const actualEmail = (about.data.user?.emailAddress ?? '').trim().toLowerCase();
  if (!isAdminDriveOwnerMatch(actualEmail, targetAdminEmail)) {
    throw new Error(
      `Refusing operation: configured Drive token belongs to ${actualEmail || 'unknown'}, expected Admin Gmail ${targetAdminEmail}.`,
    );
  }

  return {
    drive,
    rootFolderId: secrets.driveRootFolderId,
    adminOwnerEmail: actualEmail,
  };
}

export async function inspectAdminDriveStatus(expectedAdminEmail?: string): Promise<AdminDriveStatus> {
  const secrets = await loadBackendSecrets();
  const targetEmail = (expectedAdminEmail?.trim() || secrets.adminDriveEmail).toLowerCase();

  if (!secrets.driveClientId || !secrets.driveClientSecret || !secrets.driveRefreshToken) {
    return {
      connected: false,
      expectedAdminEmail: targetEmail,
      linkedEmail: '',
      linkedDisplayName: '',
      matchesExpectedAdmin: false,
      rootFolderName: APP_DRIVE_ROOT_FOLDER,
      quotaUsedBytes: 0,
      quotaLimitBytes: 0,
      message: `Google Drive is not yet linked to ${targetEmail}. Tap "Link Drive" to authorize folder '${APP_DRIVE_ROOT_FOLDER}'.`,
    };
  }

  const oauth2Client = createOAuth2Client(
    secrets.driveClientId,
    secrets.driveClientSecret,
    secrets.driveRedirectUri,
  );
  oauth2Client.setCredentials({ refresh_token: secrets.driveRefreshToken });
  const drive = google.drive({ version: 'v3', auth: oauth2Client });

  const about = await drive.about.get({
    fields: 'user(emailAddress,displayName),storageQuota(usage,limit)',
  });
  const linkedEmail = (about.data.user?.emailAddress ?? '').trim().toLowerCase();
  const matches = isAdminDriveOwnerMatch(linkedEmail, targetEmail);

  return {
    connected: matches,
    expectedAdminEmail: targetEmail,
    linkedEmail,
    linkedDisplayName: (about.data.user?.displayName ?? '').trim(),
    matchesExpectedAdmin: matches,
    rootFolderName: APP_DRIVE_ROOT_FOLDER,
    quotaUsedBytes: Number(about.data.storageQuota?.usage ?? 0),
    quotaLimitBytes: Number(about.data.storageQuota?.limit ?? 0),
    message: matches
      ? `Verified central storage in ${linkedEmail} → '${APP_DRIVE_ROOT_FOLDER}'.`
      : `Linked Drive (${linkedEmail}) does not match expected Drive (${targetEmail}). Re-link with ${targetEmail}.`,
  };
}

async function ensureFolder(
  drive: drive_v3.Drive,
  folderName: string,
  parentId?: string,
): Promise<string> {
  const safeName = sanitizeFolderSegment(folderName);
  const escapedName = safeName.replace(/'/g, "\\'");
  const parentClause = parentId ? `'${parentId}' in parents and ` : '';
  const query = `${parentClause}name = '${escapedName}' and mimeType = 'application/vnd.google-apps.folder' and trashed = false`;

  const existing = await drive.files.list({
    q: query,
    fields: 'files(id, name)',
    spaces: 'drive',
    pageSize: 1,
  });

  const match = existing.data.files?.[0]?.id;
  if (match) return match;

  const created = await drive.files.create({
    requestBody: {
      name: safeName,
      mimeType: 'application/vnd.google-apps.folder',
      parents: parentId ? [parentId] : undefined,
    },
    fields: 'id',
  });

  if (!created.data.id) {
    throw new Error(`Failed to create Drive folder ${safeName}`);
  }
  return created.data.id;
}

/**
 * Uploads a study document (PDF, DOCX, PPTX, IPYNB) privately into echo.cloud76@gmail.com's
 * Google Drive under: Diploma Study Hub/<Optional Institution>/<Branch>/<Semester>/<Category>/
 * Never uploads to personal staff drives and never creates public sharing links.
 */
export async function uploadPrivatePdfToDrive(input: DriveUploadInput): Promise<DriveUploadResult> {
  const { drive, rootFolderId, adminOwnerEmail } = await createDriveClient(input.expectedAdminEmail);
  const segments = buildDriveFolderSegments(input);

  let currentParentId: string | undefined = rootFolderId || undefined;
  for (const segment of segments) {
    currentParentId = await ensureFolder(drive, segment, currentParentId);
  }

  const ext = detectDocumentExtension(input.fileName, input.mimeType) ?? '.pdf';
  const resolvedMime = input.mimeType?.trim() || resolveMimeTypeForFile(input.fileName, input.mimeType);
  const safeFileName = sanitizeDocumentFileName(input.fileName, ext);

  const uploaded = await drive.files.create({
    requestBody: {
      name: safeFileName,
      mimeType: resolvedMime,
      parents: currentParentId ? [currentParentId] : undefined,
    },
    media: {
      mimeType: resolvedMime,
      body: Readable.from(input.fileBuffer),
    },
    fields: 'id',
  });

  if (!uploaded.data.id) {
    throw new Error('Google Drive upload returned no file ID');
  }

  return {
    driveFileId: uploaded.data.id,
    driveFolderId: currentParentId ?? '',
    driveFolderPath: segments.join('/'),
    driveOwnerEmail: adminOwnerEmail,
  };
}

export async function replacePrivatePdfInDrive(
  driveFileId: string,
  fileBuffer: Buffer,
  fileName: string,
  expectedAdminEmail?: string,
  mimeType?: string,
): Promise<string> {
  const { drive, adminOwnerEmail } = await createDriveClient(expectedAdminEmail);
  const ext = detectDocumentExtension(fileName, mimeType) ?? '.pdf';
  const resolvedMime = mimeType?.trim() || resolveMimeTypeForFile(fileName, mimeType);
  const safeFileName = sanitizeDocumentFileName(fileName, ext);

  await drive.files.update({
    fileId: driveFileId,
    requestBody: { name: safeFileName, mimeType: resolvedMime },
    media: {
      mimeType: resolvedMime,
      body: Readable.from(fileBuffer),
    },
  });
  return adminOwnerEmail;
}

export async function deletePrivatePdfFromDrive(
  driveFileId: string,
  expectedAdminEmail?: string,
): Promise<void> {
  const { drive } = await createDriveClient(expectedAdminEmail);
  await drive.files.delete({ fileId: driveFileId });
}

export async function openPrivatePdfReadStream(
  driveFileId: string,
  expectedAdminEmail?: string,
): Promise<NodeJS.ReadableStream> {
  const { drive } = await createDriveClient(expectedAdminEmail);
  const response = await drive.files.get(
    { fileId: driveFileId, alt: 'media' },
    { responseType: 'stream' },
  );
  return response.data;
}
