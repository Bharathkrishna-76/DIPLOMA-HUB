import { randomBytes } from 'node:crypto';
import { SecretManagerServiceClient } from '@google-cloud/secret-manager';

export interface BackendSecrets {
  adminDriveEmail: string;
  driveClientId: string;
  driveClientSecret: string;
  driveRedirectUri: string;
  driveRefreshToken: string;
  driveRootFolderId: string;
  driveOAuthStateSecret: string;
  superAdminBootstrapToken: string;
  firestoreDatabaseId: string;
  enforceAppCheck: boolean;
  maxUploadBytes: number;
  allowedOrigins: string[];
}

const secretClient = new SecretManagerServiceClient();
const runtimeStateSecret = randomBytes(32).toString('hex');
let cachedSecrets: BackendSecrets | null = null;

async function readSecretOrEnv(secretNameEnv: string, directEnv: string): Promise<string> {
  const direct = process.env[directEnv]?.trim();
  if (direct) return direct;

  const projectId = process.env.GCP_PROJECT_ID?.trim();
  const secretName = process.env[secretNameEnv]?.trim();
  if (!projectId || !secretName) {
    return '';
  }

  try {
    const [version] = await secretClient.accessSecretVersion({
      name: `projects/${projectId}/secrets/${secretName}/versions/latest`,
    });
    const rawData = version.payload?.data;
    if (!rawData) return '';
    const text = typeof rawData === 'string' ? rawData : Buffer.from(rawData).toString('utf8');
    return text.trim();
  } catch (err) {
    console.error(`[SecretManager] Failed to access secret ${secretName}:`, (err as Error).message);
    return '';
  }
}

export async function loadBackendSecrets(): Promise<BackendSecrets> {
  if (cachedSecrets) return cachedSecrets;

  const [driveClientId, driveClientSecret, driveRefreshToken, superAdminBootstrapToken] =
    await Promise.all([
      readSecretOrEnv('DRIVE_CLIENT_ID_SECRET', 'GOOGLE_DRIVE_CLIENT_ID'),
      readSecretOrEnv('DRIVE_CLIENT_SECRET_SECRET', 'GOOGLE_DRIVE_CLIENT_SECRET'),
      readSecretOrEnv('DRIVE_REFRESH_TOKEN_SECRET', 'GOOGLE_DRIVE_REFRESH_TOKEN'),
      readSecretOrEnv('BOOTSTRAP_TOKEN_SECRET', 'SUPER_ADMIN_BOOTSTRAP_TOKEN'),
    ]);

  const maxUploadMb = Number(process.env.MAX_UPLOAD_SIZE_MB ?? '25');
  const allowedOrigins = (process.env.ALLOWED_ORIGINS ?? '')
    .split(',')
    .map((origin) => origin.trim())
    .filter((origin) => origin.length > 0 && origin !== '*');

  cachedSecrets = {
    adminDriveEmail: (process.env.ADMIN_DRIVE_EMAIL?.trim() || 'echo.cloud76@gmail.com').toLowerCase(),
    driveClientId,
    driveClientSecret,
    driveRedirectUri:
      process.env.GOOGLE_DRIVE_REDIRECT_URI?.trim() ||
      'http://localhost:8080/api/v1/admin/drive/oauth-callback',
    driveRefreshToken,
    driveRootFolderId: process.env.GOOGLE_DRIVE_ROOT_FOLDER_ID?.trim() || '',
    driveOAuthStateSecret: process.env.DRIVE_OAUTH_STATE_SECRET?.trim() || runtimeStateSecret,
    superAdminBootstrapToken,
    firestoreDatabaseId:
      process.env.FIRESTORE_DATABASE_ID?.trim() ||
      'ai-studio-android-diplomas-8fd53a9a-c50e-481a-ba53-680facfdb5fd',
    enforceAppCheck: process.env.ENFORCE_APP_CHECK !== 'false',
    maxUploadBytes: Math.max(1, Math.min(50, maxUploadMb)) * 1024 * 1024,
    allowedOrigins,
  };

  return cachedSecrets;
}

/**
 * Persists a newly linked Admin Gmail Drive refresh token into Google Cloud Secret Manager
 * (when GCP_PROJECT_ID and DRIVE_REFRESH_TOKEN_SECRET are configured) and updates the in-memory cache.
 * Never writes refresh tokens to Firestore, logs, or local files.
 */
export async function persistAdminDriveRefreshToken(newRefreshToken: string): Promise<boolean> {
  const secrets = await loadBackendSecrets();
  secrets.driveRefreshToken = newRefreshToken;

  const projectId = process.env.GCP_PROJECT_ID?.trim();
  const secretName = process.env.DRIVE_REFRESH_TOKEN_SECRET?.trim();
  if (!projectId || !secretName) {
    return false;
  }

  await secretClient.addSecretVersion({
    parent: `projects/${projectId}/secrets/${secretName}`,
    payload: {
      data: Buffer.from(newRefreshToken, 'utf8'),
    },
  });
  return true;
}
