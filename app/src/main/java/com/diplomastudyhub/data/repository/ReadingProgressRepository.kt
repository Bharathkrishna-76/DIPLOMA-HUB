package com.diplomastudyhub.data.repository

import androidx.annotation.Keep
import com.diplomastudyhub.core.model.DocumentFormat
import com.diplomastudyhub.data.local.ReadingProgressEntry
import com.diplomastudyhub.security.OperationType
import com.diplomastudyhub.security.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

@Keep
@IgnoreExtraProperties
data class StudentReadingProgressEntity(
    @DocumentId val id: String = "",
    val materialId: String = "",
    val title: String = "",
    val fileName: String = "",
    val mimeType: String = DocumentFormat.PDF.primaryMimeType,
    val currentPage: Int = 0,
    val totalPages: Int = 1,
    @ServerTimestamp val updatedAt: Timestamp? = null,
) {
    fun toEntry(): ReadingProgressEntry {
        val safeTotal = totalPages.coerceAtLeast(1)
        val safePage = currentPage.coerceIn(0, safeTotal - 1)
        return ReadingProgressEntry(
            materialId = materialId.ifBlank { id },
            title = title.ifBlank { "Document" },
            fileName = fileName,
            mimeType = mimeType.ifBlank { DocumentFormat.PDF.primaryMimeType },
            currentPage = safePage,
            totalPages = safeTotal,
            updatedAtMs = updatedAt?.toDate()?.time ?: 0L,
        )
    }
}

/**
 * Strictly Student-only, per-user reading progress cloud sync repository.
 *
 * Isolation & role guarantees (mirrored in firestore.rules):
 * - Stored under `/users/{studentUid}/readingProgress/{materialId}` so one user's
 *   reading progress can NEVER leak or sync to another user.
 * - Only active STUDENT accounts may read, write, or sync reading progress; Staff
 *   and Super Admin never call this repository and are also denied server-side.
 */
class ReadingProgressRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireAuthenticatedUid(expectedUid: String): String {
        val currentUid = auth.currentUser?.uid
        require(!currentUid.isNullOrBlank() && currentUid == expectedUid) {
            "Authenticated student session required for reading progress sync."
        }
        return currentUid
    }

    private fun progressCollection(userId: String) =
        db.collection("users").document(userId).collection("readingProgress")

    fun observeStudentReadingProgress(userId: String): Flow<List<ReadingProgressEntry>> {
        if (userId.isBlank() || auth.currentUser?.uid != userId) {
            return flowOf(emptyList())
        }
        val path = "users/$userId/readingProgress"
        return progressCollection(userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    StudentReadingProgressEntity::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
                )
                    .map { it.toEntry() }
                    .filter { it.materialId.isNotBlank() }
                    .sortedByDescending { it.updatedAtMs }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                emit(emptyList())
            }
    }

    suspend fun getStudentReadingProgress(
        userId: String,
        materialId: String,
    ): Result<ReadingProgressEntry?> {
        if (userId.isBlank() || materialId.isBlank()) return Result.success(null)
        val path = "users/$userId/readingProgress/$materialId"
        return try {
            requireAuthenticatedUid(userId)
            val snap = progressCollection(userId).document(materialId).get().await()
            val entity = snap.toObject(
                StudentReadingProgressEntity::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
            )
            Result.success(entity?.takeIf { it.materialId.isNotBlank() || it.id.isNotBlank() }?.toEntry())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun saveStudentReadingProgress(
        userId: String,
        materialId: String,
        title: String,
        fileName: String,
        mimeType: String,
        currentPage: Int,
        totalPages: Int,
    ): Result<Unit> {
        if (userId.isBlank() || materialId.isBlank()) return Result.success(Unit)
        val path = "users/$userId/readingProgress/$materialId"
        return try {
            requireAuthenticatedUid(userId)
            val safeTotal = totalPages.coerceIn(1, 50_000)
            val safePage = currentPage.coerceIn(0, safeTotal - 1)
            val payload = mapOf(
                "materialId" to materialId.take(128),
                "title" to title.trim().ifBlank { "Document" }.take(200),
                "fileName" to fileName.trim().take(255),
                "mimeType" to mimeType.trim().ifBlank { DocumentFormat.PDF.primaryMimeType }.take(128),
                "currentPage" to safePage,
                "totalPages" to safeTotal,
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            progressCollection(userId).document(materialId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
