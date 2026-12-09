package com.diplomastudyhub.data.repository

import com.diplomastudyhub.core.model.BookmarkEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.data.local.CachedBookmarkDao
import com.diplomastudyhub.data.local.CachedBookmarkEntity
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

class BookmarkRepository(
    private val db: FirebaseFirestore,
    private val cachedBookmarkDao: CachedBookmarkDao,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    fun observeBookmarks(userId: String): Flow<List<BookmarkEntity>> =
        db.collection("bookmarks")
            .whereEqualTo("userId", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(BookmarkEntity::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .onEach { list ->
                runCatching {
                    cachedBookmarkDao.clearForUser(userId)
                    cachedBookmarkDao.upsertAll(list.map(CachedBookmarkEntity::fromDomain))
                }
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, "bookmarks")
                }
                throw error
            }

    fun observeCachedBookmarks(userId: String): Flow<List<BookmarkEntity>> =
        cachedBookmarkDao.observeBookmarksForUser(userId).map { list -> list.map { it.toDomain() } }

    suspend fun toggleBookmark(material: StudyMaterial, isBookmarked: Boolean): Result<Boolean> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        val bookmarkId = "${uid}_${material.id}"
        val path = "bookmarks/$bookmarkId"
        return try {
            val docRef = db.collection("bookmarks").document(bookmarkId)
            if (isBookmarked) {
                docRef.delete().await()
                runCatching { cachedBookmarkDao.deleteById(bookmarkId) }
                Result.success(false)
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "materialId" to material.id,
                    "materialTitle" to material.title.take(200),
                    "subjectName" to material.subjectName.take(140).ifBlank { "General Subject" },
                    "branchName" to material.branchName.take(120).ifBlank { "Engineering" },
                    "semester" to material.semester.coerceIn(1, 8),
                    "category" to material.category,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (isBookmarked) OperationType.DELETE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun removeBookmarkById(bookmarkId: String): Result<Unit> {
        val path = "bookmarks/$bookmarkId"
        return try {
            requireUserId()
            db.collection("bookmarks").document(bookmarkId).delete().await()
            runCatching { cachedBookmarkDao.deleteById(bookmarkId) }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
