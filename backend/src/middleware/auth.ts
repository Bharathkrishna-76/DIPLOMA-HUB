import type { Request, Response, NextFunction } from 'express';
import admin from 'firebase-admin';
import { getFirestore } from 'firebase-admin/firestore';
import { loadBackendSecrets } from '../config/secrets.js';
import type { AuthUserProfile, UserRole } from '../security/accessControl.js';

declare global {
  namespace Express {
    interface Request {
      authUser?: AuthUserProfile;
    }
  }
}

export function getAppFirestore(databaseId: string) {
  return getFirestore(admin.app(), databaseId);
}

export async function requireAuthenticatedUser(
  req: Request,
  res: Response,
  next: NextFunction,
): Promise<void> {
  try {
    const secrets = await loadBackendSecrets();
    const authHeader = req.header('Authorization') ?? '';
    if (!authHeader.startsWith('Bearer ')) {
      res.status(401).json({ error: 'Missing Bearer Firebase ID token' });
      return;
    }

    const idToken = authHeader.slice('Bearer '.length).trim();
    const decoded = await admin.auth().verifyIdToken(idToken, true);

    // Verify App Check token when enforced
    let appCheckVerified = false;
    const appCheckHeader = req.header('X-Firebase-AppCheck');
    if (appCheckHeader) {
      try {
        await admin.appCheck().verifyToken(appCheckHeader);
        appCheckVerified = true;
      } catch {
        appCheckVerified = false;
      }
    }

    if (secrets.enforceAppCheck && !appCheckVerified) {
      res.status(401).json({ error: 'Invalid or missing Firebase App Check token' });
      return;
    }

    const db = getAppFirestore(secrets.firestoreDatabaseId);
    const userDoc = await db.collection('users').doc(decoded.uid).get();
    if (!userDoc.exists) {
      res.status(403).json({ error: 'User profile not provisioned' });
      return;
    }

    const data = userDoc.data() ?? {};
    const profile: AuthUserProfile = {
      uid: decoded.uid,
      email: String(data.email ?? decoded.email ?? ''),
      displayName: String(data.displayName ?? decoded.name ?? ''),
      role: (data.role as UserRole) ?? 'STUDENT',
      active: Boolean(data.active),
      emailVerified: Boolean(decoded.email_verified),
      appCheckVerified,
      selectedStateId: String(data.selectedStateId ?? ''),
      selectedBoardId: String(data.selectedBoardId ?? ''),
      selectedCollegeId: String(data.selectedCollegeId ?? ''),
      assignedStateIds: Array.isArray(data.assignedStateIds) ? data.assignedStateIds.map(String) : [],
      assignedBoardIds: Array.isArray(data.assignedBoardIds) ? data.assignedBoardIds.map(String) : [],
      assignedCollegeIds: Array.isArray(data.assignedCollegeIds) ? data.assignedCollegeIds.map(String) : [],
      assignedBranchIds: Array.isArray(data.assignedBranchIds) ? data.assignedBranchIds.map(String) : [],
    };

    if (!profile.active) {
      res.status(403).json({ error: 'Account is disabled or suspended' });
      return;
    }

    req.authUser = profile;
    next();
  } catch (err) {
    res.status(401).json({ error: 'Token verification failed', detail: (err as Error).message });
  }
}

export function requireRole(allowedRoles: UserRole[]) {
  return (req: Request, res: Response, next: NextFunction): void => {
    const user = req.authUser;
    if (!user || !allowedRoles.includes(user.role)) {
      res.status(403).json({ error: 'Insufficient role permissions' });
      return;
    }
    next();
  };
}
