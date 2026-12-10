package com.diplomastudyhub.data.repository

import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.VisibilityScope
import com.diplomastudyhub.data.local.CachedMaterialDao
import com.diplomastudyhub.data.local.CachedMaterialEntity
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
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.tasks.await

class MaterialRepository(
    private val db: FirebaseFirestore,
    private val cachedMaterialDao: CachedMaterialDao,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    /**
     * Observes published materials matching Firestore rule predicate `status == PUBLISHED`
     * and caches metadata locally in Room for offline resilience.
     */
    fun observePublishedMaterials(limitCount: Long = 100L): Flow<List<StudyMaterial>> =
        db.collection("materials")
            .whereEqualTo("status", MaterialStatus.PUBLISHED.name)
            .limit(limitCount)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(StudyMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.uploadedAt?.seconds ?: 0L }
            }
            .onEach { list ->
                runCatching {
                    cachedMaterialDao.upsertAll(list.map(CachedMaterialEntity::fromDomain))
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "materials")
                }
                throw error
            }

    fun observeCachedPublishedMaterials(): Flow<List<StudyMaterial>> =
        cachedMaterialDao.observePublishedMaterials().map { entities -> entities.map { it.toDomain() } }

    /** Staff-scoped query matching `allow list` predicate `uploadedBy == uid`. */
    fun observeStaffUploads(staffUid: String): Flow<List<StudyMaterial>> =
        db.collection("materials")
            .whereEqualTo("uploadedBy", staffUid)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(StudyMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.uploadedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == staffUid) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "materials")
                }
                throw error
            }

    /** Super Admin only — observes all materials across PENDING, PUBLISHED, REJECTED, ARCHIVED. */
    fun observeAllMaterialsForAdmin(): Flow<List<StudyMaterial>> =
        db.collection("materials")
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(StudyMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.uploadedAt?.seconds ?: 0L }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "materials")
                }
                throw error
            }

    suspend fun getMaterialById(materialId: String): Result<StudyMaterial?> {
        val path = "materials/$materialId"
        return try {
            requireUserId()
            val doc = db.collection("materials").document(materialId).get().await()
            val item = if (doc.exists()) {
                doc.toObject(StudyMaterial::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            } else null
            Result.success(item)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun submitMaterial(
        title: String,
        description: String,
        category: String,
        stateId: String,
        boardId: String,
        collegeId: String,
        branchId: String,
        branchName: String,
        semester: Int,
        subjectId: String,
        subjectName: String,
        subjectCode: String,
        visibilityScope: VisibilityScope,
        driveFileId: String,
        driveOwnerEmail: String = "",
        driveFolderPath: String = "",
        fileName: String,
        fileSizeBytes: Long,
        mimeType: String = "application/pdf",
        publisherName: String,
        publishImmediatelyAsAdmin: Boolean = false,
    ): Result<String> {
        val docRef = db.collection("materials").document()
        val path = docRef.path
        return try {
            val uid = requireUserId()
            val status = if (publishImmediatelyAsAdmin) MaterialStatus.PUBLISHED.name else MaterialStatus.PENDING.name
            val safeCategory = category.trim().take(60).ifBlank { MaterialCategory.NOTES.name }
            val resolvedMime = com.diplomastudyhub.core.model.DocumentFormat
                .detectOrDefault(fileName, mimeType)
                .primaryMimeType
            val payload = mapOf(
                "title" to title.trim().take(200),
                "description" to description.trim().take(2000),
                "category" to safeCategory,
                "stateId" to stateId,
                "boardId" to boardId,
                "collegeId" to collegeId,
                "branchId" to branchId,
                "branchName" to branchName.trim().take(120),
                "semester" to semester.coerceIn(1, 8),
                "subjectId" to subjectId,
                "subjectName" to subjectName.trim().take(140),
                "subjectCode" to subjectCode.trim().take(32),
                "visibilityScope" to visibilityScope.name,
                "driveFileId" to driveFileId.take(256),
                "driveOwnerEmail" to driveOwnerEmail.trim().lowercase().ifBlank {
                    com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL
                }.take(200),
                "driveFolderPath" to driveFolderPath.trim().take(400),
                "fileName" to fileName.trim().take(255).ifBlank { "document.pdf" },
                "fileSizeBytes" to fileSizeBytes.coerceIn(0L, 104_857_600L),
                "mimeType" to resolvedMime,
                "uploadedBy" to uid,
                "publisherName" to publisherName.trim().take(100).ifBlank { "Faculty" },
                "uploadedAt" to FieldValue.serverTimestamp(),
                "status" to status,
                "rejectionReason" to "",
                "approvedBy" to if (publishImmediatelyAsAdmin) uid else "",
                "approvedAt" to if (publishImmediatelyAsAdmin) FieldValue.serverTimestamp() else null,
                "viewCount" to 0L,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    /** Staff editing or resubmitting their own PENDING/REJECTED submission (always returns to PENDING). */
    suspend fun updateOwnStaffMaterial(
        materialId: String,
        title: String,
        description: String,
        category: String,
        driveFileId: String,
        fileName: String,
        fileSizeBytes: Long,
    ): Result<Unit> {
        val path = "materials/$materialId"
        return try {
            requireUserId()
            val safeCategory = category.trim().take(60).ifBlank { MaterialCategory.NOTES.name }
            db.collection("materials").document(materialId).update(
                mapOf(
                    "title" to title.trim().take(200),
                    "description" to description.trim().take(2000),
                    "category" to safeCategory,
                    "driveFileId" to driveFileId.take(256),
                    "fileName" to fileName.trim().take(255),
                    "fileSizeBytes" to fileSizeBytes.coerceIn(0L, 104_857_600L),
                    "status" to MaterialStatus.PENDING.name,
                    "rejectionReason" to "",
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

    suspend fun approveMaterial(materialId: String): Result<Unit> {
        val path = "materials/$materialId"
        return try {
            val adminUid = requireUserId()
            db.collection("materials").document(materialId).update(
                mapOf(
                    "status" to MaterialStatus.PUBLISHED.name,
                    "approvedBy" to adminUid,
                    "approvedAt" to FieldValue.serverTimestamp(),
                    "rejectionReason" to "",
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

    suspend fun rejectMaterial(materialId: String, reason: String): Result<Unit> {
        val path = "materials/$materialId"
        return try {
            requireUserId()
            db.collection("materials").document(materialId).update(
                mapOf(
                    "status" to MaterialStatus.REJECTED.name,
                    "rejectionReason" to reason.trim().take(500).ifBlank { "Please verify document clarity and syllabus alignment." },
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

    suspend fun archiveMaterial(materialId: String): Result<Unit> {
        val path = "materials/$materialId"
        return try {
            requireUserId()
            db.collection("materials").document(materialId).update(
                mapOf(
                    "status" to MaterialStatus.ARCHIVED.name,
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

    suspend fun deleteMaterial(materialId: String): Result<Unit> {
        val path = "materials/$materialId"
        return try {
            requireUserId()
            db.collection("materials").document(materialId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
