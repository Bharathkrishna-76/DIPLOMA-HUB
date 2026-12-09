import { Router, type Request, type Response } from 'express';
import admin from 'firebase-admin';
import multer from 'multer';
import { z } from 'zod';
import { loadBackendSecrets } from '../config/secrets.js';
import { getAppFirestore, requireAuthenticatedUser, requireRole } from '../middleware/auth.js';
import {
  evaluatePdfStreamAccess,
  evaluateUploadAuthorization,
  sanitizeFolderSegment,
  validatePdfPayload,
  type MaterialRecord,
  type VisibilityScope,
} from '../security/accessControl.js';
import {
  deletePrivatePdfFromDrive,
  openPrivatePdfReadStream,
  replacePrivatePdfInDrive,
  uploadPrivatePdfToDrive,
} from '../services/driveService.js';

const upload = multer({
  storage: multer.memoryStorage(),
  limits: { fileSize: 50 * 1024 * 1024 },
});

const uploadMetadataSchema = z.object({
  title: z.string().min(3).max(200),
  description: z.string().max(2000).default(''),
  stateId: z.string().default(''),
  stateName: z.string().default('AllIndia'),
  boardId: z.string().default(''),
  boardName: z.string().default('General'),
  collegeId: z.string().default(''),
  collegeName: z.string().default('General'),
  branchId: z.string().default(''),
  branchName: z.string().min(1),
  semester: z.string().default('Semester_1'),
  semesterId: z.string().optional(),
  semesterName: z.string().optional(),
  subjectId: z.string().default(''),
  subjectName: z.string().default('General'),
  subjectCode: z.string().default(''),
  category: z.enum([
    'NOTES',
    'PREVIOUS_PAPER',
    'PREVIOUS_QUESTION_PAPER',
    'IMPORTANT_QUESTIONS',
    'MODEL_PAPER',
    'LAB_MANUAL',
    'ASSIGNMENT',
    'OTHER',
  ]),
  visibilityScope: z.enum(['NATIONAL', 'STATE', 'BOARD', 'COLLEGE']).default('NATIONAL'),
});

async function resolveConfiguredAdminDriveEmail(
  db: FirebaseFirestore.Firestore,
  fallbackEmail: string,
): Promise<string> {
  const snap = await db.collection('appConfig').doc('global').get();
  return (String(snap.data()?.adminDriveEmail ?? '').trim() || fallbackEmail).toLowerCase();
}

export const materialsRouter = Router();

/**
 * POST /api/v1/materials/upload
 * Validates PDF header, size, MIME, and RBAC scope, then uploads the PDF privately
 * into the Super Admin's central Google Drive account (never to a staff member's Drive).
 */
materialsRouter.post(
  '/upload',
  requireAuthenticatedUser,
  requireRole(['STAFF', 'SUPER_ADMIN']),
  upload.single('file'),
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const user = req.authUser!;
      const file = req.file;

      if (!file) {
        res.status(400).json({ error: 'PDF file multipart field "file" is required' });
        return;
      }

      const fileValidation = validatePdfPayload(
        file.buffer,
        file.originalname,
        file.mimetype,
        secrets.maxUploadBytes,
      );
      if (!fileValidation.valid) {
        res.status(400).json({ error: fileValidation.error });
        return;
      }

      const parsed = uploadMetadataSchema.safeParse(req.body);
      if (!parsed.success) {
        res.status(400).json({ error: 'Invalid material metadata', issues: parsed.error.issues });
        return;
      }

      const meta = parsed.data;
      const effectiveBranchId = meta.branchId || meta.branchName;
      const authz = evaluateUploadAuthorization(
        user,
        effectiveBranchId,
        meta.stateId,
        meta.boardId,
        meta.collegeId,
      );
      if (!authz.allowed) {
        res.status(authz.statusCode).json({ error: authz.reason });
        return;
      }

      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const adminDriveEmail = await resolveConfiguredAdminDriveEmail(db, secrets.adminDriveEmail);

      const driveResult = await uploadPrivatePdfToDrive({
        fileBuffer: file.buffer,
        fileName: file.originalname,
        stateName: meta.stateName,
        boardName: meta.boardName,
        collegeName: meta.collegeName,
        branchName: meta.branchName,
        semesterName: meta.semesterName || meta.semester || meta.semesterId || 'Semester_1',
        category: meta.category,
        expectedAdminEmail: adminDriveEmail,
      });

      const safeFileName =
        sanitizeFolderSegment(file.originalname.replace(/\.pdf$/i, ''), 'material') + '.pdf';

      res.status(201).json({
        driveFileId: driveResult.driveFileId,
        folderPath: driveResult.driveFolderPath,
        driveFolderPath: driveResult.driveFolderPath,
        driveOwnerEmail: driveResult.driveOwnerEmail,
        fileName: safeFileName,
        fileSizeBytes: file.size,
        message: `Uploaded to Admin Google Drive (${driveResult.driveOwnerEmail})`,
      });
    } catch (err) {
      res.status(500).json({ error: 'Upload failed', detail: (err as Error).message });
    }
  },
);

/**
 * PUT /api/v1/materials/:id/replace
 * Replaces an existing PDF inside the Super Admin's central Google Drive.
 */
materialsRouter.put(
  '/:id/replace',
  requireAuthenticatedUser,
  requireRole(['STAFF', 'SUPER_ADMIN']),
  upload.single('file'),
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const user = req.authUser!;
      const file = req.file;
      if (!file) {
        res.status(400).json({ error: 'Replacement PDF file is required' });
        return;
      }

      const validation = validatePdfPayload(
        file.buffer,
        file.originalname,
        file.mimetype,
        secrets.maxUploadBytes,
      );
      if (!validation.valid) {
        res.status(400).json({ error: validation.error });
        return;
      }

      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const docRef = db.collection('materials').doc(req.params.id);
      const snap = await docRef.get();
      if (!snap.exists) {
        res.status(404).json({ error: 'Material not found' });
        return;
      }

      const data = snap.data()!;
      const uploaderUid = String(data.uploadedBy ?? data.uploadedByUid ?? '');
      const isStaffOwner = user.role === 'STAFF' && uploaderUid === user.uid && data.status !== 'PUBLISHED';
      if (user.role !== 'SUPER_ADMIN' && !isStaffOwner) {
        res.status(403).json({ error: 'Not authorized to replace this document' });
        return;
      }

      const adminDriveEmail = await resolveConfiguredAdminDriveEmail(db, secrets.adminDriveEmail);
      const verifiedOwner = await replacePrivatePdfInDrive(
        String(data.driveFileId),
        file.buffer,
        file.originalname,
        adminDriveEmail,
      );

      await docRef.update({
        fileName: sanitizeFolderSegment(file.originalname.replace(/\.pdf$/i, ''), 'material') + '.pdf',
        fileSizeBytes: file.size,
        driveOwnerEmail: verifiedOwner,
        status: user.role === 'SUPER_ADMIN' ? data.status : 'PENDING',
        rejectionReason: '',
        updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      });

      res.json({ materialId: snap.id, replaced: true, driveOwnerEmail: verifiedOwner });
    } catch (err) {
      res.status(500).json({ error: 'Replace failed', detail: (err as Error).message });
    }
  },
);

/**
 * DELETE /api/v1/materials/:id
 * Deletes a private Drive PDF from the Super Admin's Google Drive and removes Firestore metadata.
 */
materialsRouter.delete(
  '/:id',
  requireAuthenticatedUser,
  requireRole(['SUPER_ADMIN']),
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const user = req.authUser!;
      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const docRef = db.collection('materials').doc(req.params.id);
      const snap = await docRef.get();
      if (!snap.exists) {
        res.status(404).json({ error: 'Material not found' });
        return;
      }

      const adminDriveEmail = await resolveConfiguredAdminDriveEmail(db, secrets.adminDriveEmail);
      const driveFileId = String(snap.data()?.driveFileId ?? '');
      if (driveFileId) {
        await deletePrivatePdfFromDrive(driveFileId, adminDriveEmail);
      }
      await docRef.delete();
      await db.collection('auditLogs').add({
        actorUid: user.uid,
        actorEmail: user.email,
        actorRole: user.role,
        action: 'MATERIAL_DELETED',
        targetType: 'material',
        targetId: snap.id,
        summary: `Deleted material ${snap.id} from Admin Drive (${adminDriveEmail})`,
        createdAt: admin.firestore.FieldValue.serverTimestamp(),
      });

      res.json({ ok: true, deleted: true, materialId: snap.id });
    } catch (err) {
      res.status(500).json({ error: 'Delete failed', detail: (err as Error).message });
    }
  },
);

/**
 * GET /api/v1/materials/:id/stream
 * Enforces all 7 security checks and streams PDF inline from the Super Admin's private Google Drive.
 */
materialsRouter.get(
  '/:id/stream',
  requireAuthenticatedUser,
  async (req: Request, res: Response): Promise<void> => {
    try {
      const secrets = await loadBackendSecrets();
      const user = req.authUser!;
      const db = getAppFirestore(secrets.firestoreDatabaseId);
      const docRef = db.collection('materials').doc(req.params.id);
      const snap = await docRef.get();

      const material: MaterialRecord | null = snap.exists
        ? {
            id: snap.id,
            title: String(snap.data()?.title ?? ''),
            status: snap.data()?.status ?? 'PENDING',
            visibilityScope: (snap.data()?.visibilityScope as VisibilityScope) ?? 'NATIONAL',
            stateId: String(snap.data()?.stateId ?? ''),
            boardId: String(snap.data()?.boardId ?? ''),
            collegeId: String(snap.data()?.collegeId ?? ''),
            branchId: String(snap.data()?.branchId ?? ''),
            semesterId: String(snap.data()?.semester ?? snap.data()?.semesterId ?? ''),
            subjectId: String(snap.data()?.subjectId ?? ''),
            category: String(snap.data()?.category ?? ''),
            driveFileId: String(snap.data()?.driveFileId ?? ''),
            uploadedByUid: String(snap.data()?.uploadedBy ?? snap.data()?.uploadedByUid ?? ''),
            fileName: String(snap.data()?.fileName ?? 'document.pdf'),
          }
        : null;

      const decision = evaluatePdfStreamAccess(user, material, secrets.enforceAppCheck);
      if (!decision.allowed || !material) {
        res.status(decision.statusCode).json({ error: decision.reason });
        return;
      }

      const adminDriveEmail = await resolveConfiguredAdminDriveEmail(db, secrets.adminDriveEmail);

      // Increment view counter asynchronously
      docRef
        .update({ viewCount: admin.firestore.FieldValue.increment(1) })
        .catch(() => undefined);

      const safeFilename = sanitizeFolderSegment(material.fileName.replace(/\.pdf$/i, ''), 'document') + '.pdf';
      res.setHeader('Content-Type', 'application/pdf');
      res.setHeader('Content-Disposition', `inline; filename="${safeFilename}"`);
      res.setHeader('Cache-Control', 'no-store, no-cache, must-revalidate, private');
      res.setHeader('Pragma', 'no-cache');
      res.setHeader('X-Content-Type-Options', 'nosniff');

      const stream = await openPrivatePdfReadStream(material.driveFileId, adminDriveEmail);
      stream.on('error', () => {
        if (!res.headersSent) {
          res.status(502).json({ error: 'Upstream PDF stream error' });
        } else {
          res.end();
        }
      });
      stream.pipe(res);
    } catch (err) {
      res.status(500).json({ error: 'Unable to stream PDF', detail: (err as Error).message });
    }
  },
);
