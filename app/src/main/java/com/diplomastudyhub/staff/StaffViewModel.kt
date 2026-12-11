package com.diplomastudyhub.staff

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diplomastudyhub.admin.StaffGmailVerificationState
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StudentInvite
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.model.VisibilityScope
import com.diplomastudyhub.core.util.CatalogSyncResolver
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.data.remote.BackendNetworkClient
import com.diplomastudyhub.data.repository.AcademicCatalogRepository
import com.diplomastudyhub.data.repository.MaterialRepository
import com.diplomastudyhub.data.repository.StaffAdminRepository
import com.diplomastudyhub.security.FileUploadValidator
import com.diplomastudyhub.security.GmailValidationResult
import com.diplomastudyhub.security.GmailVerifier
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.security.unwrapFirestoreErrorOrThrowCancellation
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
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

data class UploadProgressState(
    val active: Boolean = false,
    val progress: Float = 0f,
    val fileName: String = "",
    val stageLabel: String = "",
    val bytesTransferred: Long = 0L,
    val totalBytes: Long = 0L,
    val currentChunk: Int = 0,
    val totalChunks: Int = 0,
    val completed: Boolean = false,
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

    private val _uploadProgress = MutableStateFlow(UploadProgressState())
    val uploadProgress: StateFlow<UploadProgressState> = _uploadProgress.asStateFlow()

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

    private val _studentGmailVerificationState =
        MutableStateFlow<StaffGmailVerificationState>(StaffGmailVerificationState.Idle)
    val studentGmailVerificationState: StateFlow<StaffGmailVerificationState> =
        _studentGmailVerificationState.asStateFlow()

    val states: StateFlow<List<StateEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveStates()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val boards: StateFlow<List<BoardEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveBoards()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val colleges: StateFlow<List<CollegeEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveColleges()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val branches: StateFlow<List<BranchEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveBranches()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val semesters: StateFlow<List<SemesterEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveSemesters()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val subjects: StateFlow<List<SubjectEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveSubjects()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val categories: StateFlow<List<CategoryEntity>> = retryTrigger
        .flatMapLatest {
            catalogRepository.observeActiveCategories()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val studentInvites: StateFlow<List<StudentInvite>> = retryTrigger
        .flatMapLatest {
            staffAdminRepository.observeAllStudentInvites()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val rawUploadsState: StateFlow<UiState<List<StudyMaterial>>> = retryTrigger
        .flatMapLatest {
            materialRepository.observeStaffUploads(currentUserId)
                .map<List<StudyMaterial>, UiState<List<StudyMaterial>>> { UiState.Success(it) }
                .catch { error ->
                    val root = error.unwrapFirestoreErrorOrThrowCancellation()
                    emit(UiState.Error(root.message ?: "Failed to load your uploads."))
                }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val myUploadsState: StateFlow<UiState<List<StudyMaterial>>> = combine(
        rawUploadsState,
        branches,
        subjects,
    ) { state, liveBranches, liveSubjects ->
        when (state) {
            is UiState.Success -> UiState.Success(
                CatalogSyncResolver.applyLiveCatalogNames(state.data, liveBranches, liveSubjects)
            )
            else -> state
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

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
            _statusMessage.value = "Upload restricted to your registered branch(es). Ask Super Admin to assign this branch or enable 'Any Branch Upload' in Admin → Users → Permissions."
            return
        }
        val canDirectPublish = isSuperAdmin ||
            (assignment.value?.active == true && assignment.value?.canPublishDirectly == true)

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
            _uploadProgress.value = UploadProgressState(
                active = true,
                progress = 0.06f,
                fileName = selectedPdf.fileName,
                stageLabel = "Preparing ${resolvedFormat.badge} file...",
                bytesTransferred = 0L,
                totalBytes = selectedPdf.sizeBytes.coerceAtLeast(0L),
            )

            if (backendClient.isBuiltInVaultActive()) {
                val bytesResult = backendClient.readSelectedDocumentBytes(selectedPdf.uri)
                val bytes = bytesResult.getOrElse { err ->
                    _isUploading.value = false
                    _uploadProgress.value = UploadProgressState()
                    _statusMessage.value = err.message ?: "Unable to read the selected document."
                    return@launch
                }
                val totalBytes = bytes.size.toLong()
                _uploadProgress.value = UploadProgressState(
                    active = true,
                    progress = 0.16f,
                    fileName = selectedPdf.fileName,
                    stageLabel = "Creating secure document record...",
                    bytesTransferred = 0L,
                    totalBytes = totalBytes,
                )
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
                    fileSizeBytes = totalBytes,
                    mimeType = resolvedFormat.primaryMimeType,
                    publisherName = user.displayName.ifBlank { user.email },
                    publishImmediatelyAsAdmin = canDirectPublish,
                    preAllocatedId = allocatedId,
                )
                metaResult.onFailure { err ->
                    _isUploading.value = false
                    _uploadProgress.value = UploadProgressState()
                    _statusMessage.value = err.message ?: "Unable to create document record."
                    return@launch
                }

                val chunkResult = materialRepository.uploadDocumentChunksToVault(
                    materialId = allocatedId,
                    bytes = bytes,
                    onProgress = { uploadedChunks, totalChunks, uploadedBytes, total ->
                        val ratio = if (totalChunks > 0) uploadedChunks.toFloat() / totalChunks.toFloat() else 1f
                        _uploadProgress.value = UploadProgressState(
                            active = true,
                            progress = (0.22f + ratio * 0.72f).coerceIn(0.22f, 0.94f),
                            fileName = selectedPdf.fileName,
                            stageLabel = if (totalChunks > 1) {
                                "Uploading part ${uploadedChunks.coerceAtMost(totalChunks)} of $totalChunks to Cloud Storage..."
                            } else {
                                "Uploading to Built-in Cloud Storage..."
                            },
                            bytesTransferred = uploadedBytes,
                            totalBytes = total,
                            currentChunk = uploadedChunks,
                            totalChunks = totalChunks,
                        )
                    },
                )
                if (chunkResult.isFailure) {
                    // Roll back metadata doc so no unreadable entry stays behind
                    materialRepository.deleteMaterial(allocatedId)
                    _isUploading.value = false
                    _uploadProgress.value = UploadProgressState()
                    _statusMessage.value = chunkResult.exceptionOrNull()?.message
                        ?: "Upload failed while saving to Built-in Cloud Storage. Please retry."
                    return@launch
                }

                _uploadProgress.value = UploadProgressState(
                    active = true,
                    progress = 1f,
                    fileName = selectedPdf.fileName,
                    stageLabel = if (canDirectPublish) "Published directly to Students!" else "Submitted for Admin approval!",
                    bytesTransferred = totalBytes,
                    totalBytes = totalBytes,
                    completed = true,
                )
                staffAdminRepository.appendAuditLog(
                    actorRole = user.parsedRole,
                    action = when {
                        isSuperAdmin -> "ADMIN_PUBLISH_MATERIAL"
                        canDirectPublish -> "STAFF_DIRECT_PUBLISH_MATERIAL"
                        else -> "STAFF_SUBMIT_MATERIAL"
                    },
                    targetType = "material",
                    targetId = allocatedId,
                    summary = "Uploaded ${resolvedFormat.badge} '${title.trim()}' [$cleanCategory] to Built-in Cloud Storage ($folderPath)",
                )
                kotlinx.coroutines.delay(550L)
                _isUploading.value = false
                _uploadProgress.value = UploadProgressState()
                _statusMessage.value = when {
                    isSuperAdmin -> "Saved ${resolvedFormat.badge} to Built-in Cloud Storage and published."
                    canDirectPublish -> "Published directly to Students! Saved ${resolvedFormat.badge} to Built-in Cloud Storage."
                    else -> "Saved ${resolvedFormat.badge} to Built-in Cloud Storage for Super Admin approval."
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
                onProgress = { fraction, sentBytes, totalBytes ->
                    _uploadProgress.value = UploadProgressState(
                        active = true,
                        progress = fraction.coerceIn(0.08f, 0.92f),
                        fileName = selectedPdf.fileName,
                        stageLabel = if (fraction < 0.86f) {
                            "Uploading to Personal Google Drive..."
                        } else {
                            "Verifying Drive folder & saving..."
                        },
                        bytesTransferred = sentBytes,
                        totalBytes = totalBytes,
                    )
                },
            )

            uploadResult.onFailure { err ->
                _isUploading.value = false
                _uploadProgress.value = UploadProgressState()
                _statusMessage.value = err.message
                    ?: "Upload failed. Check your internet connection or Personal Drive URL in Admin Settings."
                return@launch
            }

            val driveResp = uploadResult.getOrThrow()
            val resolvedOwnerEmail = driveResp.driveOwnerEmail.trim().lowercase().ifBlank { expectedAdminDrive }
            // Defense-in-depth: confirm destination Drive matches echo.cloud76@gmail.com only
            if (driveResp.driveOwnerEmail.isNotBlank() && resolvedOwnerEmail != expectedAdminDrive) {
                _isUploading.value = false
                _uploadProgress.value = UploadProgressState()
                _statusMessage.value =
                    "Upload blocked: destination Drive ($resolvedOwnerEmail) does not match locked Drive ($expectedAdminDrive)."
                return@launch
            }

            val finalFileName = driveResp.fileName.ifBlank { selectedPdf.fileName }
            val finalMimeType = driveResp.mimeType.ifBlank { resolvedFormat.primaryMimeType }
            val finalBytes = driveResp.fileSizeBytes.takeIf { it > 0L } ?: selectedPdf.sizeBytes

            _uploadProgress.value = UploadProgressState(
                active = true,
                progress = 0.94f,
                fileName = finalFileName,
                stageLabel = "Saving study catalog metadata...",
                bytesTransferred = finalBytes,
                totalBytes = finalBytes,
            )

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
                fileSizeBytes = finalBytes,
                mimeType = finalMimeType,
                publisherName = user.displayName.ifBlank { user.email },
                publishImmediatelyAsAdmin = canDirectPublish,
            )

            firestoreResult.onSuccess { materialId ->
                _uploadProgress.value = UploadProgressState(
                    active = true,
                    progress = 1f,
                    fileName = finalFileName,
                    stageLabel = if (canDirectPublish) "Published directly to Students!" else "Submitted for Admin approval!",
                    bytesTransferred = finalBytes,
                    totalBytes = finalBytes,
                    completed = true,
                )
                staffAdminRepository.appendAuditLog(
                    actorRole = user.parsedRole,
                    action = when {
                        isSuperAdmin -> "ADMIN_PUBLISH_MATERIAL"
                        canDirectPublish -> "STAFF_DIRECT_PUBLISH_MATERIAL"
                        else -> "STAFF_SUBMIT_MATERIAL"
                    },
                    targetType = "material",
                    targetId = materialId,
                    summary = "Uploaded ${resolvedFormat.badge} '${title.trim()}' [$cleanCategory] to $expectedAdminDrive (${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER}) for $branchName Sem $semester",
                )
                kotlinx.coroutines.delay(550L)
                _isUploading.value = false
                _uploadProgress.value = UploadProgressState()
                _statusMessage.value = when {
                    isSuperAdmin -> "Saved ${resolvedFormat.badge} to $expectedAdminDrive (${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER}) and published."
                    canDirectPublish -> "Published directly to Students! Saved ${resolvedFormat.badge} to $expectedAdminDrive."
                    else -> "Saved ${resolvedFormat.badge} to $expectedAdminDrive (${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER}) for approval."
                }
                onComplete()
            }.onFailure { err ->
                _isUploading.value = false
                _uploadProgress.value = UploadProgressState()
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
        newFileName: String = material.fileName,
    ) {
        if (!RoleGuard.canStaffEditSubmission(user, material)) {
            _statusMessage.value = "Only pending or rejected submissions owned by you can be edited."
            return
        }
        val cleanTitle = newTitle.trim()
        if (cleanTitle.length < 3) {
            _statusMessage.value = "Document title must be at least 3 characters."
            return
        }
        val resolvedFileName = FormatUtils.buildCleanFileName(newFileName, material.fileName)
        viewModelScope.launch {
            _isUploading.value = true
            val result = materialRepository.updateOwnStaffMaterial(
                materialId = material.id,
                title = cleanTitle,
                description = newDescription,
                category = newCategory,
                driveFileId = material.driveFileId,
                fileName = resolvedFileName,
                fileSizeBytes = material.fileSizeBytes,
            )
            _isUploading.value = false
            result.onSuccess {
                staffAdminRepository.appendAuditLog(
                    actorRole = user.parsedRole,
                    action = "STAFF_RESUBMIT_MATERIAL",
                    targetType = "material",
                    targetId = material.id,
                    summary = "Updated '${cleanTitle}' (file: $resolvedFileName) for approval",
                )
                _statusMessage.value = "Document renamed & queued for Super Admin approval."
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Failed to update submission."
            }
        }
    }

    fun resetStudentGmailVerification() {
        if (_studentGmailVerificationState.value != StaffGmailVerificationState.Idle) {
            _studentGmailVerificationState.value = StaffGmailVerificationState.Idle
        }
    }

    fun verifyStudentCandidateGmail(rawEmail: String) {
        viewModelScope.launch {
            _studentGmailVerificationState.value = StaffGmailVerificationState.Verifying
            when (val validation = GmailVerifier.validateGmail(rawEmail)) {
                is GmailValidationResult.Invalid -> {
                    _studentGmailVerificationState.value =
                        StaffGmailVerificationState.Invalid(validation.reason)
                    return@launch
                }
                is GmailValidationResult.Valid -> {
                    val normalized = validation.normalizedEmail
                    if (!GmailVerifier.isGmailDomainReachable()) {
                        _studentGmailVerificationState.value = StaffGmailVerificationState.Invalid(
                            "Unable to verify Gmail servers right now. Check your connection and try again."
                        )
                        return@launch
                    }
                    _studentGmailVerificationState.value =
                        StaffGmailVerificationState.VerifiedNewGmail(normalized)
                }
            }
        }
    }

    fun grantVerifiedStudentAccess(
        staffUser: UserProfile,
        displayName: String,
        rawEmail: String,
        branchIds: List<String>,
        canAccessAllBranches: Boolean,
    ) {
        val normalizedInput = when (val validation = GmailVerifier.validateGmail(rawEmail)) {
            is GmailValidationResult.Invalid -> {
                _studentGmailVerificationState.value = StaffGmailVerificationState.Invalid(validation.reason)
                _statusMessage.value = validation.reason
                return
            }
            is GmailValidationResult.Valid -> validation.normalizedEmail
        }
        val currentVerification = _studentGmailVerificationState.value
        val verifiedEmail = when (currentVerification) {
            is StaffGmailVerificationState.VerifiedNewGmail -> currentVerification.normalizedEmail
            is StaffGmailVerificationState.VerifiedExistingStudent -> currentVerification.normalizedEmail
            else -> null
        }
        if (verifiedEmail != normalizedInput) {
            _statusMessage.value = "Tap 'Verify Gmail' first before granting Student access."
            return
        }

        val isSuperAdmin = staffUser.parsedRole == UserRole.SUPER_ADMIN
        if (!canAccessAllBranches && branchIds.isEmpty()) {
            _statusMessage.value = "Select at least 1 branch, or enable All Branches."
            return
        }
        if (!isSuperAdmin && !RoleGuard.canStaffGrantStudentBranchScope(assignment.value, branchIds, canAccessAllBranches)) {
            _statusMessage.value = "You can only grant access to your assigned branch(es)."
            return
        }

        viewModelScope.launch {
            _isUploading.value = true
            val result = staffAdminRepository.approveVerifiedGmailStudentInvite(
                normalizedGmail = normalizedInput,
                displayName = displayName,
                branchIds = if (canAccessAllBranches) emptyList() else branchIds,
                canAccessAllBranches = canAccessAllBranches,
                invitedByRole = staffUser.parsedRole,
                invitedByEmail = staffUser.email,
            )
            _isUploading.value = false
            result.onSuccess {
                staffAdminRepository.appendAuditLog(
                    actorRole = staffUser.parsedRole,
                    action = "STAFF_APPROVE_STUDENT_INVITE",
                    targetType = "studentInvite",
                    targetId = normalizedInput,
                    summary = "Verified Gmail and approved Student access for $normalizedInput (allBranches=$canAccessAllBranches, branches=${branchIds.joinToString()})",
                )
                _studentGmailVerificationState.value = StaffGmailVerificationState.Idle
                _statusMessage.value = "Verified Gmail & approved Student access for $normalizedInput."
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Unable to approve Student access."
            }
        }
    }

    fun revokeStudentInvite(staffUser: UserProfile, email: String) {
        viewModelScope.launch {
            _isUploading.value = true
            val result = staffAdminRepository.revokeStudentInvite(email)
            _isUploading.value = false
            result.onSuccess {
                staffAdminRepository.appendAuditLog(
                    actorRole = staffUser.parsedRole,
                    action = "STAFF_REVOKE_STUDENT_INVITE",
                    targetType = "studentInvite",
                    targetId = email.trim().lowercase(),
                    summary = "Revoked approved Student invite for ${email.trim().lowercase()}",
                )
                _statusMessage.value = "Student invite revoked."
            }.onFailure { err ->
                _statusMessage.value = err.message ?: "Unable to revoke Student invite."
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
