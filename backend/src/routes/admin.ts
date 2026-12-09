import { timingSafeEqual } from 'node:crypto';
import { Router, type Request, type Response } from 'express';
import admin from 'firebase-admin';
import { z } from 'zod';
import { loadBackendSecrets } from '../config/secrets.js';
import { getAppFirestore, requireAuthenticatedUser, requireRole } from '../middleware/auth.js';
import {
  completeAdminDriveOAuthCallback,
  generateAdminDriveConnectUrl,
  inspectAdminDriveStatus,
} from '../services/driveService.js';

function escapeHtml(raw: string): string {
  return raw
    .replace(/&/g, '&amp;')
    .replace(/</g, '&lt;')
    .replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;')
    .replace(/'/g, '&#39;');
}

function resolveDriveRedirectUri(req: Request, configuredUri: string): string {
  if (process.env.GOOGLE_DRIVE_REDIRECT_URI?.trim()) {
    return configuredUri;
  }
  const host = (req.header('x-forwarded-host') || req.header('host') || '').trim();
  if (!host) {
    return configuredUri;
  }
  const protoHeader = (req.header('x-forwarded-proto') || req.protocol || 'https')
    .split(',')[0]
    .trim();
  const proto = host.startsWith('localhost') || host.startsWith('127.0.0.1') ? protoHeader : 'https';
  return `${proto}://${host}/api/v1/admin/drive/oauth-callback`;
}

const createStaffSchema = z.object({
  email: z.string().email(),
  displayName: z.string().min(2).max(120),
  assignedStateIds: z.array(z.string()).default([]),
  assignedBoardIds: z.array(z.string()).default([]),
  assignedCollegeIds: z.array(z.string()).default([]),
  assignedBranchIds: z.array(z.string()).min(1),
});

const dispatchNotificationSchema = z.object({
  title: z.string().min(3).max(120),
  body: z.string().min(3).max(600),
  targetScope: z.enum(['ALL', 'BRANCH', 'STATE', 'BOARD', 'COLLEGE']).default('ALL'),
  targetId: z.string().default(''),
  materialId: z.string().default(''),
  deduplicationKey: z.string().min(4).max(120),
});

export const adminRouter = Router();

/**
 * GET /api/v1/admin/drive/status
 * Verifies that centralized Google Drive storage is linked to the Super Admin's Gmail.
 */
adminRouter.get(
  '/drive/status',
  requireAuthenticatedUser,
  requireRole(['SUPER_ADMIN']),
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const configSnap = await db.collection('appConfig').doc('global').get();
      const configuredAdminEmail =
        String(configSnap.data()?.adminDriveEmail ?? '').trim() || secrets.adminDriveEmail;

      const status = await inspectAdminDriveStatus(configuredAdminEmail);

      await db.collection('appConfig').doc('global').set(
        {
          adminDriveEmail: status.expectedAdminEmail,
          driveConnected: status.connected,
          driveRootFolderName: status.rootFolderName,
          updatedBy: req.authUser!.uid,
          updatedAt: admin.firestore.FieldValue.serverTimestamp(),
        },
        { merge: true },
      );

      res.json(status);
    } catch (err) {
      res.status(500).json({ error: 'Failed to inspect Admin Drive status', detail: (err as Error).message });
    }
  },
);

/**
 * POST /api/v1/admin/drive/connect-url
 * Generates an HMAC-signed Google OAuth 2.0 consent URL targeting the Admin Gmail.
 */
adminRouter.post(
  '/drive/connect-url',
  requireAuthenticatedUser,
  requireRole(['SUPER_ADMIN']),
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const configSnap = await db.collection('appConfig').doc('global').get();
      const requestedEmail =
        typeof req.body?.adminDriveEmail === 'string' ? req.body.adminDriveEmail.trim() : '';
      const targetEmail =
        requestedEmail ||
        String(configSnap.data()?.adminDriveEmail ?? '').trim() ||
        secrets.adminDriveEmail;

      const redirectUri = resolveDriveRedirectUri(req, secrets.driveRedirectUri);
      const result = await generateAdminDriveConnectUrl(req.authUser!.uid, targetEmail, redirectUri);
      res.json(result);
    } catch (err) {
      res.status(500).json({ error: 'Unable to create Admin Drive OAuth URL', detail: (err as Error).message });
    }
  },
);

/**
 * GET /api/v1/admin/drive/oauth-callback
 * Completes Super Admin Gmail Drive OAuth linking, verifies the Gmail owner matches,
 * persists refresh token to Secret Manager (never Firestore), and updates appConfig/global.
 */
adminRouter.get('/drive/oauth-callback', async (req: Request, res: Response): Promise<void> => {
  const code = String(req.query.code ?? '');
  const state = String(req.query.state ?? '');
  const oauthError = String(req.query.error ?? '');

  res.setHeader('Content-Type', 'text/html; charset=utf-8');
  res.setHeader('Cache-Control', 'no-store');

  if (oauthError || !code || !state) {
    res.status(400).send(
      `<!doctype html><html><body style="font-family:sans-serif;padding:32px"><h2>Google Drive Linking Cancelled</h2><p>${escapeHtml(oauthError || 'Missing OAuth authorization code or state.')}</p><p>You may return to Diploma Study Hub.</p></body></html>`,
    );
    return;
  }

  try {
    const secrets = await loadBackendSecrets();
    const redirectUri = resolveDriveRedirectUri(req, secrets.driveRedirectUri);
    const { status, adminUid, savedToSecretManager } = await completeAdminDriveOAuthCallback(
      code,
      state,
      redirectUri,
    );
    const db = getAppFirestore(secrets.firestoreDatabaseId);

    await db.collection('appConfig').doc('global').set(
      {
        adminDriveEmail: status.linkedEmail,
        driveConnected: true,
        driveRootFolderName: status.rootFolderName,
        updatedBy: adminUid,
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      },
      { merge: true },
    );

    await db.collection('auditLogs').add({
      actorUid: adminUid,
      actorEmail: status.linkedEmail,
      actorRole: 'SUPER_ADMIN',
      action: 'ADMIN_DRIVE_LINKED',
      targetType: 'appConfig',
      targetId: 'global',
      summary: `Linked central Google Drive storage to Admin Gmail ${status.linkedEmail} (SecretManager=${savedToSecretManager})`,
      createdAt: admin.firestore.FieldValue.serverTimestamp(),
    });

    res.status(200).send(
      `<!doctype html><html><body style="font-family:sans-serif;padding:32px;max-width:560px"><h2>Admin Google Drive Linked</h2><p>Central storage is now verified and linked to <strong>${escapeHtml(status.linkedEmail)}</strong>.</p><p>All Staff and Admin PDF uploads will be stored privately inside <code>${escapeHtml(status.rootFolderName)}</code> under this Admin Gmail account.</p><p>You can close this tab and return to Diploma Study Hub.</p></body></html>`,
    );
  } catch (err) {
    res.status(403).send(
      `<!doctype html><html><body style="font-family:sans-serif;padding:32px;max-width:560px"><h2>Google Drive Linking Failed</h2><p>${escapeHtml((err as Error).message)}</p><p>Return to Diploma Study Hub and link using the configured Super Admin Gmail account.</p></body></html>`,
    );
  }
});

/**
 * POST /api/v1/admin/bootstrap-super-admin
 * One-time trusted server-side bootstrap for the initial Super Admin account.
 * Requires a constant-time verified bootstrap token from Secret Manager.
 */
adminRouter.post('/bootstrap-super-admin', async (req: Request, res: Response): Promise<void> => {
  try {
    const secrets = await loadBackendSecrets();
    const providedToken = String(req.header('X-Bootstrap-Token') ?? '');
    if (!secrets.superAdminBootstrapToken || !providedToken) {
      res.status(403).json({ error: 'Bootstrap token missing or unconfigured' });
      return;
    }

    const expectedBuf = Buffer.from(secrets.superAdminBootstrapToken, 'utf8');
    const providedBuf = Buffer.from(providedToken, 'utf8');
    if (expectedBuf.length !== providedBuf.length || !timingSafeEqual(expectedBuf, providedBuf)) {
      res.status(403).json({ error: 'Invalid bootstrap token' });
      return;
    }

    const email = z.string().email().parse(req.body?.email);
    const displayName = z.string().min(2).max(120).parse(req.body?.displayName ?? 'Super Admin');

    const db = getAppFirestore(secrets.firestoreDatabaseId);
    const existingAdmins = await db.collection('admins').limit(1).get();
    if (!existingAdmins.empty) {
      res.status(409).json({ error: 'Super Admin already bootstrapped' });
      return;
    }

    const authUser = await admin.auth().getUserByEmail(email);
    await admin.auth().setCustomUserClaims(authUser.uid, { role: 'SUPER_ADMIN' });

    const now = Date.now();
    await db.collection('admins').doc(authUser.uid).set({
      uid: authUser.uid,
      email,
      displayName,
      createdAt: now,
    });
    await db.collection('users').doc(authUser.uid).set(
      {
        uid: authUser.uid,
        email,
        displayName,
        role: 'SUPER_ADMIN',
        active: true,
        onboardingCompleted: true,
        updatedAt: now,
      },
      { merge: true },
    );

    res.status(201).json({ bootstrapped: true, uid: authUser.uid, role: 'SUPER_ADMIN' });
  } catch (err) {
    res.status(400).json({ error: 'Bootstrap failed', detail: (err as Error).message });
  }
});

/**
 * POST /api/v1/admin/staff
 * Creates a Staff user via Firebase Admin SDK, assigns custom claims, writes Firestore profile,
 * and returns a one-time password setup link without ever storing plaintext passwords.
 */
adminRouter.post(
  '/staff',
  requireAuthenticatedUser,
  requireRole(['SUPER_ADMIN']),
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const actor = req.authUser!;
      const parsed = createStaffSchema.safeParse(req.body);
      if (!parsed.success) {
        res.status(400).json({ error: 'Invalid staff payload', issues: parsed.error.issues });
        return;
      }

      const payload = parsed.data;
      const createdUser = await admin.auth().createUser({
        email: payload.email,
        displayName: payload.displayName,
        emailVerified: false,
        disabled: false,
      });

      await admin.auth().setCustomUserClaims(createdUser.uid, { role: 'STAFF' });
      const passwordResetLink = await admin.auth().generatePasswordResetLink(payload.email);

      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const now = Date.now();
      await db.collection('users').doc(createdUser.uid).set({
        uid: createdUser.uid,
        email: payload.email,
        displayName: payload.displayName,
        role: 'STAFF',
        active: true,
        onboardingCompleted: true,
        assignedStateIds: payload.assignedStateIds,
        assignedBoardIds: payload.assignedBoardIds,
        assignedCollegeIds: payload.assignedCollegeIds,
        assignedBranchIds: payload.assignedBranchIds,
        createdAt: now,
        updatedAt: now,
      });

      await db.collection('auditLogs').add({
        actorUid: actor.uid,
        actorEmail: actor.email,
        actorRole: actor.role,
        action: 'STAFF_CREATED',
        targetType: 'user',
        targetId: createdUser.uid,
        summary: `Provisioned Staff account for ${payload.email}`,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });

      res.status(201).json({
        uid: createdUser.uid,
        email: payload.email,
        role: 'STAFF',
        inviteResetLinkSent: true,
        passwordSetupLink: passwordResetLink,
        message: `Staff account created for ${payload.email}.`,
      });
    } catch (err) {
      res.status(500).json({ error: 'Staff creation failed', detail: (err as Error).message });
    }
  },
);

/**
 * POST /api/v1/admin/notifications/dispatch
 * Sends deduplicated FCM push notifications and records them in Firestore.
 */
adminRouter.post(
  '/notifications/dispatch',
  requireAuthenticatedUser,
  requireRole(['SUPER_ADMIN']),
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const actor = req.authUser!;
      const parsed = dispatchNotificationSchema.safeParse(req.body);
      if (!parsed.success) {
        res.status(400).json({ error: 'Invalid notification payload', issues: parsed.error.issues });
        return;
      }

      const payload = parsed.data;
      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const dedupRef = db.collection('notifications').doc(payload.deduplicationKey);
      const existing = await dedupRef.get();
      if (existing.exists) {
        res.status(200).json({ ok: true, deduplicated: true, notificationId: existing.id });
        return;
      }

      const topic =
        payload.targetScope === 'ALL'
          ? 'dsh_all_students'
          : `dsh_${payload.targetScope.toLowerCase()}_${payload.targetId.replace(/[^a-zA-Z0-9_-]/g, '_')}`;

      await admin.messaging().send({
        topic,
        notification: {
          title: payload.title,
          body: payload.body,
        },
        data: {
          materialId: payload.materialId,
          targetScope: payload.targetScope,
          targetId: payload.targetId,
        },
      });

      await dedupRef.set({
        title: payload.title,
        body: payload.body,
        type: 'ANNOUNCEMENT',
        targetRole: 'STUDENT',
        targetBranchId: payload.targetScope === 'BRANCH' ? payload.targetId : '',
        targetSemester: 0,
        materialId: payload.materialId,
        createdBy: actor.uid,
        active: true,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });

      res.status(201).json({ ok: true, dispatched: true, topic, notificationId: dedupRef.id });
    } catch (err) {
      res.status(500).json({ error: 'Notification dispatch failed', detail: (err as Error).message });
    }
  },
);
