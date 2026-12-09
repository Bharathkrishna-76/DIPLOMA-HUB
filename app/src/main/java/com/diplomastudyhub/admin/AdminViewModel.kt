package com.diplomastudyhub.admin

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.diplomastudyhub.core.model.AppConfig
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.AuditLogEntry
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.NotificationType
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StaffAssignment
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StateType
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.data.remote.AdminDriveStatusResponse
import com.diplomastudyhub.data.remote.BackendNetworkClient
import com.diplomastudyhub.data.remote.CreateStaffRequest
import com.diplomastudyhub.data.remote.NotificationDispatchRequest
import com.diplomastudyhub.data.repository.AcademicCatalogRepository
import com.diplomastudyhub.data.repository.MaterialRepository
import com.diplomastudyhub.data.repository.StaffAdminRepository
import com.diplomastudyhub.data.repository.UserRepository
import com.diplomastudyhub.security.unwrapFirestoreErrorOrThrowCancellation
import com.diplomastudyhub.updater.GitHubReleaseUpdater
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class AdminOverviewStats(
    val totalStudents: Int = 0,
    val activeStudents: Int = 0,
    val totalStaff: Int = 0,
    val activeStaff: Int = 0,
    val totalColleges: Int = 0,
    val totalBranches: Int = 0,
    val totalMaterials: Int = 0,
    val pendingUploads: Int = 0,
    val publishedMaterials: Int = 0,
    val recentMaterials: List<StudyMaterial> = emptyList(),
)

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

    private val _driveStatus = MutableStateFlow<AdminDriveStatusResponse?>(null)
    val driveStatus: StateFlow<AdminDriveStatusResponse?> = _driveStatus.asStateFlow()

    val users: StateFlow<List<UserProfile>> = userRepository.observeAllUsers()
        .catch { e -> Log.w(TAG, "Users err: ${e.unwrapFirestoreErrorOrThrowCancellation().message}"); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val states: StateFlow<List<StateEntity>> = catalogRepository.observeActiveStates()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val boards: StateFlow<List<BoardEntity>> = catalogRepository.observeActiveBoards()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val colleges: StateFlow<List<CollegeEntity>> = catalogRepository.observeActiveColleges()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val branches: StateFlow<List<BranchEntity>> = catalogRepository.observeActiveBranches()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val semesters: StateFlow<List<SemesterEntity>> = catalogRepository.observeActiveSemesters()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val subjects: StateFlow<List<SubjectEntity>> = catalogRepository.observeActiveSubjects()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val materials: StateFlow<List<StudyMaterial>> = materialRepository.observeAllMaterialsForAdmin()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val staffAssignments: StateFlow<List<StaffAssignment>> = staffAdminRepository.observeAllStaffAssignments()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val notifications: StateFlow<List<AppNotification>> = staffAdminRepository.observeActiveNotifications()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val auditLogs: StateFlow<List<AuditLogEntry>> = staffAdminRepository.observeAuditLogs()
        .catch { e -> e.unwrapFirestoreErrorOrThrowCancellation(); emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val appConfig: StateFlow<AppConfig> = staffAdminRepository.observeAppConfig()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppConfig())

    val overviewStats: StateFlow<AdminOverviewStats> = combine(
        users, colleges, branches, materials
    ) { allUsers, allColleges, allBranches, allMaterials ->
        val students = allUsers.filter { it.parsedRole == UserRole.STUDENT }
        val staff = allUsers.filter { it.parsedRole == UserRole.STAFF }
        AdminOverviewStats(
            totalStudents = students.size,
            activeStudents = students.count { it.active },
            totalStaff = staff.size,
            activeStaff = staff.count { it.active },
            totalColleges = allColleges.size,
            totalBranches = allBranches.size,
            totalMaterials = allMaterials.size,
            pendingUploads = allMaterials.count { it.parsedStatus == MaterialStatus.PENDING },
            publishedMaterials = allMaterials.count { it.parsedStatus == MaterialStatus.PUBLISHED },
            recentMaterials = allMaterials.take(5),
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AdminOverviewStats())

    fun bootstrapIndiaCatalog() {
        runAction("India academic catalog initialized.") {
            val count = catalogRepository.bootstrapIndiaAcademicCatalog().getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "BOOTSTRAP_INDIA_CATALOG",
                targetType = "catalog",
                targetId = "india_all",
                summary = "Seeded $count academic catalog records (36 States/UTs, Boards, Colleges, Branches, Semesters, Subjects)",
            )
            "Seeded $count Indian academic catalog entries into Firestore."
        }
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

    fun promoteToStaff(user: UserProfile, branchIds: List<String>) {
        runAction("Promoted ${user.displayName} to STAFF.") {
            userRepository.updateUserRole(user.uid, UserRole.STAFF).getOrThrow()
            staffAdminRepository.saveStaffAssignment(
                staffUid = user.uid,
                staffName = user.displayName,
                staffEmail = user.email,
                stateIds = emptyList(),
                boardIds = emptyList(),
                collegeIds = emptyList(),
                branchIds = branchIds,
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "PROMOTE_TO_STAFF",
                targetType = "user",
                targetId = user.uid,
                summary = "Assigned STAFF role to ${user.email} for branches: ${branchIds.joinToString()}",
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
        canEditOwnPending: Boolean,
        canReplaceOwn: Boolean,
        active: Boolean,
    ) {
        runAction("Updated staff scope permissions.") {
            staffAdminRepository.saveStaffAssignment(
                staffUid = staffUser.uid,
                staffName = staffUser.displayName,
                staffEmail = staffUser.email,
                stateIds = stateIds,
                boardIds = boardIds,
                collegeIds = collegeIds,
                branchIds = branchIds,
                canEditOwnPending = canEditOwnPending,
                canReplaceOwn = canReplaceOwn,
                active = active,
            ).getOrThrow()
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "UPDATE_STAFF_PERMISSIONS",
                targetType = "staffAssignment",
                targetId = staffUser.uid,
                summary = "Updated branches=${branchIds.joinToString()} active=$active for ${staffUser.email}",
            )
            null
        }
    }

    fun addState(name: String, code: String, type: StateType) =
        runAction("State/UT added.") {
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
        runAction("College added.") {
            val id = catalogRepository.addCollege(name, code, stateId, boardId, city).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_COLLEGE", "college", id, "Added college $name")
            null
        }

    fun addBranch(name: String, shortCode: String, description: String, semesters: Int) =
        runAction("Branch added.") {
            val id = catalogRepository.addBranch(name, shortCode, description, semesters).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_BRANCH", "branch", id, "Added branch $name ($shortCode)")
            null
        }

    fun addSemester(number: Int, label: String) =
        runAction("Semester configured.") {
            val id = catalogRepository.addSemester(number, label).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_SEMESTER", "semester", id, "Configured $label")
            null
        }

    fun addSubject(name: String, code: String, branchId: String, semester: Int, boardId: String) =
        runAction("Subject added.") {
            val id = catalogRepository.addSubject(name, code, branchId, semester, boardId).getOrThrow()
            staffAdminRepository.appendAuditLog(UserRole.SUPER_ADMIN, "ADD_SUBJECT", "subject", id, "Added subject $code $name")
            null
        }

    fun approveMaterial(material: StudyMaterial, notifyStudents: Boolean = true) {
        runAction("Material approved and published.") {
            materialRepository.approveMaterial(material.id).getOrThrow()
            if (notifyStudents) {
                staffAdminRepository.publishNotification(
                    title = "New ${material.parsedCategory.shortLabel}: ${material.subjectName}",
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
            // Best-effort push dispatch to backend FCM topic service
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

    fun verifyAdminDriveConnection() {
        runAction("Admin Google Drive verified.") {
            val status = backendClient.fetchAdminDriveStatus().getOrThrow()
            _driveStatus.value = status
            val current = appConfig.value
            staffAdminRepository.saveAppConfig(
                maintenanceMode = current.maintenanceMode,
                minAppVersionCode = current.minAppVersionCode,
                maxUploadSizeMb = current.maxUploadSizeMb,
                backendBaseUrl = current.backendBaseUrl,
                announcementsEnabled = current.announcementsEnabled,
                adminDriveEmail = status.expectedAdminEmail,
                driveConnected = status.connected,
                driveRootFolderName = status.rootFolderName,
                githubRepo = current.githubRepo,
            )
            status.message.ifBlank {
                if (status.connected) {
                    "Connected to Admin Gmail Drive (${status.linkedEmail})."
                } else {
                    "Admin Gmail Drive is not connected yet."
                }
            }
        }
    }

    fun requestAdminDriveConnectUrl(adminDriveEmail: String, onUrlReady: (String) -> Unit) {
        val targetEmail = adminDriveEmail.trim().ifBlank { appConfig.value.adminDriveEmail }
        if (!targetEmail.contains("@")) {
            _message.value = "Enter a valid Super Admin Gmail address first."
            return
        }
        runAction("Opening Google Drive authorization for $targetEmail...") {
            val resp = backendClient.requestAdminDriveConnectUrl(targetEmail).getOrThrow()
            onUrlReady(resp.authUrl)
            "Sign in with ${resp.expectedAdminEmail} to link central Google Drive storage."
        }
    }

    fun saveAppSettings(
        maintenanceMode: Boolean,
        minAppVersionCode: Int,
        maxUploadSizeMb: Int,
        backendBaseUrl: String,
        announcementsEnabled: Boolean,
        adminDriveEmail: String,
        githubRepo: String,
    ) {
        val normalizedAdminEmail = adminDriveEmail.trim().lowercase().ifBlank { "echo.cloud76@gmail.com" }
        if (!normalizedAdminEmail.contains("@")) {
            _message.value = "Enter a valid Admin Gmail address for central Google Drive storage."
            return
        }
        val normalizedGithubRepo = githubRepo.trim()
        if (normalizedGithubRepo.isNotBlank() && !GitHubReleaseUpdater.isValidRepoSlug(normalizedGithubRepo)) {
            _message.value = "GitHub repository must be formatted as owner/repo (e.g., my-org/diploma-study-hub)."
            return
        }
        runAction("Application configuration saved.") {
            val current = appConfig.value
            val emailChanged = !normalizedAdminEmail.equals(current.adminDriveEmail, ignoreCase = true)
            staffAdminRepository.saveAppConfig(
                maintenanceMode = maintenanceMode,
                minAppVersionCode = minAppVersionCode,
                maxUploadSizeMb = maxUploadSizeMb,
                backendBaseUrl = backendBaseUrl,
                announcementsEnabled = announcementsEnabled,
                adminDriveEmail = normalizedAdminEmail,
                driveConnected = if (emailChanged) false else current.driveConnected,
                driveRootFolderName = current.driveRootFolderName,
                githubRepo = normalizedGithubRepo,
            ).getOrThrow()
            if (backendBaseUrl.isNotBlank()) {
                onBackendUrlUpdated(backendBaseUrl)
            }
            staffAdminRepository.appendAuditLog(
                actorRole = UserRole.SUPER_ADMIN,
                action = "UPDATE_APP_CONFIG",
                targetType = "appConfig",
                targetId = "global",
                summary = "Updated config: adminDriveEmail=$normalizedAdminEmail, githubRepo=$normalizedGithubRepo, maintenance=$maintenanceMode, maxUpload=${maxUploadSizeMb}MB",
            )
            null
        }
    }

    fun consumeMessage() {
        _message.value = null
    }

    private fun runAction(defaultSuccess: String, block: suspend () -> String?) {
        viewModelScope.launch {
            _isBusy.value = true
            try {
                val customMsg = block()
                _message.value = customMsg ?: defaultSuccess
            } catch (e: Exception) {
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
