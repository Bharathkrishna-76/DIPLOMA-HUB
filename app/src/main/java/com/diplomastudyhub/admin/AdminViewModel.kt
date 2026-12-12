package com.diplomastudyhub.admin

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diplomastudyhub.core.model.AppConfig
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.AuditLogEntry
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.NotificationType
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StaffInvite
import com.diplomastudyhub.core.model.StaffInviteStatus
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StateType
import com.diplomastudyhub.core.model.StudentInvite
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.util.CatalogSyncResolver
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.data.remote.AdminDriveStatusResponse
import com.diplomastudyhub.data.remote.BackendNetworkClient
import com.diplomastudyhub.data.remote.CreateStaffRequest
import com.diplomastudyhub.data.remote.NotificationDispatchRequest
import com.diplomastudyhub.data.repository.AcademicCatalogRepository
import com.diplomastudyhub.data.repository.MaterialRepository
import com.diplomastudyhub.data.repository.StaffAdminRepository
import com.diplomastudyhub.data.repository.UserRepository
import com.diplomastudyhub.security.GmailValidationResult
import com.diplomastudyhub.security.GmailVerifier
import com.diplomastudyhub.security.unwrapFirestoreErrorOrThrowCancellation
import com.diplomastudyhub.updater.GitHubReleaseUpdater
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminOverviewStats(
    val totalStudents: Int = 0,
    val activeStudents: Int = 0,
    val totalStaff: Int = 0,
    val activeStaff: Int = 0,
    val pendingStaffInvites: Int = 0,
    val pendingStudentInvites: Int = 0,
    val totalColleges: Int = 0,
    val totalBranches: Int = 0,
    val totalMaterials: Int = 0,
    val pendingUploads: Int = 0,
    val publishedMaterials: Int = 0,
    val recentMaterials: List<StudyMaterial> = emptyList(),
)

sealed interface StaffGmailVerificationState {
    data object Idle : StaffGmailVerificationState
    data object Verifying : StaffGmailVerificationState
    data class VerifiedExistingStudent(
        val normalizedEmail: String,
        val user: UserProfile,
    ) : StaffGmailVerificationState
    data class VerifiedNewGmail(
        val normalizedEmail: String,
    ) : StaffGmailVerificationState
    data class AlreadyAuthorized(
        val normalizedEmail: String,
        val roleLabel: String,
    ) : StaffGmailVerificationState
    data class Invalid(
        val reason: String,
    ) : StaffGmailVerificationState
}

@OptIn(ExperimentalCoroutinesApi::class)
class AdminViewModel(
    private val userRepository: UserRepository,
    private val catalogRepository: AcademicCatalogRepository,
    private val materialRepository: MaterialRepository,
    private val staffAdminRepository: StaffAdminRepository,
    private val backendClient: BackendNetworkClient,
    private val onBackendUrlUpdated: (String) -> Unit,
) : ViewModel() {

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _message = MutableStateFlow<String?>(null)
    val message: StateFlow<String?> = _message.asStateFlow()

    private val _isMessageError = MutableStateFlow(false)
    val isMessageError: StateFlow<Boolean> = _isMessageError.asStateFlow()

    private val _driveStatus = MutableStateFlow<AdminDriveStatusResponse?>(null)
    val driveStatus: StateFlow<AdminDriveStatusResponse?> = _driveStatus.asStateFlow()

    private val retryTrigger = MutableStateFlow(0)

    init {
        // Lightweight config & storage status check only — NEVER auto-seeds or restores branches/subjects.
        viewModelScope.launch {
            runCatching {
                val configPair = staffAdminRepository.ensureAutoAppConfig().getOrNull()
                if (configPair != null) {
                    onBackendUrlUpdated(configPair.first.backendBaseUrl.trim())
                }
                val storageStatus = backendClient.fetchAdminDriveStatus().getOrNull()
                if (storageStatus != null) {
                    _driveStatus.value = storageStatus
                }
            }
        }
    }

    fun refreshCatalog() {
        retryTrigger.value = retryTrigger.value + 1
    }

    fun switchToBuiltInCloudAuto() {
        runAction("Switched to Built-in Cloud Storage (Zero Setup).") {
            val current = appConfig.value
            staffAdminRepository.saveAppConfig(
                maintenanceMode = current.maintenanceMode,
                minAppVersionCode = current.minAppVersionCode,
                maxUploadSizeMb = current.maxUploadSizeMb,
                backendBaseUrl = "",
                announcementsEnabled = current.announcementsEnabled,
                adminDriveEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                driveConnected = true,
                driveRootFolderName = com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER,
                githubRepo = current.githubRepo,
                shareInviteEnabled = current.shareInviteEnabled,
                webDownloadEnabled = current.webDownloadEnabled,
                allowNewUserSignup = current.allowNewUserSignup,
            ).getOrThrow()
            onBackendUrlUpdated("")
            val status = backendClient.fetchAdminDriveStatus().getOrNull()
            if (status != null) _driveStatus.value = status
            "Built-in Cloud Storage is now active for all Staff & Students — zero external setup needed."
        }
    }

    private val _gmailVerificationState =
        MutableStateFlow<StaffGmailVerificationState>(StaffGmailVerificationState.Idle)
    val gmailVerificationState: StateFlow<StaffGmailVerificationState> =
        _gmailVerificationState.asStateFlow()

    private val _studentGmailVerificationState =
        MutableStateFlow<StaffGmailVerificationState>(StaffGmailVerificationState.Idle)
    val studentGmailVerificationState: StateFlow<StaffGmailVerificationState> =
        _studentGmailVerificationState.asStateFlow()

    val users: StateFlow<List<UserProfile>> = retryTrigger
        .flatMapLatest {
            userRepository.observeAllUsers()
                .catch { e -> Log.w(TAG, "Users err: ${e.unwrapFirestoreErrorOrThrowCancellation().message}"); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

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

    private val rawMaterials: StateFlow<List<StudyMaterial>> = retryTrigger
        .flatMapLatest {
            materialRepository.observeAllMaterialsForAdmin()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val materials: StateFlow<List<StudyMaterial>> = combine(
        rawMaterials, branches, subjects
    ) { mats, currentBranches, currentSubjects ->
        CatalogSyncResolver.applyLiveCatalogNames(mats, currentBranches, currentSubjects)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val staffAssignments: StateFlow<List<StaffAssignment>> = retryTrigger
        .flatMapLatest {
            staffAdminRepository.observeAllStaffAssignments()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val staffInvites: StateFlow<List<StaffInvite>> = retryTrigger
        .flatMapLatest {
            staffAdminRepository.observeAllStaffInvites()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val studentInvites: StateFlow<List<StudentInvite>> = retryTrigger
        .flatMapLatest {
            staffAdminRepository.observeAllStudentInvites()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notifications: StateFlow<List<AppNotification>> = retryTrigger
        .flatMapLatest {
            staffAdminRepository.observeActiveNotifications()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntry>> = retryTrigger
        .flatMapLatest {
            staffAdminRepository.observeAuditLogs()
                .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val appConfig: StateFlow<AppConfig> = staffAdminRepository.observeAppConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppConfig())

    val overviewStats: StateFlow<AdminOverviewStats> = combine(
        users, colleges, branches, materials, staffInvites
    ) { allUsers, allColleges, allBranches, allMaterials, allInvites ->
        val students = allUsers.filter { it.parsedRole == UserRole.STUDENT }
        val staff = allUsers.filter { it.parsedRole == UserRole.STAFF }
        val approvedStaffInvites = allInvites.count { it.parsedStatus == StaffInviteStatus.APPROVED }
        AdminOverviewStats(
            totalStudents = students.size,
            activeStudents = students.count { it.active },
            totalStaff = staff.size + approvedStaffInvites,
            activeStaff = staff.count { it.active },
            pendingStaffInvites = approvedStaffInvites,
            totalColleges = allColleges.size,
            totalBranches = allBranches.size,
            totalMaterials = allMaterials.size,
            pendingUploads = allMaterials.count { it.parsedStatus == MaterialStatus.PENDING },
            publishedMaterials = allMaterials.count { it.parsedStatus == MaterialStatus.PUBLISHED },
            recentMaterials = allMaterials.take(5),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AdminOverviewStats())

    val analyticsSnapshot: StateFlow<AdminAnalyticsSnapshot> = combine(
        users, branches, materials, staffAssignments, staffInvites
    ) { allUsers, allBranches, allMaterials, allAssignments, allInvites ->
        val nowMs = System.currentTimeMillis()
        val oneDayMs = 24L * 60L * 60L * 1000L
        val sevenDaysMs = 7L * oneDayMs

        val students = allUsers.filter { it.parsedRole == UserRole.STUDENT }
        val staffUsers = allUsers.filter { it.parsedRole == UserRole.STAFF }
        val branchNameMap = allBranches.associateBy({ it.id }, { "${it.shortCode} — ${it.name}" })

        val activeToday = students.count { stu ->
            val ts = stu.lastActiveAt?.toDate()?.time ?: stu.updatedAt?.toDate()?.time ?: 0L
            ts > 0L && (nowMs - ts) <= oneDayMs
        }
        val active7d = students.count { stu ->
            val ts = stu.lastActiveAt?.toDate()?.time ?: stu.updatedAt?.toDate()?.time ?: 0L
            ts > 0L && (nowMs - ts) <= sevenDaysMs
        }
        val totalActiveMin = students.sumOf { it.totalActiveMinutes.coerceAtLeast(0L) }
        val totalReadMin = students.sumOf { it.totalReadingMinutes.coerceAtLeast(0L) }
        val totalDocsRead = students.sumOf { it.documentsReadCount.coerceAtLeast(0L) }
        val avgRead = if (students.isNotEmpty()) totalReadMin.toDouble() / students.size.toDouble() else 0.0

        val studentsByBranch = students
            .groupBy { it.branchId.ifBlank { "unassigned" } }
            .map { (branchId, list) ->
                val label = if (branchId == "unassigned") {
                    "Unassigned"
                } else {
                    branchNameMap[branchId] ?: branchId.uppercase()
                }
                DistributionCount(key = branchId, label = label, count = list.size)
            }
            .sortedByDescending { it.count }

        val studentsBySemester = students
            .groupBy { it.semester.coerceIn(1, 8) }
            .map { (sem, list) ->
                DistributionCount(key = "sem_$sem", label = "Semester $sem", count = list.size)
            }
            .sortedBy { it.key }

        val materialsByFormat = allMaterials
            .groupBy { it.documentFormat }
            .map { (fmt, list) ->
                DistributionCount(key = fmt.name, label = fmt.displayLabel, count = list.size)
            }
            .sortedByDescending { it.count }

        val topMaterials = allMaterials
            .filter { it.parsedStatus == MaterialStatus.PUBLISHED }
            .sortedByDescending { it.viewCount }
            .take(5)

        val assignmentMap = allAssignments.associateBy { it.staffUid }
        val approvedInvites = allInvites.filter { it.parsedStatus == StaffInviteStatus.APPROVED }
        val anyBranchCount = staffUsers.count { assignmentMap[it.uid]?.canUploadAnyBranch == true } +
            approvedInvites.count { it.canUploadAnyBranch }
        val totalStaffCount = staffUsers.size + approvedInvites.size

        AdminAnalyticsSnapshot(
            totalStudents = students.size,
            activeStudents = students.count { it.active },
            disabledStudents = students.count { !it.active },
            onboardedStudents = students.count { it.onboardingCompleted },
            activeTodayStudents = activeToday,
            activeLast7DaysStudents = active7d,
            totalActiveMinutes = totalActiveMin,
            totalReadingMinutes = totalReadMin,
            totalDocumentsRead = totalDocsRead,
            avgReadingMinutesPerStudent = avgRead,
            totalMaterialViews = allMaterials.sumOf { it.viewCount.coerceAtLeast(0L) },
            totalMaterials = allMaterials.size,
            publishedMaterials = allMaterials.count { it.parsedStatus == MaterialStatus.PUBLISHED },
            pendingMaterials = allMaterials.count { it.parsedStatus == MaterialStatus.PENDING },
            rejectedMaterials = allMaterials.count { it.parsedStatus == MaterialStatus.REJECTED },
            totalStaff = totalStaffCount,
            anyBranchStaffCount = anyBranchCount,
            branchRestrictedStaffCount = (totalStaffCount - anyBranchCount).coerceAtLeast(0),
            studentsByBranch = studentsByBranch,
            studentsBySemester = studentsBySemester,
            materialsByFormat = materialsByFormat,
            topReadMaterials = topMaterials,
            students = students,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AdminAnalyticsSnapshot())

    fun notifyReportStatus(statusText: String, isError: Boolean = false) {
        _isMessageError.value = isError
        _message.value = statusText
    }

    fun toggleUserActive(user: UserProfile) {
        val next = !user.active
        runAction(if (next) "Account reactivated." else "Account disabled.") {
            userRepository.setUserActiveStatus(user.uid, next).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = if (next) "REACTIVATE_USER" else "DISABLE_USER",
                targetType = "user",
                targetId = user.uid,
                summary = "${if (next) "Reactivated" else "Suspended"} ${user.email} (${user.role})",
            )
            null
        }
    }

    fun resetGmailVerification() {
        if (_gmailVerificationState.value != StaffGmailVerificationState.Idle) {
            _gmailVerificationState.value = StaffGmailVerificationState.Idle
        }
    }

    fun verifyStaffCandidateGmail(rawEmail: String) {
        viewModelScope.launch {
            _gmailVerificationState.value = StaffGmailVerificationState.Verifying
            when (val validation = GmailVerifier.validateGmail(rawEmail)) {
                is GmailValidationResult.Invalid -> {
                    _gmailVerificationState.value =
                        StaffGmailVerificationState.Invalid(validation.reason)
                    return@launch
                }
                is GmailValidationResult.Valid -> {
                    val normalized = validation.normalizedEmail
                    if (!GmailVerifier.isGmailDomainReachable()) {
                        _gmailVerificationState.value = StaffGmailVerificationState.Invalid(
                            "Unable to verify Gmail servers right now. Check your connection and try again."
                        )
                        return@launch
                    }
                    val matchedUser = users.value.firstOrNull {
                        GmailVerifier.normalize(it.email) == normalized
                    }
                    if (matchedUser != null) {
                        when (matchedUser.parsedRole) {
                            UserRole.SUPER_ADMIN -> {
                                _gmailVerificationState.value = StaffGmailVerificationState.AlreadyAuthorized(
                                    normalizedEmail = normalized,
                                    roleLabel = "Super Admin",
                                )
                            }
                            UserRole.STAFF -> {
                                _gmailVerificationState.value = StaffGmailVerificationState.AlreadyAuthorized(
                                    normalizedEmail = normalized,
                                    roleLabel = "Staff",
                                )
                            }
                            UserRole.STUDENT -> {
                                _gmailVerificationState.value = StaffGmailVerificationState.VerifiedExistingStudent(
                                    normalizedEmail = normalized,
                                    user = matchedUser,
                                )
                            }
                        }
                        return@launch
                    }

                    val existingInvite = staffInvites.value.firstOrNull {
                        GmailVerifier.normalize(it.email) == normalized &&
                            it.parsedStatus == StaffInviteStatus.APPROVED
                    }
                    if (existingInvite != null) {
                        _gmailVerificationState.value = StaffGmailVerificationState.AlreadyAuthorized(
                            normalizedEmail = normalized,
                            roleLabel = "Approved Staff Invite",
                        )
                        return@launch
                    }

                    _gmailVerificationState.value =
                        StaffGmailVerificationState.VerifiedNewGmail(normalized)
                }
            }
        }
    }

    fun grantVerifiedStaffAccess(
        displayName: String,
        rawEmail: String,
        branchIds: List<String>,
        canUploadAnyBranch: Boolean = false,
        canPublishDirectly: Boolean = false,
    ) {
        val currentVerification = _gmailVerificationState.value
        val normalizedInput = when (val validation = GmailVerifier.validateGmail(rawEmail)) {
            is GmailValidationResult.Invalid -> {
                _gmailVerificationState.value = StaffGmailVerificationState.Invalid(validation.reason)
                _isMessageError.value = true
                _message.value = validation.reason
                return
            }
            is GmailValidationResult.Valid -> validation.normalizedEmail
        }

        if (!canUploadAnyBranch && branchIds.isEmpty()) {
            _isMessageError.value = true
            _message.value = "Select at least 1 assigned branch, or enable 'Allow Upload to Any Branch'."
            return
        }

        when (currentVerification) {
            is StaffGmailVerificationState.VerifiedExistingStudent -> {
                if (currentVerification.normalizedEmail != normalizedInput) {
                    _isMessageError.value = true
                    _message.value = "Gmail changed. Verify the Gmail address again before granting Staff access."
                    return
                }
                val targetUser = currentVerification.user
                val resolvedName = displayName.trim().ifBlank { targetUser.displayName }
                runAction("Verified Gmail and granted Staff access.") {
                    userRepository.updateUserRole(targetUser.uid, UserRole.STAFF).getOrThrow()
                    staffAdminRepository.saveStaffAssignment(
                        staffUid = targetUser.uid,
                        staffName = resolvedName,
                        staffEmail = normalizedInput,
                        stateIds = emptyList(),
                        boardIds = emptyList(),
                        collegeIds = emptyList(),
                        branchIds = branchIds,
                        canUploadAnyBranch = canUploadAnyBranch,
                        canPublishDirectly = canPublishDirectly,
                    ).getOrThrow()
                    staffAdminRepository.appendAuditLog(
                        actorRole = UserRole.SUPER_ADMIN,
                        action = "GRANT_VERIFIED_STAFF_ACCESS",
                        targetType = "user",
                        targetId = targetUser.uid,
                        summary = "Verified Gmail and granted STAFF access to $normalizedInput (anyBranch=$canUploadAnyBranch, directPublish=$canPublishDirectly, branches=${branchIds.joinToString()})",
                    )
                    _gmailVerificationState.value = StaffGmailVerificationState.Idle
                    "Staff access granted to verified account $normalizedInput."
                }
            }

            is StaffGmailVerificationState.VerifiedNewGmail -> {
                if (currentVerification.normalizedEmail != normalizedInput) {
                    _isMessageError.value = true
                    _message.value = "Gmail changed. Verify the Gmail address again before granting Staff access."
                    return
                }
                val resolvedName = displayName.trim().ifBlank { normalizedInput.substringBefore("@") }
                runAction("Verified Gmail approved for Staff access.") {
                    staffAdminRepository.approveVerifiedGmailStaffInvite(
                        normalizedGmail = normalizedInput,
                        displayName = resolvedName,
                        branchIds = branchIds,
                        canUploadAnyBranch = canUploadAnyBranch,
                        canPublishDirectly = canPublishDirectly,
                    ).getOrThrow()
                    staffAdminRepository.appendAuditLog(
                        actorRole = UserRole.SUPER_ADMIN,
                        action = "APPROVE_STAFF_GMAIL_INVITE",
                        targetType = "staffInvite",
                        targetId = normalizedInput.replace(Regex("[^a-zA-Z0-9_\\-]"), "_"),
                        summary = "Verified and pre-approved Gmail $normalizedInput for STAFF role (anyBranch=$canUploadAnyBranch, directPublish=$canPublishDirectly)",
                    )
                    _gmailVerificationState.value = StaffGmailVerificationState.Idle
                    "Approved $normalizedInput. Staff portal unlocks automatically on Google Sign-In."
                }
            }

            else -> {
                _isMessageError.value = true
                _message.value = "Verify the candidate's Gmail address before granting Staff access."
            }
        }
    }

    // ==================== ADD VERIFIED STUDENT (ADMIN) ====================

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
                    val matchedUser = users.value.firstOrNull {
                        GmailVerifier.normalize(it.email) == normalized
                    }
                    if (matchedUser != null) {
                        when (matchedUser.parsedRole) {
                            UserRole.SUPER_ADMIN -> {
                                _studentGmailVerificationState.value = StaffGmailVerificationState.AlreadyAuthorized(
                                    normalizedEmail = normalized,
                                    roleLabel = "Super Admin",
                                )
                            }
                            UserRole.STAFF -> {
                                _studentGmailVerificationState.value = StaffGmailVerificationState.AlreadyAuthorized(
                                    normalizedEmail = normalized,
                                    roleLabel = "Staff",
                                )
                            }
                            UserRole.STUDENT -> {
                                _studentGmailVerificationState.value = StaffGmailVerificationState.VerifiedExistingStudent(
                                    normalizedEmail = normalized,
                                    user = matchedUser,
                                )
                            }
                        }
                        return@launch
                    }
                    _studentGmailVerificationState.value =
                        StaffGmailVerificationState.VerifiedNewGmail(normalized)
                }
            }
        }
    }

    fun grantVerifiedStudentAccess(
        adminEmail: String,
        displayName: String,
        rawEmail: String,
        branchIds: List<String>,
        canAccessAllBranches: Boolean,
    ) {
        val currentVerification = _studentGmailVerificationState.value
        val normalizedInput = when (val validation = GmailVerifier.validateGmail(rawEmail)) {
            is GmailValidationResult.Invalid -> {
                _studentGmailVerificationState.value = StaffGmailVerificationState.Invalid(validation.reason)
                _isMessageError.value = true
                _message.value = validation.reason
                return
            }
            is GmailValidationResult.Valid -> validation.normalizedEmail
        }

        if (!canAccessAllBranches && branchIds.isEmpty()) {
            _isMessageError.value = true
            _message.value = "Select at least 1 branch, or enable 'Allow Access to All Branches'."
            return
        }

        when (currentVerification) {
            is StaffGmailVerificationState.VerifiedExistingStudent -> {
                if (currentVerification.normalizedEmail != normalizedInput) {
                    _isMessageError.value = true
                    _message.value = "Gmail changed. Verify the Gmail address again before updating Student access."
                    return
                }
                val targetUser = currentVerification.user
                runAction("Updated verified Student branch access.") {
                    userRepository.updateStudentBranchAccess(
                        targetUid = targetUser.uid,
                        allowedBranchIds = if (canAccessAllBranches) emptyList() else branchIds,
                        canAccessAllBranches = canAccessAllBranches,
                        primaryBranchId = targetUser.branchId,
                    ).getOrThrow()
                    staffAdminRepository.appendAuditLog(
                        actorRole = UserRole.SUPER_ADMIN,
                        action = "UPDATE_STUDENT_BRANCH_ACCESS",
                        targetType = "user",
                        targetId = targetUser.uid,
                        summary = "Updated Student access for $normalizedInput (allBranches=$canAccessAllBranches, branches=${branchIds.joinToString()})",
                    )
                    _studentGmailVerificationState.value = StaffGmailVerificationState.Idle
                    "Updated Student access for $normalizedInput."
                }
            }

            is StaffGmailVerificationState.VerifiedNewGmail -> {
                if (currentVerification.normalizedEmail != normalizedInput) {
                    _isMessageError.value = true
                    _message.value = "Gmail changed. Verify the Gmail address again before approving Student access."
                    return
                }
                val resolvedName = displayName.trim().ifBlank { normalizedInput.substringBefore("@") }
                runAction("Verified Student Gmail approved.") {
                    staffAdminRepository.approveVerifiedGmailStudentInvite(
                        normalizedGmail = normalizedInput,
                        displayName = resolvedName,
                        branchIds = if (canAccessAllBranches) emptyList() else branchIds,
                        canAccessAllBranches = canAccessAllBranches,
                        invitedByRole = UserRole.SUPER_ADMIN,
                        invitedByEmail = adminEmail,
                    ).getOrThrow()
                    staffAdminRepository.appendAuditLog(
                        actorRole = UserRole.SUPER_ADMIN,
                        action = "APPROVE_STUDENT_GMAIL_INVITE",
                        targetType = "studentInvite",
                        targetId = normalizedInput.replace(Regex("[^a-zA-Z0-9_\\-]"), "_"),
                        summary = "Approved Student Gmail $normalizedInput (allBranches=$canAccessAllBranches, branches=${branchIds.joinToString()})",
                    )
                    _studentGmailVerificationState.value = StaffGmailVerificationState.Idle
                    "Approved $normalizedInput. Student can sign in with Google to access assigned branch(es)."
                }
            }

            else -> {
                _isMessageError.value = true
                _message.value = "Verify the Student's Gmail address before granting access."
            }
        }
    }

    fun revokeStudentInvite(normalizedGmail: String) {
        val clean = GmailVerifier.normalize(normalizedGmail)
        runAction("Student invite revoked.") {
            staffAdminRepository.revokeStudentInvite(clean).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "REVOKE_STUDENT_INVITE",
                targetType = "studentInvite",
                targetId = clean.replace(Regex("[^a-zA-Z0-9_\\-]"), "_"),
                summary = "Revoked Student invite for $clean",
            )
            null
        }
    }

    fun revokeStaffInvite(normalizedGmail: String) {
        val clean = GmailVerifier.normalize(normalizedGmail)
        runAction("Staff invite revoked.") {
            staffAdminRepository.revokeStaffInvite(clean).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "REVOKE_STAFF_INVITE",
                targetType = "staffInvite",
                targetId = clean.replace(Regex("[^a-zA-Z0-9_\\-]"), "_"),
                summary = "Revoked pending Staff invite for $clean",
            )
            null
        }
    }

    fun updateStaffInviteBranches(
        normalizedGmail: String,
        branchIds: List<String>,
        canUploadAnyBranch: Boolean = false,
        canPublishDirectly: Boolean = false,
    ) {
        if (!canUploadAnyBranch && branchIds.isEmpty()) {
            _isMessageError.value = true
            _message.value = "Select at least 1 assigned branch, or enable 'Allow Upload to Any Branch'."
            return
        }
        val clean = GmailVerifier.normalize(normalizedGmail)
        runAction("Updated invited staff permissions.") {
            staffAdminRepository.updateStaffInviteBranches(
                normalizedGmail = clean,
                branchIds = branchIds,
                canUploadAnyBranch = canUploadAnyBranch,
                canPublishDirectly = canPublishDirectly,
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "UPDATE_STAFF_INVITE_SCOPE",
                targetType = "staffInvite",
                targetId = clean.replace(Regex("[^a-zA-Z0-9_\\-]"), "_"),
                summary = "Updated branches=${branchIds.joinToString()} anyBranch=$canUploadAnyBranch directPublish=$canPublishDirectly for invited staff $clean",
            )
            null
        }
    }

    fun demoteStaffToStudent(user: UserProfile) {
        runAction("Revoked Staff access for ${user.displayName}.") {
            userRepository.updateUserRole(user.uid, UserRole.STUDENT).getOrThrow()
            val existing = staffAssignments.value.firstOrNull { it.staffUid == user.uid }
            if (existing != null) {
                staffAdminRepository.saveStaffAssignment(
                    staffUid = user.uid,
                    staffName = user.displayName,
                    staffEmail = user.email,
                    stateIds = existing.stateIds,
                    boardIds = existing.boardIds,
                    collegeIds = existing.collegeIds,
                    branchIds = existing.branchIds,
                    canUploadAnyBranch = false,
                    canPublishDirectly = false,
                    canEditOwnPending = existing.canEditOwnPending,
                    canReplaceOwn = existing.canReplaceOwn,
                    active = false,
                ).getOrThrow()
            }
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "REVOKE_STAFF_ACCESS",
                targetType = "user",
                targetId = user.uid,
                summary = "Revoked STAFF role for ${user.email} (reverted to STUDENT)",
            )
            null
        }
    }

    fun promoteToStaff(user: UserProfile, branchIds: List<String>) {
        val validation = GmailVerifier.validateGmail(user.email)
        if (validation is GmailValidationResult.Invalid) {
            _message.value = "Only verified Gmail accounts can be granted Staff access. ${validation.reason}"
            return
        }
        val normalizedGmail = (validation as GmailValidationResult.Valid).normalizedEmail
        runAction("Promoted ${user.displayName} to STAFF.") {
            userRepository.updateUserRole(user.uid, UserRole.STAFF).getOrThrow()
            staffAdminRepository.saveStaffAssignment(
                staffUid = user.uid,
                staffName = user.displayName,
                staffEmail = normalizedGmail,
                stateIds = emptyList(),
                boardIds = emptyList(),
                collegeIds = emptyList(),
                branchIds = branchIds,
                canPublishDirectly = false,
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "PROMOTE_TO_STAFF",
                targetType = "user",
                targetId = user.uid,
                summary = "Verified Gmail and assigned STAFF role to $normalizedGmail for branches: ${branchIds.joinToString()}",
            )
            null
        }
    }

    fun createStaffAccountViaBackend(
        displayName: String,
        email: String,
        stateIds: List<String>,
        boardIds: List<String>,
        collegeIds: List<String>,
        branchIds: List<String>,
    ) {
        if (displayName.isBlank() || !email.contains("@")) {
            _message.value = "Enter a valid Staff name and email address."
            return
        }
        runAction("Staff invitation dispatched via Firebase Admin SDK.") {
            val resp = backendClient.createStaffViaBackend(
                CreateStaffRequest(
                    displayName = displayName.trim(),
                    email = email.trim(),
                    stateIds = stateIds,
                    boardIds = boardIds,
                    collegeIds = collegeIds,
                    branchIds = branchIds,
                )
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "CREATE_STAFF_ACCOUNT",
                targetType = "user",
                targetId = resp.uid.ifBlank { "pending_invite" },
                summary = "Created Staff account for ${email.trim()} via trusted backend Admin SDK",
            )
            resp.message.ifBlank { "Staff account provisioned for ${resp.email}." }
        }
    }

    fun saveStaffScope(
        staffUser: UserProfile,
        branchIds: List<String>,
        stateIds: List<String>,
        boardIds: List<String>,
        collegeIds: List<String>,
        canUploadAnyBranch: Boolean,
        canPublishDirectly: Boolean,
        canEditOwnPending: Boolean,
        canReplaceOwn: Boolean,
        active: Boolean,
    ) {
        if (active && !canUploadAnyBranch && branchIds.isEmpty()) {
            _isMessageError.value = true
            _message.value = "Assign at least 1 branch for ${staffUser.displayName}, or enable 'Allow Upload to Any Branch'."
            return
        }
        runAction("Updated staff permissions.") {
            staffAdminRepository.saveStaffAssignment(
                staffUid = staffUser.uid,
                staffName = staffUser.displayName,
                staffEmail = staffUser.email,
                stateIds = stateIds,
                boardIds = boardIds,
                collegeIds = collegeIds,
                branchIds = branchIds,
                canUploadAnyBranch = canUploadAnyBranch,
                canPublishDirectly = canPublishDirectly,
                canEditOwnPending = canEditOwnPending,
                canReplaceOwn = canReplaceOwn,
                active = active,
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "UPDATE_STAFF_PERMISSIONS",
                targetType = "staffAssignment",
                targetId = staffUser.uid,
                summary = "Updated branches=${branchIds.joinToString()} anyBranch=$canUploadAnyBranch directPublish=$canPublishDirectly active=$active for ${staffUser.email}",
            )
            null
        }
    }

    fun addState(name: String, code: String, type: StateType) =
        runAction("State added.") {
            val id = catalogRepository.addState(name, code, type).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_STATE", "state", id, "Added $name ($code)")
            null
        }

    fun addBoard(name: String, shortCode: String, stateId: String, website: String) =
        runAction("Education Board added.") {
            val id = catalogRepository.addBoard(name, shortCode, stateId, website).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_BOARD", "board", id, "Added board $shortCode")
            null
        }

    fun addCollege(name: String, code: String, stateId: String, boardId: String, city: String) =
        runAction("Institution added.") {
            val id = catalogRepository.addCollege(name, code, stateId, boardId, city).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_COLLEGE", "college", id, "Added institution $name")
            null
        }

    fun deleteCollege(college: CollegeEntity) =
        runAction("Institution removed.") {
            catalogRepository.deleteCatalogItem("colleges", college.id).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "DELETE_COLLEGE", "college", college.id, "Removed institution ${college.name}")
            null
        }

    fun deleteAllColleges() =
        runAction("All institutions removed.") {
            val count = catalogRepository.deleteAllColleges().getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "DELETE_ALL_COLLEGES", "college", "all", "Removed $count institution records")
            "Removed $count institution(s)."
        }

    fun addCategory(name: String, description: String = "") =
        runAction("Category added.") {
            val id = catalogRepository.addCategory(name, description).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_CATEGORY", "category", id, "Added category $name")
            null
        }

    fun deleteCategory(category: CategoryEntity) =
        runAction("Category removed.") {
            catalogRepository.deleteCatalogItem("categories", category.id).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "DELETE_CATEGORY", "category", category.id, "Removed category ${category.name}")
            null
        }

    fun addBranch(name: String, shortCode: String, description: String, semesters: Int) =
        runAction("Standard branch added and synced.") {
            val id = catalogRepository.addBranch(name, shortCode, description, semesters).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_BRANCH", "branch", id, "Added branch $name ($shortCode)")
            null
        }

    fun updateBranch(branchId: String, name: String, shortCode: String, description: String, semesters: Int) =
        runAction("Branch updated & synced to Staff and Students.") {
            val syncedDocs = catalogRepository.updateBranch(branchId, name, shortCode, description, semesters).getOrThrow()
            staffAdminRepository.appendAuditLog(
                UserRole.SUPER_ADMIN,
                "UPDATE_BRANCH",
                "branch",
                branchId,
                "Updated branch $name ($shortCode, $semesters sems) and synced $syncedDocs material(s)",
            )
            if (syncedDocs > 0) "Updated branch '$name' and synced $syncedDocs document(s)." else "Updated branch '$name' for all Staff and Students."
        }

    fun deleteBranch(branch: BranchEntity) =
        runAction("Branch removed.") {
            catalogRepository.deleteCatalogItem("branches", branch.id).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "DELETE_BRANCH", "branch", branch.id, "Removed branch ${branch.name}")
            null
        }

    fun addSemester(number: Int, label: String) =
        runAction("Semester configured.") {
            val id = catalogRepository.addSemester(number, label).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_SEMESTER", "semester", id, "Configured $label")
            null
        }

    fun deleteSemester(semester: SemesterEntity) =
        runAction("Semester removed.") {
            catalogRepository.deleteCatalogItem("semesters", semester.id).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "DELETE_SEMESTER", "semester", semester.id, "Removed ${semester.label}")
            null
        }

    fun addSubject(name: String, code: String, branchId: String, semester: Int, boardId: String) =
        runAction("Subject added and synced.") {
            val id = catalogRepository.addSubject(name, code, branchId, semester, boardId).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_SUBJECT", "subject", id, "Added subject $code $name")
            null
        }

    fun updateSubject(subjectId: String, name: String, code: String, branchId: String, semester: Int, boardId: String) =
        runAction("Subject updated & synced to Staff and Students.") {
            val resolvedBranchName = branches.value.firstOrNull { it.id == branchId }?.name.orEmpty()
            val syncedDocs = catalogRepository.updateSubject(
                subjectId = subjectId,
                name = name,
                code = code,
                branchId = branchId,
                branchName = resolvedBranchName,
                semester = semester,
                boardId = boardId,
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                UserRole.SUPER_ADMIN,
                "UPDATE_SUBJECT",
                "subject",
                subjectId,
                "Updated subject $code $name (sem $semester) and synced $syncedDocs material(s)",
            )
            if (syncedDocs > 0) "Updated subject '$name' and synced $syncedDocs document(s)." else "Updated subject '$name' for all Staff and Students."
        }

    fun deleteSubject(subject: SubjectEntity) =
        runAction("Subject removed.") {
            catalogRepository.deleteCatalogItem("subjects", subject.id).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "DELETE_SUBJECT", "subject", subject.id, "Removed subject ${subject.code} ${subject.name}")
            null
        }

    fun deleteNotification(notification: AppNotification) =
        runAction("Announcement deleted.") {
            staffAdminRepository.deleteNotification(notification.id).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "DELETE_NOTIFICATION", "notification", notification.id, "Deleted announcement '${notification.title}'")
            null
        }

    fun approveMaterial(material: StudyMaterial, notifyStudents: Boolean = true) {
        runAction("Material approved and published.") {
            materialRepository.approveMaterial(material.id).getOrThrow()
            if (notifyStudents) {
                staffAdminRepository.publishNotification(
                    title = "New ${material.categoryDisplayLabel}: ${material.subjectName}",
                    body = "${material.title} (${material.branchName}, Sem ${material.semester}) is now available to read.",
                    type = NotificationType.NEW_MATERIAL,
                    targetRole = "STUDENT",
                    targetBranchId = material.branchId,
                    targetSemester = material.semester,
                    materialId = material.id,
                )
            }
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "APPROVE_MATERIAL",
                targetType = "material",
                targetId = material.id,
                summary = "Approved '${material.title}' (${material.branchName} Sem ${material.semester})",
            )
            null
        }
    }

    fun renameMaterial(
        material: StudyMaterial,
        newTitle: String,
        newFileName: String,
        newDescription: String,
    ) {
        val cleanTitle = newTitle.trim()
        if (cleanTitle.length < 3) {
            _isMessageError.value = true
            _message.value = "Document title must be at least 3 characters."
            return
        }
        val resolvedFileName = FormatUtils.buildCleanFileName(newFileName, material.fileName)
        runAction("Document renamed to '$cleanTitle'.") {
            materialRepository.renameMaterial(
                materialId = material.id,
                newTitle = cleanTitle,
                newFileName = resolvedFileName,
                newDescription = newDescription,
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "ADMIN_RENAME_MATERIAL",
                targetType = "material",
                targetId = material.id,
                summary = "Renamed '${material.title}' -> '$cleanTitle' (file: $resolvedFileName)",
            )
            null
        }
    }

    fun rejectMaterial(material: StudyMaterial, reason: String) {
        runAction("Material rejected with feedback.") {
            materialRepository.rejectMaterial(material.id, reason).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "REJECT_MATERIAL",
                targetType = "material",
                targetId = material.id,
                summary = "Rejected '${material.title}': ${reason.take(120)}",
            )
            null
        }
    }

    fun archiveMaterial(material: StudyMaterial) {
        runAction("Material archived.") {
            materialRepository.archiveMaterial(material.id).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "ARCHIVE_MATERIAL",
                targetType = "material",
                targetId = material.id,
                summary = "Archived '${material.title}'",
            )
            null
        }
    }

    fun deleteMaterial(material: StudyMaterial) {
        runAction("Material deleted permanently.") {
            materialRepository.deleteMaterial(material.id).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "DELETE_MATERIAL",
                targetType = "material",
                targetId = material.id,
                summary = "Deleted '${material.title}'",
            )
            null
        }
    }

    fun broadcastNotification(
        title: String,
        body: String,
        targetRole: String,
        targetBranchId: String,
        targetSemester: Int,
    ) {
        runAction("Announcement published.") {
            val id = staffAdminRepository.publishNotification(
                title = title,
                body = body,
                type = NotificationType.ANNOUNCEMENT,
                targetRole = targetRole,
                targetBranchId = targetBranchId,
                targetSemester = targetSemester,
            ).getOrThrow()
            backendClient.dispatchNotificationViaBackend(
                NotificationDispatchRequest(
                    title = title,
                    body = body,
                    targetRole = targetRole,
                    targetBranchId = targetBranchId,
                    targetSemester = targetSemester,
                )
            )
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "SEND_ANNOUNCEMENT",
                targetType = "notification",
                targetId = id,
                summary = "Sent announcement '$title' to $targetRole",
            )
            null
        }
    }

    fun testBackendConnection(pendingBackendUrl: String = "") {
        onBackendUrlUpdated(pendingBackendUrl.trim())
        runAction("Cloud storage is ready.") {
            backendClient.checkBackendHealth().getOrThrow()
        }
    }

    fun verifyAdminDriveConnection(pendingBackendUrl: String = "") {
        val cleanUrl = pendingBackendUrl.trim()
        onBackendUrlUpdated(cleanUrl)
        runAction("Cloud storage verified.") {
            val status = backendClient.fetchAdminDriveStatus().getOrThrow()
            _driveStatus.value = status
            val current = appConfig.value
            val resolvedRoot = status.rootFolderName.trim().ifBlank {
                com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER
            }
            staffAdminRepository.saveAppConfig(
                maintenanceMode = current.maintenanceMode,
                minAppVersionCode = current.minAppVersionCode,
                maxUploadSizeMb = current.maxUploadSizeMb,
                backendBaseUrl = cleanUrl,
                announcementsEnabled = current.announcementsEnabled,
                adminDriveEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                driveConnected = status.connected,
                driveRootFolderName = resolvedRoot,
                githubRepo = current.githubRepo,
                shareInviteEnabled = current.shareInviteEnabled,
                webDownloadEnabled = current.webDownloadEnabled,
                allowNewUserSignup = current.allowNewUserSignup,
            )
            status.message.ifBlank {
                if (status.connected) {
                    "Storage active (${status.linkedEmail}) → $resolvedRoot."
                } else {
                    "Storage verification incomplete for ${com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL}."
                }
            }
        }
    }

    fun requestAdminDriveConnectUrl(
        adminDriveEmail: String,
        pendingBackendUrl: String = "",
        onUrlReady: (String) -> Unit,
    ) {
        val targetEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL
        val cleanUrl = pendingBackendUrl.trim()
        onBackendUrlUpdated(cleanUrl)
        runAction("Opening free Google Apps Script setup for $targetEmail...") {
            val resp = backendClient.requestAdminDriveConnectUrl(targetEmail).getOrThrow()
            onUrlReady(resp.authUrl)
            if (resp.authUrl == com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.APPS_SCRIPT_START_URL) {
                "Sign in at script.google.com as $targetEmail, paste the copied script, deploy as Web App, and paste the /exec URL here."
            } else {
                "Sign in with $targetEmail to link folder '${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER}'."
            }
        }
    }

    fun saveAppSettings(
        maintenanceMode: Boolean,
        shareInviteEnabled: Boolean,
        webDownloadEnabled: Boolean,
        allowNewUserSignup: Boolean,
        minAppVersionCode: Int,
        maxUploadSizeMb: Int,
        backendBaseUrl: String,
        announcementsEnabled: Boolean,
        adminDriveEmail: String,
        githubRepo: String,
    ) {
        val lockedAdminEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL
        val lockedRootFolder = com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER
        val cleanBackendUrl = backendBaseUrl.trim()
        val rawGithubRepo = githubRepo.trim()
        val normalizedGithubRepo = if (rawGithubRepo.isBlank()) {
            ""
        } else {
            com.diplomastudyhub.core.util.ReferralShareManager.normalizeRepoSlug(rawGithubRepo)
        }
        if (rawGithubRepo.isNotBlank() && normalizedGithubRepo.isBlank()) {
            _isMessageError.value = true
            _message.value = "GitHub repository must be formatted as owner/repo (e.g., my-org/diploma-study-hub)."
            return
        }
        runAction("Configuration saved & synced to App and Download Page.") {
            val current = appConfig.value
            val storageReady = cleanBackendUrl.isBlank() ||
                com.diplomastudyhub.data.remote.PersonalDriveScriptTemplate.isAppsScriptUrl(cleanBackendUrl) ||
                current.driveConnected
            staffAdminRepository.saveAppConfig(
                maintenanceMode = maintenanceMode,
                minAppVersionCode = minAppVersionCode,
                maxUploadSizeMb = maxUploadSizeMb,
                backendBaseUrl = cleanBackendUrl,
                announcementsEnabled = announcementsEnabled,
                adminDriveEmail = lockedAdminEmail,
                driveConnected = storageReady,
                driveRootFolderName = lockedRootFolder,
                githubRepo = normalizedGithubRepo,
                shareInviteEnabled = shareInviteEnabled,
                webDownloadEnabled = webDownloadEnabled,
                allowNewUserSignup = allowNewUserSignup,
            ).getOrThrow()
            onBackendUrlUpdated(cleanBackendUrl)
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "UPDATE_APP_CONFIG",
                targetType = "appConfig",
                targetId = "global",
                summary = "Updated config: maintenance=$maintenanceMode, referApp=$shareInviteEnabled, webDownload=$webDownloadEnabled, allowNewSignup=$allowNewUserSignup, maxUpload=${maxUploadSizeMb}MB",
            )
            null
        }
    }

    fun consumeMessage() {
        _message.value = null
        _isMessageError.value = false
    }

    private fun runAction(defaultSuccess: String, block: suspend () -> String?) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val customMsg = block()
                _isMessageError.value = false
                _message.value = customMsg ?: defaultSuccess
            } catch (e: Exception) {
                _isMessageError.value = true
                _message.value = e.message ?: "Operation failed."
            } finally {
                _isBusy.value = false
            }
        }
    }

    private companion object {
        const val TAG = "AdminVM"
        const val STOP_TIMEOUT_MS = 5000L
    }
}
