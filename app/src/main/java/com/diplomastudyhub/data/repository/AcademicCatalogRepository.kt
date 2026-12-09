package com.diplomastudyhub.data.repository

import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StateType
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.core.util.IndiaAcademicCatalogSeed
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

class AcademicCatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    private fun <T> observeActiveCollection(
        collectionName: String,
        clazz: Class<T>,
        sorter: (List<T>) -> List<T>,
    ): Flow<List<T>> =
        db.collection(collectionName)
            .whereEqualTo("active", true)
            .snapshots()
            .map { snapshot ->
                sorter(snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser != null) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, collectionName)
                }
                throw error
            }

    fun observeActiveStates(): Flow<List<StateEntity>> =
        observeActiveCollection("states", StateEntity::class.java) { list -> list.sortedBy { it.name } }

    fun observeActiveBoards(): Flow<List<BoardEntity>> =
        observeActiveCollection("boards", BoardEntity::class.java) { list -> list.sortedBy { it.name } }

    fun observeActiveColleges(): Flow<List<CollegeEntity>> =
        observeActiveCollection("colleges", CollegeEntity::class.java) { list -> list.sortedBy { it.name } }

    fun observeActiveBranches(): Flow<List<BranchEntity>> =
        observeActiveCollection("branches", BranchEntity::class.java) { list -> list.sortedBy { it.name } }

    fun observeActiveSemesters(): Flow<List<SemesterEntity>> =
        observeActiveCollection("semesters", SemesterEntity::class.java) { list -> list.sortedBy { it.number } }

    fun observeActiveSubjects(): Flow<List<SubjectEntity>> =
        observeActiveCollection("subjects", SubjectEntity::class.java) { list -> list.sortedBy { it.name } }

    fun observeActiveCategories(): Flow<List<CategoryEntity>> =
        observeActiveCollection("categories", CategoryEntity::class.java) { list -> list.sortedBy { it.name } }

    suspend fun addState(name: String, code: String, type: StateType): Result<String> {
        val id = FormatUtils.toSafeId(name)
        val path = "states/$id"
        return try {
            requireUserId()
            require(name.trim().length in 2..100) { "State name must be 2–100 characters." }
            require(code.trim().length in 2..10) { "State code must be 2–10 characters." }
            db.collection("states").document(id).set(
                mapOf(
                    "name" to name.trim(),
                    "code" to code.trim().uppercase(),
                    "type" to type.name,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addBoard(name: String, shortCode: String, stateId: String, websiteUrl: String? = null): Result<String> {
        val id = FormatUtils.toSafeId(shortCode.ifBlank { name })
        val path = "boards/$id"
        return try {
            requireUserId()
            require(name.trim().length in 2..150) { "Board name must be 2–150 characters." }
            require(shortCode.trim().length in 2..24) { "Board short code must be 2–24 characters." }
            require(stateId.isNotBlank()) { "Select a State/UT." }
            val payload = mapOf(
                "name" to name.trim(),
                "shortCode" to shortCode.trim().uppercase(),
                "stateId" to stateId,
                "websiteUrl" to websiteUrl?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                "active" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            db.collection("boards").document(id).set(payload).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCollege(name: String, code: String, stateId: String = "", boardId: String = "", city: String = ""): Result<String> {
        val cleanName = name.trim()
        val cleanCode = code.trim().uppercase().ifBlank {
            FormatUtils.toSafeId(cleanName).uppercase().take(12).ifBlank { "INST" }
        }
        val id = FormatUtils.toSafeId("${cleanCode}_${cleanName}").take(64)
        val path = "colleges/$id"
        return try {
            requireUserId()
            require(cleanName.length in 2..180) { "Institution name must be 2–180 characters." }
            require(cleanCode.length in 1..32) { "Institution code must be 1–32 characters." }
            db.collection("colleges").document(id).set(
                mapOf(
                    "name" to cleanName,
                    "code" to cleanCode,
                    "stateId" to stateId.trim(),
                    "boardId" to boardId.trim(),
                    "city" to city.trim().take(100),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addCategory(name: String, description: String = ""): Result<String> {
        val cleanName = name.trim().replace(Regex("\\s+"), " ")
        val code = FormatUtils.toSafeId(cleanName).uppercase().take(48)
        val id = FormatUtils.toSafeId(cleanName).lowercase().take(64)
        val path = "categories/$id"
        return try {
            val uid = requireUserId()
            require(cleanName.length in 2..60) { "Category name must be 2–60 characters." }
            require(code.length >= 2) { "Category name must contain letters or numbers." }
            db.collection("categories").document(id).set(
                mapOf(
                    "name" to cleanName,
                    "code" to code,
                    "description" to description.trim().take(240),
                    "createdBy" to uid,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addBranch(name: String, shortCode: String, description: String, totalSemesters: Int = 6): Result<String> {
        val id = FormatUtils.toSafeId(shortCode.ifBlank { name })
        val path = "branches/$id"
        return try {
            requireUserId()
            require(name.trim().length in 2..120) { "Branch name must be 2–120 characters." }
            require(shortCode.trim().length in 2..16) { "Branch code must be 2–16 characters." }
            db.collection("branches").document(id).set(
                mapOf(
                    "name" to name.trim(),
                    "shortCode" to shortCode.trim().uppercase(),
                    "description" to description.trim().take(500),
                    "totalSemesters" to totalSemesters.coerceIn(1, 8),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSemester(number: Int, label: String): Result<String> {
        val safeNumber = number.coerceIn(1, 8)
        val id = "sem_$safeNumber"
        val path = "semesters/$id"
        return try {
            requireUserId()
            db.collection("semesters").document(id).set(
                mapOf(
                    "number" to safeNumber,
                    "label" to label.trim().ifBlank { "Semester $safeNumber" }.take(40),
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addSubject(name: String, code: String, branchId: String, semester: Int, boardId: String = ""): Result<String> {
        val id = FormatUtils.toSafeId("${branchId}_${code}_${semester}")
        val path = "subjects/$id"
        return try {
            requireUserId()
            require(name.trim().length in 2..140) { "Subject name must be 2–140 characters." }
            require(code.trim().length in 2..32) { "Subject code must be 2–32 characters." }
            require(branchId.isNotBlank()) { "Select a branch." }
            db.collection("subjects").document(id).set(
                mapOf(
                    "name" to name.trim(),
                    "code" to code.trim().uppercase(),
                    "branchId" to branchId,
                    "semester" to semester.coerceIn(1, 8),
                    "boardId" to boardId,
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCatalogItem(collection: String, docId: String): Result<Unit> {
        val path = "$collection/$docId"
        return try {
            requireUserId()
            db.collection(collection).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    /**
     * Super Admin one-tap bootstrapper for all 36 Indian States/UTs, major Diploma Boards,
     * Polytechnic Colleges, 10 Branches, 6 Semesters, and foundational Subjects.
     */
    suspend fun bootstrapIndiaAcademicCatalog(): Result<Int> {
        return try {
            requireUserId()
            var count = 0
            val batch1 = db.batch()
            IndiaAcademicCatalogSeed.allStatesAndUTs.forEach { state ->
                batch1.set(
                    db.collection("states").document(state.id),
                    mapOf(
                        "name" to state.name,
                        "code" to state.code,
                        "type" to state.type.name,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                count++
            }
            IndiaAcademicCatalogSeed.initialBoards.forEach { board ->
                batch1.set(
                    db.collection("boards").document(board.id),
                    mapOf(
                        "name" to board.name,
                        "shortCode" to board.shortCode,
                        "stateId" to board.stateId,
                        "websiteUrl" to board.websiteUrl,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                count++
            }
            batch1.commit().await()

            val batch2 = db.batch()
            IndiaAcademicCatalogSeed.initialBranches.forEach { branch ->
                batch2.set(
                    db.collection("branches").document(branch.id),
                    mapOf(
                        "name" to branch.name,
                        "shortCode" to branch.shortCode,
                        "description" to branch.description,
                        "totalSemesters" to branch.totalSemesters,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                count++
            }
            for (sem in 1..6) {
                batch2.set(
                    db.collection("semesters").document("sem_$sem"),
                    mapOf(
                        "number" to sem,
                        "label" to "Semester $sem",
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                count++
            }
            IndiaAcademicCatalogSeed.initialSubjects.forEach { sub ->
                batch2.set(
                    db.collection("subjects").document(sub.id),
                    mapOf(
                        "name" to sub.name,
                        "code" to sub.code,
                        "branchId" to sub.branchId,
                        "semester" to sub.semester,
                        "boardId" to sub.boardId,
                        "active" to true,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
                count++
            }
            batch2.commit().await()
            Result.success(count)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "catalog_bootstrap")
            Result.failure(e)
        }
    }
}
