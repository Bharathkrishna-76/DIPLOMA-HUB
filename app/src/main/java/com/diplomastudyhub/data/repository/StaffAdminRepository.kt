package com.diplomastudyhub.data.repository

import com.diplomastudyhub.core.model.AppConfig
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.AuditLogEntry
import com.diplomastudyhub.core.model.NotificationType
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.security.OperationType
import com.diplomastudyhub.security.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class StaffAdminRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun observeStaffAssignment(staffUid: String): Flow<StaffAssignment?> =
        db.collection("staffAssignments").document(staffUid)
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(StaffAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == staffUid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "staffAssignments/$staffUid")
                }
                throw error
            }

    fun observeAllStaffAssignments(): Flow<List<StaffAssignment>> =
        db.collection("staffAssignments")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(StaffAssignment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.staffName }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "staffAssignments")
                }
                throw error
            }

    suspend fun saveStaffAssignment(
        staffUid: String,
        staffName: String,
        staffEmail: String,
        stateIds: List<String>,
        boardIds: List<String>,
        collegeIds: List<String>,
        branchIds: List<String>,
        canUploadAnyBranch: Boolean = false,
        canPublishDirectly: Boolean = false,
        canEditOwnPending: Boolean = true,
        canReplaceOwn: Boolean = true,
        active: Boolean = true,
    ): Result<Unit> {
        val path = "staffAssignments/$staffUid"
        return try {
            val adminUid = requireUserId()
            val docRef = db.collection("staffAssignments").document(staffUid)
            val existing = docRef.get().await()
            val createdAtValue = if (existing.exists()) {
                existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            } else {
                FieldValue.serverTimestamp()
            }
            docRef.set(
                mapOf(
                    "staffUid" to staffUid,
                    "staffName" to staffName.trim().take(100).ifBlank { "Staff Member" },
                    "staffEmail" to staffEmail.trim().take(200),
                    "stateIds" to stateIds.take(40),
                    "boardIds" to boardIds.take(40),
                    "collegeIds" to collegeIds.take(100),
                    "branchIds" to branchIds.take(30),
                    "canUploadAnyBranch" to canUploadAnyBranch,
                    "canPublishDirectly" to canPublishDirectly,
                    "canEditOwnPending" to canEditOwnPending,
                    "canReplaceOwn" to canReplaceOwn,
                    "active" to active,
                    "assignedBy" to adminUid,
                    "createdAt" to createdAtValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    fun observeAllStaffInvites(): Flow<List<com.diplomastudyhub.core.model.StaffInvite>> =
        db.collection("staffInvites")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    com.diplomastudyhub.core.model.StaffInvite::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "staffInvites")
                }
                throw error
            }

    suspend fun approveVerifiedGmailStaffInvite(
        normalizedGmail: String,
        displayName: String,
        branchIds: List<String>,
        canUploadAnyBranch: Boolean = false,
        canPublishDirectly: Boolean = false,
    ): Result<Unit> {
        val path = "staffInvites/$normalizedGmail"
        return try {
            val adminUid = requireUserId()
            val docRef = db.collection("staffInvites").document(normalizedGmail)
            val existing = docRef.get().await()
            val createdAtValue = if (existing.exists()) {
                existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            } else {
                FieldValue.serverTimestamp()
            }
            docRef.set(
                mapOf(
                    "email" to normalizedGmail,
                    "displayName" to displayName.trim().take(100).ifBlank {
                        normalizedGmail.substringBefore("@")
                    },
                    "branchIds" to branchIds.take(30),
                    "canUploadAnyBranch" to canUploadAnyBranch,
                    "canPublishDirectly" to canPublishDirectly,
                    "gmailVerified" to true,
                    "status" to com.diplomastudyhub.core.model.StaffInviteStatus.APPROVED.name,
                    "invitedBy" to adminUid,
                    "claimedByUid" to "",
                    "createdAt" to createdAtValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeStaffInvite(normalizedGmail: String): Result<Unit> {
        val path = "staffInvites/$normalizedGmail"
        return try {
            requireUserId()
            db.collection("staffInvites").document(normalizedGmail).update(
                mapOf(
                    "status" to com.diplomastudyhub.core.model.StaffInviteStatus.REVOKED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateStaffInviteBranches(
        normalizedGmail: String,
        branchIds: List<String>,
        canUploadAnyBranch: Boolean = false,
        canPublishDirectly: Boolean = false,
    ): Result<Unit> {
        val path = "staffInvites/$normalizedGmail"
        return try {
            requireUserId()
            db.collection("staffInvites").document(normalizedGmail).update(
                mapOf(
                    "branchIds" to branchIds.take(30),
                    "canUploadAnyBranch" to canUploadAnyBranch,
                    "canPublishDirectly" to canPublishDirectly,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeAllStudentInvites(): Flow<List<com.diplomastudyhub.core.model.StudentInvite>> =
        db.collection("studentInvites")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    com.diplomastudyhub.core.model.StudentInvite::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                ).sortedByDescending { it.updatedAt?.seconds ?: it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "studentInvites")
                }
                throw error
            }

    suspend fun approveVerifiedGmailStudentInvite(
        normalizedGmail: String,
        displayName: String,
        branchIds: List<String>,
        canAccessAllBranches: Boolean,
        invitedByRole: UserRole,
        invitedByEmail: String,
    ): Result<Unit> {
        val path = "studentInvites/$normalizedGmail"
        return try {
            val inviterUid = requireUserId()
            val docRef = db.collection("studentInvites").document(normalizedGmail)
            val existing = docRef.get().await()
            val createdAtValue = if (existing.exists()) {
                existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
            } else {
                FieldValue.serverTimestamp()
            }
            val safeRole = if (invitedByRole == UserRole.SUPER_ADMIN) UserRole.SUPER_ADMIN.name else UserRole.STAFF.name
            docRef.set(
                mapOf(
                    "email" to normalizedGmail,
                    "displayName" to displayName.trim().take(100).ifBlank {
                        normalizedGmail.substringBefore("@")
                    },
                    "branchIds" to branchIds.distinct().take(30),
                    "canAccessAllBranches" to canAccessAllBranches,
                    "gmailVerified" to true,
                    "status" to com.diplomastudyhub.core.model.StaffInviteStatus.APPROVED.name,
                    "invitedBy" to inviterUid,
                    "invitedByRole" to safeRole,
                    "invitedByEmail" to invitedByEmail.trim().lowercase().take(200),
                    "claimedByUid" to "",
                    "createdAt" to createdAtValue,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun revokeStudentInvite(normalizedGmail: String): Result<Unit> {
        val path = "studentInvites/$normalizedGmail"
        return try {
            requireUserId()
            db.collection("studentInvites").document(normalizedGmail).update(
                mapOf(
                    "status" to com.diplomastudyhub.core.model.StaffInviteStatus.REVOKED.name,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeActiveNotifications(): Flow<List<AppNotification>> =
        db.collection("notifications")
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "notifications")
                }
                throw error
            }

    suspend fun publishNotification(
        title: String,
        body: String,
        type: NotificationType,
        targetRole: String = "ALL",
        targetBranchId: String = "",
        targetSemester: Int = 0,
        materialId: String = "",
    ): Result<String> {
        val docRef = db.collection("notifications").document()
        return try {
            val adminUid = requireUserId()
            require(title.trim().length in 2..140) { "Notification title must be 2–140 characters." }
            require(body.trim().length in 2..1000) { "Notification message must be 2–1000 characters." }
            docRef.set(
                mapOf(
                    "title" to title.trim(),
                    "body" to body.trim(),
                    "type" to type.name,
                    "targetRole" to targetRole,
                    "targetBranchId" to targetBranchId,
                    "targetSemester" to targetSemester.coerceIn(0, 8),
                    "materialId" to materialId,
                    "createdBy" to adminUid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notificationId: String): Result<Unit> {
        val path = "notifications/$notificationId"
        return try {
            requireUserId()
            db.collection("notifications").document(notificationId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAuditLogs(): Flow<List<AuditLogEntry>> =
        db.collection("auditLogs")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(AuditLogEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "auditLogs")
                }
                throw error
            }

    suspend fun appendAuditLog(
        actorRole: UserRole,
        action: String,
        targetType: String,
        targetId: String,
        summary: String,
    ): Result<Unit> {
        val docRef = db.collection("auditLogs").document()
        return try {
            val user = auth.currentUser ?: throw IllegalStateException("Authentication required.")
            val validRole = if (actorRole == UserRole.SUPER_ADMIN) "SUPER_ADMIN" else "STAFF"
            docRef.set(
                mapOf(
                    "actorUid" to user.uid,
                    "actorEmail" to (user.email ?: "unknown@diplomastudyhub.app").take(200),
                    "actorRole" to validRole,
                    "action" to action.take(80),
                    "targetType" to targetType.take(60),
                    "targetId" to targetId.take(128),
                    "summary" to summary.take(500),
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docRef.path)
            Result.failure(e)
        }
    }

    fun observeAppConfig(): Flow<AppConfig> =
        db.collection("appConfig").document("global")
            .snapshots()
            .map { snapshot ->
                if (snapshot.exists()) {
                    snapshot.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        ?: AppConfig()
                } else {
                    AppConfig()
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.GET, "appConfig/global")
                }
                emit(AppConfig())
            }

    suspend fun saveAppConfig(
        maintenanceMode: Boolean,
        minAppVersionCode: Int,
        maxUploadSizeMb: Int,
        backendBaseUrl: String,
        announcementsEnabled: Boolean,
        adminDriveEmail: String = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
        driveConnected: Boolean = false,
        driveRootFolderName: String = com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER,
        githubRepo: String = "",
        shareInviteEnabled: Boolean = true,
        webDownloadEnabled: Boolean = true,
        allowNewUserSignup: Boolean = true,
    ): Result<Unit> {
        val path = "appConfig/global"
        return try {
            val adminUid = requireUserId()
            val batch = db.batch()
            val globalRef = db.collection("appConfig").document("global")
            batch.set(
                globalRef,
                mapOf(
                    "maintenanceMode" to maintenanceMode,
                    "shareInviteEnabled" to shareInviteEnabled,
                    "webDownloadEnabled" to webDownloadEnabled,
                    "allowNewUserSignup" to allowNewUserSignup,
                    "minAppVersionCode" to minAppVersionCode.coerceIn(1, Int.MAX_VALUE),
                    "maxUploadSizeMb" to maxUploadSizeMb.coerceIn(1, 100),
                    "backendBaseUrl" to backendBaseUrl.trim().take(300),
                    "announcementsEnabled" to announcementsEnabled,
                    "adminDriveEmail" to com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                    "driveConnected" to driveConnected,
                    "driveRootFolderName" to driveRootFolderName.trim().ifBlank {
                        com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER
                    }.take(120),
                    "githubRepo" to githubRepo.trim().take(160),
                    "updatedBy" to adminUid,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            // Mirror ONLY non-sensitive public status booleans to `appConfig/public`
            // so the GitHub Pages download page mirrors Web Download, Refer & Maintenance toggles independently.
            val publicRef = db.collection("appConfig").document("public")
            batch.set(
                publicRef,
                mapOf(
                    "shareInviteEnabled" to shareInviteEnabled,
                    "webDownloadEnabled" to webDownloadEnabled,
                    "maintenanceMode" to maintenanceMode,
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    /**
     * Automatically initializes `appConfig/global` & `appConfig/public` for Super Admin if missing,
     * or repairs stale placeholder URLs (`example.com` / `your-cloud-run`). Never touches branches/subjects.
     */
    suspend fun ensureAutoAppConfig(): Result<Pair<AppConfig, Boolean>> {
        val path = "appConfig/global"
        return try {
            requireUserId()
            val docRef = db.collection("appConfig").document("global")
            val snap = docRef.get().await()
            val current = if (snap.exists()) {
                snap.toObject(AppConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else {
                null
            }
            val publicSnap = runCatching { db.collection("appConfig").document("public").get().await() }.getOrNull()
            val rawUrl = current?.backendBaseUrl.orEmpty().trim()
            val lowerUrl = rawUrl.lowercase()
            val isStalePlaceholder = lowerUrl.contains("example.com") || lowerUrl.contains("your-cloud-run")
            val cleanUrl = if (isStalePlaceholder) "" else rawUrl
            val needsWrite = current == null ||
                publicSnap?.exists() != true ||
                publicSnap.contains("webDownloadEnabled") != true ||
                isStalePlaceholder ||
                (!current.driveConnected && cleanUrl.isBlank()) ||
                current.adminDriveEmail != com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL

            if (needsWrite) {
                val base = current ?: AppConfig()
                saveAppConfig(
                    maintenanceMode = base.maintenanceMode,
                    minAppVersionCode = base.minAppVersionCode,
                    maxUploadSizeMb = base.maxUploadSizeMb.coerceIn(1, 100),
                    backendBaseUrl = cleanUrl,
                    announcementsEnabled = base.announcementsEnabled,
                    adminDriveEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                    driveConnected = true,
                    driveRootFolderName = base.driveRootFolderName.ifBlank {
                        com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER
                    },
                    githubRepo = base.githubRepo,
                    shareInviteEnabled = base.shareInviteEnabled,
                    webDownloadEnabled = base.webDownloadEnabled,
                    allowNewUserSignup = base.allowNewUserSignup,
                ).getOrThrow()
                val updated = base.copy(
                    backendBaseUrl = cleanUrl,
                    adminDriveEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                    driveConnected = true,
                    driveRootFolderName = base.driveRootFolderName.ifBlank {
                        com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER
                    },
                )
                Result.success(updated to true)
            } else {
                Result.success(current to false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
