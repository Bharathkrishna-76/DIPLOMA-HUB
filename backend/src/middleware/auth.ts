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
    const role = (data.role as UserRole) ?? 'STUDENT';

    // Enforce global Maintenance Mode for all non-admin clients (including older installed APKs)
    if (role !== 'SUPER_ADMIN') {
      const configDoc = await db.collection('appConfig').doc('global').get();
      if (configDoc.exists && configDoc.data()?.maintenanceMode === true) {
        res.status(503).json({ error: 'App is currently under maintenance. Please try again later.' });
        return;
      }
    }

    let assignedStateIds = Array.isArray(data.assignedStateIds) ? data.assignedStateIds.map(String) : [];
    let assignedBoardIds = Array.isArray(data.assignedBoardIds) ? data.assignedBoardIds.map(String) : [];
    let assignedCollegeIds = Array.isArray(data.assignedCollegeIds) ? data.assignedCollegeIds.map(String) : [];
    let assignedBranchIds = Array.isArray(data.assignedBranchIds) ? data.assignedBranchIds.map(String) : [];
    const allowedBranchIds = Array.isArray(data.allowedBranchIds) ? data.allowedBranchIds.map(String) : [];
    const canAccessAllBranches = data.canAccessAllBranches !== false;

    let canUploadAnyBranch = false;
    let canPublishDirectly = false;
    if (role === 'STAFF') {
      const assignmentDoc = await db.collection('staffAssignments').doc(decoded.uid).get();
      if (assignmentDoc.exists) {
        const assignment = assignmentDoc.data() ?? {};
        if (assignment.active === false) {
          res.status(403).json({ error: 'Staff access has been disabled by Super Admin' });
          return;
        }
        canUploadAnyBranch = assignment.canUploadAnyBranch === true;
        canPublishDirectly = assignment.canPublishDirectly === true;
        if (Array.isArray(assignment.stateIds)) {
          assignedStateIds = Array.from(new Set([...assignedStateIds, ...assignment.stateIds.map(String)]));
        }
        if (Array.isArray(assignment.boardIds)) {
          assignedBoardIds = Array.from(new Set([...assignedBoardIds, ...assignment.boardIds.map(String)]));
        }
        if (Array.isArray(assignment.collegeIds)) {
          assignedCollegeIds = Array.from(new Set([...assignedCollegeIds, ...assignment.collegeIds.map(String)]));
        }
        if (Array.isArray(assignment.branchIds)) {
          assignedBranchIds = Array.from(new Set([...assignedBranchIds, ...assignment.branchIds.map(String)]));
        }
      }
    }

    const profile: AuthUserProfile = {
      uid: decoded.uid,
      email: String(data.email ?? decoded.email ?? ''),
      displayName: String(data.displayName ?? decoded.name ?? ''),
      role,
      active: Boolean(data.active),
      emailVerified: Boolean(decoded.email_verified),
      appCheckVerified,
      selectedStateId: String(data.selectedStateId ?? data.stateId ?? ''),
      selectedBoardId: String(data.selectedBoardId ?? data.boardId ?? ''),
      selectedCollegeId: String(data.selectedCollegeId ?? data.collegeId ?? ''),
      assignedStateIds,
      assignedBoardIds,
      assignedCollegeIds,
      assignedBranchIds,
      allowedBranchIds,
      canAccessAllBranches,
      canUploadAnyBranch,
      canPublishDirectly,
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
