package com.diplomastudyhub.staff

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.model.VisibilityScope
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.data.remote.BackendNetworkClient
import com.diplomastudyhub.data.repository.AcademicCatalogRepository
import com.diplomastudyhub.data.repository.MaterialRepository
import com.diplomastudyhub.data.repository.StaffAdminRepository
import com.diplomastudyhub.security.FileUploadValidator
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.security.unwrapFirestoreErrorOrThrowCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

data class SelectedPdfMeta(
    val uri: Uri,
    val fileName: String,
    val mimeType: String?,
    val sizeBytes: Long,
    val headerBytes: ByteArray?,
)

@OptIn(ExperimentalCoroutinesApi::class)
class StaffViewModel(
    private val currentUserId: String,
    private val catalogRepository: AcademicCatalogRepository,
    private val materialRepository: MaterialRepository,
    private val staffAdminRepository: StaffAdminRepository,
    private val backendClient: BackendNetworkClient,
) : ViewModel() {

    private val _isUploading = MutableStateFlow(false)
    val isUploading: StateFlow<Boolean> = _isUploading.asStateFlow()

    private val _statusMessage = MutableStateFlow<String?>(null)
    val statusMessage: StateFlow<String?> = _statusMessage.asStateFlow()

    private val retryTrigger = MutableStateFlow(0)

    fun retryLoadUploads() {
        retryTrigger.value = retryTrigger.value + 1
    }

    val assignment: StateFlow<StaffAssignment?> = retryTrigger
        .flatMapLatest {
            staffAdminRepository.observeStaffAssignment(currentUserId)
                .catch { error ->
                    val root = error.unwrapFirestoreErrorOrThrowCancellation()
                    Log.w(TAG, "Staff assignment error: ${root.message}")
                    emit(null)
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val myUploadsState: StateFlow<UiState<List<StudyMaterial>>> = retryTrigger
        .flatMapLatest {
            materialRepository.observeStaffUploads(currentUserId)
                .map<List<StudyMaterial>, UiState<List<StudyMaterial>>> { UiState.Success(it) }
                .catch { error ->
                    val root = error.unwrapFirestoreErrorOrThrowCancellation()
                    emit(UiState.Error(root.message ?: "Failed to load your uploads."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val states: StateFlow<List<StateEntity>> = catalogRepository.observeActiveStates()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val boards: StateFlow<List<BoardEntity>> = catalogRepository.observeActiveBoards()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val colleges: StateFlow<List<CollegeEntity>> = catalogRepository.observeActiveColleges()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val branches: StateFlow<List<BranchEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveBranches()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val semesters: StateFlow<List<SemesterEntity>> = catalogRepository.observeActiveSemesters()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val subjects: StateFlow<List<SubjectEntity>> = catalogRepository.observeActiveSubjects()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = catalogRepository.observeActiveCategories()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    fun createCategory(
        user: UserProfile,
        name: String,
        description: String = "",
        onCreated: (String) -> Unit = {},
    ) {
        val cleanName = name.trim()
        if (cleanName.length < 2) {
            _statusMessage.value = "Enter a category name (at least 2 characters)."
            return
        }
        val code = FormatUtils.toSafeId(cleanName).uppercase().take(48)
        viewModelScope.launch {
            _isUploading.value = true
            val result = catalogRepository.addCategory(cleanName, description)
            _isUploading.value = false
            result.onSuccess { categoryId ->
                staffAdminRepository.appendAuditLog(
                    actorRole = user.parsedRole,
                    action = "CREATE_CATEGORY",
                    targetType = "category",
                    targetId = categoryId,
                    summary = "Created category '$cleanName' ($code)",
                )
                _statusMessage.value = "Category '$cleanName' created."
                onCreated(code)
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Unable to create category."
            }
        }
    }

    suspend fun inspectSelectedPdf(context: Context, uri: Uri): SelectedPdfMeta? = withContext(Dispatchers.IO) {
        runCatching {
            val resolver = context.contentResolver
            var name = "document.pdf"
            var size = 0L
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (nameIdx >= 0) name = cursor.getString(nameIdx) ?: name
                    if (sizeIdx >= 0) size = cursor.getLong(sizeIdx)
                }
            }
            val mimeType = resolver.getType(uri)
            val header = resolver.openInputStream(uri)?.use { stream ->
                val buf = ByteArray(64)
                val read = stream.read(buf)
                if (read > 0) buf.copyOf(read) else null
            }
            SelectedPdfMeta(uri = uri, fileName = name, mimeType = mimeType, sizeBytes = size, headerBytes = header)
        }.getOrNull()
    }

    fun submitMaterialUpload(
        user: UserProfile,
        selectedPdf: SelectedPdfMeta?,
        title: String,
        description: String,
        stateId: String,
        stateName: String,
        boardId: String,
        boardName: String,
        collegeId: String,
        collegeName: String,
        visibilityScope: VisibilityScope,
        branchId: String,
        branchName: String,
        semester: Int,
        subjectId: String,
        subjectName: String,
        subjectCode: String,
        category: String,
        adminDriveEmail: String = RoleGuard.BOOTSTRAPPED_ADMIN_EMAIL,
        maxUploadSizeMb: Int = 25,
        onComplete: () -> Unit = {},
    ) {
        if (selectedPdf == null) {
            _statusMessage.value = "Please select a PDF, Word (.docx), PPTX, or Notebook (.ipynb) file."
            return
        }
        val cleanCategory = category.trim()
        if (cleanCategory.length < 2) {
            _statusMessage.value = "Please select or create a category."
            return
        }
        if (branchId.isBlank()) {
            _statusMessage.value = if (branches.value.isEmpty()) {
                "No branches exist yet. Ask the Super Admin to add a branch in Admin → Branches."
            } else {
                "Please select a branch before submitting."
            }
            return
        }
        val isSuperAdmin = user.parsedRole == UserRole.SUPER_ADMIN
        if (!isSuperAdmin && !RoleGuard.canStaffUploadToBranch(assignment.value, branchId)) {
            _statusMessage.value = "Upload restricted to your registered branch(es). Ask Super Admin to assign this branch or enable 'Any Branch Upload' in Admin → Permissions."
            return
        }

        val cleanSubjectName = subjectName.trim()
        val resolvedSubjectId = subjectId.trim().ifBlank {
            if (cleanSubjectName.length >= 2) {
                FormatUtils.toSafeId("${branchId}_${cleanSubjectName}_${semester}")
            } else {
                ""
            }
        }
        val resolvedSubjectCode = subjectCode.trim().uppercase().ifBlank {
            FormatUtils.toSafeId(cleanSubjectName).uppercase().take(10)
        }

        val validation = FileUploadValidator.validateMetadataAndFile(
            title = title,
            description = description,
            branchId = branchId,
            subjectId = resolvedSubjectId,
            semester = semester,
            visibilityScope = visibilityScope,
            stateId = stateId,
            boardId = boardId,
            collegeId = collegeId,
            fileName = selectedPdf.fileName,
            mimeType = selectedPdf.mimeType,
            fileSizeBytes = selectedPdf.sizeBytes,
            headerBytes = selectedPdf.headerBytes,
            maxSizeMb = maxUploadSizeMb,
        )
        if (!validation.valid) {
            _statusMessage.value = validation.errorMessage
            return
        }

        val resolvedFormat = com.diplomastudyhub.core.model.DocumentFormat.detectOrDefault(
            selectedPdf.fileName,
            selectedPdf.mimeType,
        )
        val expectedAdminDrive = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL

        viewModelScope.launch {
            _isUploading.value = true

            if (backendClient.isBuiltInVaultActive()) {
                val bytesResult = backendClient.readSelectedDocumentBytes(selectedPdf.uri)
                val bytes = bytesResult.getOrElse { err ->
                    _isUploading.value = false
                    _statusMessage.value = err.message ?: "Unable to read the selected document."
                    return@launch
                }
                val allocatedId = materialRepository.allocateMaterialId()
                val folderPath = com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.buildStructuredFolderPath(
                    stateName = stateName,
                    boardName = boardName,
                    collegeName = collegeName,
                    branchName = branchName,
                    semester = semester,
                    subjectName = cleanSubjectName,
                    category = cleanCategory,
                )
                val metaResult = materialRepository.submitMaterial(
                    title = title,
                    description = description,
                    category = cleanCategory,
                    stateId = stateId,
                    boardId = boardId,
                    collegeId = collegeId,
                    branchId = branchId,
                    branchName = branchName,
                    semester = semester,
                    subjectId = resolvedSubjectId,
                    subjectName = cleanSubjectName,
                    subjectCode = resolvedSubjectCode,
                    visibilityScope = visibilityScope,
                    driveFileId = "${com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.FIRESTORE_VAULT_PREFIX}$allocatedId",
                    driveOwnerEmail = expectedAdminDrive,
                    driveFolderPath = folderPath,
                    fileName = selectedPdf.fileName,
                    fileSizeBytes = bytes.size.toLong(),
                    mimeType = resolvedFormat.primaryMimeType,
                    publisherName = user.displayName.ifBlank { user.email },
                    publishImmediatelyAsAdmin = isSuperAdmin,
                    preAllocatedId = allocatedId,
                )
                metaResult.onFailure { err ->
                    _isUploading.value = false
                    _statusMessage.value = err.message ?: "Unable to create document record."
                    return@launch
                }

                val chunkResult = materialRepository.uploadDocumentChunksToVault(allocatedId, bytes)
                if (chunkResult.isFailure) {
                    // Roll back metadata doc so no unreadable entry stays behind
                    materialRepository.deleteMaterial(allocatedId)
                    _isUploading.value = false
                    _statusMessage.value = chunkResult.exceptionOrNull()?.message
                        ?: "Upload failed while saving to Built-in Cloud Storage. Please retry."
                    return@launch
                }

                _isUploading.value = false
                staffAdminRepository.appendAuditLog(
                    actorRole = user.parsedRole,
                    action = if (isSuperAdmin) "ADMIN_PUBLISH_MATERIAL" else "STAFF_SUBMIT_MATERIAL",
                    targetType = "material",
                    targetId = allocatedId,
                    summary = "Uploaded ${resolvedFormat.badge} '${title.trim()}' [$cleanCategory] to Built-in Cloud Storage ($folderPath)",
                )
                _statusMessage.value = if (isSuperAdmin) {
                    "Saved ${resolvedFormat.badge} to Built-in Cloud Storage and published."
                } else {
                    "Saved ${resolvedFormat.badge} to Built-in Cloud Storage for Super Admin approval."
                }
                onComplete()
                return@launch
            }

            val uploadResult = backendClient.uploadPdfToBackend(
                fileUri = selectedPdf.uri,
                fileName = selectedPdf.fileName,
                mimeType = resolvedFormat.primaryMimeType,
                stateId = stateId,
                stateName = stateName,
                boardId = boardId,
                boardName = boardName,
                collegeId = collegeId,
                collegeName = collegeName,
                branchId = branchId,
                branchName = branchName,
                semester = semester,
                subjectId = resolvedSubjectId,
                subjectName = cleanSubjectName,
                category = cleanCategory,
                title = title,
            )

            uploadResult.onFailure { err ->
                _isUploading.value = false
                _statusMessage.value = err.message
                    ?: "Upload failed. Check your internet connection or Personal Drive URL in Admin Settings."
                return@launch
            }

            val driveResp = uploadResult.getOrThrow()
            val resolvedOwnerEmail = driveResp.driveOwnerEmail.trim().lowercase().ifBlank { expectedAdminDrive }
            // Defense-in-depth: confirm destination Drive matches echo.cloud76@gmail.com only
            if (driveResp.driveOwnerEmail.isNotBlank() && resolvedOwnerEmail != expectedAdminDrive) {
                _isUploading.value = false
                _statusMessage.value =
                    "Upload blocked: destination Drive ($resolvedOwnerEmail) does not match locked Drive ($expectedAdminDrive)."
                return@launch
            }

            val finalFileName = driveResp.fileName.ifBlank { selectedPdf.fileName }
            val finalMimeType = driveResp.mimeType.ifBlank { resolvedFormat.primaryMimeType }

            val firestoreResult = materialRepository.submitMaterial(
                title = title,
                description = description,
                category = cleanCategory,
                stateId = stateId,
                boardId = boardId,
                collegeId = collegeId,
                branchId = branchId,
                branchName = branchName,
                semester = semester,
                subjectId = resolvedSubjectId,
                subjectName = cleanSubjectName,
                subjectCode = resolvedSubjectCode,
                visibilityScope = visibilityScope,
                driveFileId = driveResp.driveFileId,
                driveOwnerEmail = expectedAdminDrive,
                driveFolderPath = driveResp.folderPath,
                fileName = finalFileName,
                fileSizeBytes = driveResp.fileSizeBytes.takeIf { it > 0L } ?: selectedPdf.sizeBytes,
                mimeType = finalMimeType,
                publisherName = user.displayName.ifBlank { user.email },
                publishImmediatelyAsAdmin = isSuperAdmin,
            )

            _isUploading.value = false
            firestoreResult.onSuccess { materialId ->
                staffAdminRepository.appendAuditLog(
                    actorRole = user.parsedRole,
                    action = if (isSuperAdmin) "ADMIN_PUBLISH_MATERIAL" else "STAFF_SUBMIT_MATERIAL",
                    targetType = "material",
                    targetId = materialId,
                    summary = "Uploaded ${resolvedFormat.badge} '${title.trim()}' [$cleanCategory] to $expectedAdminDrive (${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER}) for $branchName Sem $semester",
                )
                _statusMessage.value = if (isSuperAdmin) {
                    "Saved ${resolvedFormat.badge} to $expectedAdminDrive (${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER}) and published."
                } else {
                    "Saved ${resolvedFormat.badge} to $expectedAdminDrive (${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER}) for approval."
                }
                onComplete()
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Failed to save material metadata."
            }
        }
    }

    fun resubmitOwnMaterial(
        user: UserProfile,
        material: StudyMaterial,
        newTitle: String,
        newDescription: String,
        newCategory: String,
    ) {
        if (!RoleGuard.canStaffEditSubmission(user, material)) {
            _statusMessage.value = "Only pending or rejected submissions owned by you can be edited."
            return
        }
        viewModelScope.launch {
            _isUploading.value = true
            val result = materialRepository.updateOwnStaffMaterial(
                materialId = material.id,
                title = newTitle,
                description = newDescription,
                category = newCategory,
                driveFileId = material.driveFileId,
                fileName = material.fileName,
                fileSizeBytes = material.fileSizeBytes,
            )
            _isUploading.value = false
            result.onSuccess {
                staffAdminRepository.appendAuditLog(
                    actorRole = user.parsedRole,
                    action = "STAFF_RESUBMIT_MATERIAL",
                    targetType = "material",
                    targetId = material.id,
                    summary = "Resubmitted '${newTitle.trim()}' for approval",
                )
                _statusMessage.value = "Submission updated and queued for Super Admin approval."
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Failed to update submission."
            }
        }
    }

    fun consumeMessage() {
        _statusMessage.value = null
    }

    private companion object {
        const val TAG = "StaffVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
