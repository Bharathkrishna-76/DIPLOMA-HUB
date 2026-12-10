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
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.tasks.await

class AcademicCatalogRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid ?: throw IllegalStateException("Authentication required.")

    /**
     * Preserves the existing `createdAt` timestamp when overwriting a deterministic document ID,
     * so Firestore security rules (`incoming().createdAt == existing().createdAt`) always succeed.
     */
    private suspend fun resolveCreatedAt(docRef: DocumentReference): Any {
        val existing = runCatching { docRef.get().await() }.getOrNull()
        return if (existing != null && existing.exists()) {
            existing.getTimestamp("createdAt") ?: FieldValue.serverTimestamp()
        } else {
            FieldValue.serverTimestamp()
        }
    }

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
            .retryWhen { cause, attempt ->
                val firestoreError = generateSequence(cause) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && cause is CancellationException) {
                    false
                } else if (auth.currentUser != null && attempt < 4) {
                    delay(1_200L * (attempt + 1))
                    true
                } else {
                    false
                }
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

    /**
     * Returns only custom institutions explicitly added by Super Admin (`stateId == ""` and `boardId == ""`),
     * filtering out any legacy default Indian polytechnic colleges seeded by earlier builds.
     */
    fun observeActiveColleges(): Flow<List<CollegeEntity>> =
        observeActiveCollection("colleges", CollegeEntity::class.java) { list ->
            list.filter { it.stateId.isBlank() && it.boardId.isBlank() }
                .sortedBy { it.name }
        }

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
            val docRef = db.collection("states").document(id)
            val createdAt = resolveCreatedAt(docRef)
            docRef.set(
                mapOf(
                    "name" to name.trim(),
                    "code" to code.trim().uppercase(),
                    "type" to type.name,
                    "active" to true,
                    "createdAt" to createdAt,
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
            val docRef = db.collection("boards").document(id)
            val createdAt = resolveCreatedAt(docRef)
            val payload = mapOf(
                "name" to name.trim(),
                "shortCode" to shortCode.trim().uppercase(),
                "stateId" to stateId,
                "websiteUrl" to websiteUrl?.trim()?.takeIf { it.isNotBlank() }?.take(300),
                "active" to true,
                "createdAt" to createdAt,
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            docRef.set(payload).await()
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
            val docRef = db.collection("colleges").document(id)
            val createdAt = resolveCreatedAt(docRef)
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "code" to cleanCode,
                    "stateId" to "",
                    "boardId" to "",
                    "city" to city.trim().take(100),
                    "active" to true,
                    "createdAt" to createdAt,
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

    /**
     * Removes any previously seeded default Indian college documents (`stateId != ""` or `boardId != ""`)
     * from Firestore so students and admins never see default institute names again.
     */
    suspend fun purgeLegacySeededColleges(): Result<Int> {
        return try {
            requireUserId()
            val snapshot = db.collection("colleges").get().await()
            val legacyDocs = snapshot.documents.filter { doc ->
                val stateId = doc.getString("stateId").orEmpty()
                val boardId = doc.getString("boardId").orEmpty()
                stateId.isNotBlank() || boardId.isNotBlank()
            }
            if (legacyDocs.isEmpty()) return Result.success(0)
            legacyDocs.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(legacyDocs.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "colleges_legacy_purge")
            Result.failure(e)
        }
    }

    suspend fun deleteAllColleges(): Result<Int> {
        return try {
            requireUserId()
            val snapshot = db.collection("colleges").get().await()
            if (snapshot.isEmpty) return Result.success(0)
            snapshot.documents.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
            Result.success(snapshot.size())
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "colleges")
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
            val docRef = db.collection("categories").document(id)
            val createdAt = resolveCreatedAt(docRef)
            docRef.set(
                mapOf(
                    "name" to cleanName,
                    "code" to code,
                    "description" to description.trim().take(240),
                    "createdBy" to uid,
                    "active" to true,
                    "createdAt" to createdAt,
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
            val docRef = db.collection("branches").document(id)
            val createdAt = resolveCreatedAt(docRef)
            docRef.set(
                mapOf(
                    "name" to name.trim(),
                    "shortCode" to shortCode.trim().uppercase(),
                    "description" to description.trim().take(500),
                    "totalSemesters" to totalSemesters.coerceIn(1, 8),
                    "active" to true,
                    "createdAt" to createdAt,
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
            val docRef = db.collection("semesters").document(id)
            val createdAt = resolveCreatedAt(docRef)
            docRef.set(
                mapOf(
                    "number" to safeNumber,
                    "label" to label.trim().ifBlank { "Semester $safeNumber" }.take(40),
                    "active" to true,
                    "createdAt" to createdAt,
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
            val docRef = db.collection("subjects").document(id)
            val createdAt = resolveCreatedAt(docRef)
            docRef.set(
                mapOf(
                    "name" to name.trim(),
                    "code" to code.trim().uppercase(),
                    "branchId" to branchId,
                    "semester" to semester.coerceIn(1, 8),
                    "boardId" to boardId,
                    "active" to true,
                    "createdAt" to createdAt,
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

    data class AutoSetupCatalogResult(
        val branchesAdded: Int = 0,
        val semestersAdded: Int = 0,
        val subjectsAdded: Int = 0,
        val categoriesAdded: Int = 0,
    ) {
        val totalAdded: Int get() = branchesAdded + semestersAdded + subjectsAdded + categoriesAdded
    }

    /**
     * Idempotent automatic setup for Super Admin: creates any missing starter Branches,
     * Semesters 1–6, foundational Subjects, and core study Categories without overwriting
     * existing entries or seeding default colleges/institutes.
     */
    suspend fun ensureStarterCatalogAutoSetup(): Result<AutoSetupCatalogResult> {
        return try {
            val uid = requireUserId()
            val existingBranchIds = db.collection("branches").get().await().documents.map { it.id }.toSet()
            val existingSemesterIds = db.collection("semesters").get().await().documents.map { it.id }.toSet()
            val existingSubjectIds = db.collection("subjects").get().await().documents.map { it.id }.toSet()
            val existingCategoryIds = db.collection("categories").get().await().documents.map { it.id }.toSet()

            var branchesAdded = 0
            var semestersAdded = 0
            var subjectsAdded = 0
            var categoriesAdded = 0

            val batch = db.batch()

            if (existingBranchIds.isEmpty()) {
                IndiaAcademicCatalogSeed.initialBranches.forEach { branch ->
                    batch.set(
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
                    branchesAdded++
                }
            }

            if (existingSemesterIds.isEmpty()) {
                for (sem in 1..6) {
                    batch.set(
                        db.collection("semesters").document("sem_$sem"),
                        mapOf(
                            "number" to sem,
                            "label" to "Semester $sem",
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    semestersAdded++
                }
            }

            if (existingSubjectIds.isEmpty()) {
                IndiaAcademicCatalogSeed.initialSubjects.forEach { sub ->
                    batch.set(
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
                    subjectsAdded++
                }
            }

            if (existingCategoryIds.isEmpty()) {
                val starterCategories = listOf(
                    Triple("study_notes", "Study Notes", "Unit-wise lecture notes and concise summaries"),
                    Triple("previous_papers", "Previous Year Papers", "Past diploma board exam question papers"),
                    Triple("syllabus", "Syllabus", "Official branch and semester curriculum copies"),
                    Triple("lab_manuals", "Lab Manuals", "Practical experiments and viva preparation"),
                    Triple("question_banks", "Question Banks", "Important exam questions and model answers"),
                    Triple("lecture_slides", "Lecture Slides", "Classroom presentations and notebooks"),
                )
                starterCategories.forEach { (id, name, desc) ->
                    batch.set(
                        db.collection("categories").document(id),
                        mapOf(
                            "name" to name,
                            "code" to id.uppercase(),
                            "description" to desc,
                            "createdBy" to uid,
                            "active" to true,
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp(),
                        )
                    )
                    categoriesAdded++
                }
            }

            val result = AutoSetupCatalogResult(
                branchesAdded = branchesAdded,
                semestersAdded = semestersAdded,
                subjectsAdded = subjectsAdded,
                categoriesAdded = categoriesAdded,
            )
            if (result.totalAdded > 0) {
                batch.commit().await()
            }
            Result.success(result)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "catalog_auto_setup")
            Result.failure(e)
        }
    }

    /**
     * Super Admin one-tap starter catalog setup for Branches, Semesters, foundational Subjects,
     * and Categories. Deliberately does NOT seed default colleges/institutes.
     */
    suspend fun bootstrapIndiaAcademicCatalog(): Result<Int> =
        ensureStarterCatalogAutoSetup().map { it.totalAdded }
}
