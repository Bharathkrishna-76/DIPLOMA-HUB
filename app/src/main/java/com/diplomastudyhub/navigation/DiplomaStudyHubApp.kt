package com.diplomastudyhub.navigation

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.diplomastudyhub.admin.AdminDashboardScreen
import com.diplomastudyhub.admin.AdminViewModel
import com.diplomastudyhub.authentication.AccountSuspendedScreen
import com.diplomastudyhub.authentication.ActivationPausedScreen
import com.diplomastudyhub.authentication.AuthScreen
import com.diplomastudyhub.authentication.OnboardingScreen
import com.diplomastudyhub.authentication.authStateFlow
import com.diplomastudyhub.authentication.signOutUser
import com.diplomastudyhub.data.repository.NewUserActivationPausedException
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.DiplomaStudyHubTheme
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.ui.BrandedLoadingView
import com.diplomastudyhub.core.ui.BrandedSplashScreen
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.notifications.NotificationCenterScreen
import com.diplomastudyhub.notifications.sortByNewlyUpdated
import com.diplomastudyhub.notifications.updateMarkerKey
import com.diplomastudyhub.pdf.SecurePdfViewerScreen
import com.diplomastudyhub.security.AppIntegrityGuard
import com.diplomastudyhub.security.AppIntegrityResult
import com.diplomastudyhub.security.MaintenanceModeScreen
import com.diplomastudyhub.security.MandatorySecurityUpdateScreen
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.security.TamperBlockedScreen
import com.diplomastudyhub.staff.StaffDashboardScreen
import com.diplomastudyhub.staff.StaffViewModel
import com.diplomastudyhub.student.StudentShell
import com.diplomastudyhub.student.StudentViewModel
import com.diplomastudyhub.updater.AppUpdateDialog
import com.diplomastudyhub.updater.AppUpdateUiState
import com.diplomastudyhub.updater.AppUpdateViewModel
import com.diplomastudyhub.updater.GitHubReleaseInfo
import com.diplomastudyhub.updater.UpdateChannel
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.launch

private enum class ActivePortal {
    STUDENT,
    STAFF,
    ADMIN,
    NOTIFICATIONS,
    PDF_VIEWER,
}

@Composable
fun DiplomaStudyHubApp(container: AppContainer) {
    val context = LocalContext.current
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val themePreference by container.preferencesDataStore.themePreferenceFlow
        .collectAsStateWithLifecycle(initialValue = ThemePreference.SYSTEM)
    val accentPalette by container.preferencesDataStore.accentPaletteFlow
        .collectAsStateWithLifecycle(initialValue = AccentPalette.AURORA)
    val cachedWelcomeInfo by remember(currentUser?.uid) {
        container.preferencesDataStore.cachedWelcomeInfoFlow(currentUser?.uid)
    }.collectAsStateWithLifecycle(initialValue = "" to "")
    val splashWelcomeName = remember(currentUser?.uid, currentUser?.displayName, currentUser?.email, cachedWelcomeInfo) {
        val user = currentUser ?: return@remember null
        cachedWelcomeInfo.first.trim()
            .ifBlank { user.displayName?.trim().orEmpty() }
            .ifBlank {
                user.email?.substringBefore('@')
                    ?.replace('.', ' ')
                    ?.replace('_', ' ')
                    ?.split(' ')
                    ?.filter { it.isNotBlank() }
                    ?.joinToString(" ") { part -> part.replaceFirstChar { it.uppercase() } }
                    .orEmpty()
            }
            .takeIf { it.isNotBlank() }
    }
    val splashRoleBadge = remember(currentUser?.uid, currentUser?.email, cachedWelcomeInfo) {
        val user = currentUser ?: return@remember null
        cachedWelcomeInfo.second.trim().ifBlank {
            if (user.email?.trim()?.equals(RoleGuard.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) == true) {
                "Super Admin"
            } else {
                ""
            }
        }.takeIf { it.isNotBlank() }
    }
    val scope = rememberCoroutineScope()
    var showSplash by rememberSaveable { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        if (showSplash) {
            delay(if (currentUser != null) 1450L else 950L)
            showSplash = false
        }
    }

    // Hoisted at root so automatic GitHub Release check & download/install pop-up appear
    // immediately when opening the app (Auth, Onboarding, Student, Staff, or Admin).
    val appUpdateViewModel: AppUpdateViewModel = viewModel(
        key = "app_updater_root",
        factory = viewModelFactory {
            initializer {
                AppUpdateViewModel(updater = container.releaseUpdater)
            }
        }
    )
    val updateUiState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()
    val showUpdatePopup by appUpdateViewModel.showPopup.collectAsStateWithLifecycle()

    LaunchedEffect(BuildConfig.GITHUB_RELEASES_REPO) {
        if (BuildConfig.GITHUB_RELEASES_REPO.isNotBlank()) {
            appUpdateViewModel.checkAutomaticallyIfNeeded(
                repoSlug = BuildConfig.GITHUB_RELEASES_REPO,
                minRequiredVersionCode = 1,
                channel = UpdateChannel.STABLE,
            )
        }
    }

    LaunchedEffect(currentUser?.uid) {
        if (currentUser == null) {
            appUpdateViewModel.clearPreReleaseIfSignedOut()
        }
    }

    val integrityResult = remember(context) { AppIntegrityGuard.verifyRuntimeIntegrity(context) }

    DiplomaStudyHubTheme(
        themePreference = themePreference,
        accentPalette = accentPalette,
    ) {
        if (integrityResult is AppIntegrityResult.Tampered) {
            TamperBlockedScreen(reason = integrityResult.reason)
            return@DiplomaStudyHubTheme
        }
        Crossfade(
            targetState = showSplash,
            animationSpec = tween(durationMillis = 320),
            label = "app_splash_transition",
        ) { splashActive ->
            if (splashActive) {
                BrandedSplashScreen(
                    welcomeName = splashWelcomeName,
                    roleBadge = splashRoleBadge,
                )
            } else {
                val user = currentUser
                if (user == null) {
                    AuthScreen(
                        onAuthSuccess = { _ -> /* Automatic role routing handled by AuthenticatedWorkspace */ },
                    )
                } else {
                    key(user.uid) {
                        AuthenticatedWorkspace(
                            firebaseUser = user,
                            container = container,
                            appUpdateViewModel = appUpdateViewModel,
                            themePreference = themePreference,
                            accentPalette = accentPalette,
                            onThemeChange = { pref ->
                                scope.launch { container.preferencesDataStore.setThemePreference(pref) }
                            },
                            onAccentPaletteChange = { palette ->
                                scope.launch { container.preferencesDataStore.setAccentPalette(palette) }
                            },
                        )
                    }
                }
            }
        }

        if (!showSplash && showUpdatePopup && updateUiState !is AppUpdateUiState.Idle) {
            AppUpdateDialog(
                uiState = updateUiState,
                onStartDownload = { release ->
                    appUpdateViewModel.startDownloadAndInstall(
                        activityContext = context,
                        release = release,
                    )
                },
                onInstallApk = { release, apkFile ->
                    appUpdateViewModel.triggerInstall(
                        activityContext = context,
                        release = release,
                        apkFile = apkFile,
                    )
                },
                onDismiss = appUpdateViewModel::dismissPopup,
            )
        }
    }
}

@Composable
private fun AuthenticatedWorkspace(
    firebaseUser: FirebaseUser,
    container: AppContainer,
    appUpdateViewModel: AppUpdateViewModel,
    themePreference: ThemePreference,
    accentPalette: AccentPalette,
    onThemeChange: (ThemePreference) -> Unit,
    onAccentPaletteChange: (AccentPalette) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    var registrationError by remember { mutableStateOf<String?>(null) }
    var activationPausedEmail by remember { mutableStateOf<String?>(null) }
    var registrationAttempt by remember { mutableStateOf(0) }
    var profileReady by remember { mutableStateOf(false) }

    LaunchedEffect(firebaseUser.uid, registrationAttempt) {
        registrationError = null
        activationPausedEmail = null
        val result = container.userRepository.ensureUserProfile(firebaseUser)
        result.onSuccess {
            profileReady = true
        }.onFailure { err ->
            if (err is NewUserActivationPausedException) {
                activationPausedEmail = firebaseUser.email.orEmpty()
            } else {
                registrationError = err.message ?: "Unable to load your Diploma Study Hub profile."
            }
        }
    }

    val userProfileFlow = remember(firebaseUser.uid) {
        container.userRepository.observeUserProfile(firebaseUser.uid)
            .catch { emit(null) }
    }
    val userProfile by userProfileFlow.collectAsStateWithLifecycle(initialValue = null)

    val appConfigFlow = remember(firebaseUser.uid) {
        container.staffAdminRepository.observeAppConfig()
    }
    val appConfig by appConfigFlow.collectAsStateWithLifecycle(initialValue = com.diplomastudyhub.core.model.AppConfig())

    LaunchedEffect(appConfig.backendBaseUrl) {
        container.dynamicBackendBaseUrl = appConfig.backendBaseUrl.trim()
    }

    LaunchedEffect(userProfile?.uid, userProfile?.displayName, userProfile?.role) {
        val loaded = userProfile ?: return@LaunchedEffect
        val resolvedName = loaded.displayName.trim()
            .ifBlank { firebaseUser.displayName?.trim().orEmpty() }
            .ifBlank { loaded.email.substringBefore('@') }
        val resolvedRoleLabel = when (loaded.parsedRole) {
            UserRole.SUPER_ADMIN -> "Super Admin"
            UserRole.STAFF -> "Staff"
            UserRole.STUDENT -> "Student"
        }
        container.preferencesDataStore.saveLastSignedInUser(
            uid = loaded.uid,
            displayName = resolvedName,
            roleLabel = resolvedRoleLabel,
        )
    }

    val handleSignOut: () -> Unit = {
        scope.launch { container.preferencesDataStore.clearLastSignedInUser() }
        signOutUser(credentialManager = credentialManager, scope = scope)
    }

    val isBootstrappedAdmin = firebaseUser.email
        ?.trim()
        ?.equals(RoleGuard.BOOTSTRAPPED_ADMIN_EMAIL, ignoreCase = true) == true
    val isKnownSuperAdmin = isBootstrappedAdmin || userProfile?.parsedRole == UserRole.SUPER_ADMIN

    if (appConfig.maintenanceMode && !isKnownSuperAdmin) {
        val effectiveRepoForMaint = appConfig.githubRepo.trim().ifBlank { BuildConfig.GITHUB_RELEASES_REPO }
        MaintenanceModeScreen(
            onCheckForUpdates = {
                appUpdateViewModel.checkForUpdates(
                    repoSlug = effectiveRepoForMaint,
                    minRequiredVersionCode = appConfig.minAppVersionCode,
                    manualTrigger = true,
                    channel = UpdateChannel.STABLE,
                )
            },
            onSignOut = handleSignOut,
        )
        return
    }

    if (activationPausedEmail != null) {
        ActivationPausedScreen(
            email = activationPausedEmail!!,
            onRetry = { registrationAttempt++ },
            onSignOut = handleSignOut,
        )
        return
    }

    if (registrationError != null) {
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                ErrorRetryCard(
                    message = registrationError!!,
                    onRetry = { registrationAttempt++ },
                    modifier = Modifier.widthIn(max = 520.dp),
                )
            }
        }
        return
    }

    val profile: UserProfile? = userProfile
    if (!profileReady || profile == null) {
        val loadingGreeting = firebaseUser.displayName?.trim()?.takeIf { it.isNotBlank() }
            ?.let { "Welcome, $it..." }
            ?: "Loading account..."
        Scaffold(contentWindowInsets = WindowInsets.safeDrawing) { padding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(24.dp),
                contentAlignment = Alignment.Center,
            ) {
                BrandedLoadingView(label = loadingGreeting)
            }
        }
        return
    }

    if (!profile.active) {
        AccountSuspendedScreen(email = profile.email, onSignOut = handleSignOut)
        return
    }

    val authoritativeUid = firebaseUser.uid

    // Track real student active presence and session minutes in Firestore for Admin Analytics
    LaunchedEffect(authoritativeUid, profile.role) {
        if (profile.parsedRole == UserRole.STUDENT) {
            runCatching {
                container.userRepository.recordUserActivity(userId = authoritativeUid)
            }
            while (true) {
                delay(60_000L)
                runCatching {
                    container.userRepository.recordUserActivity(
                        userId = authoritativeUid,
                        activeMinutesDelta = 1L,
                    )
                }
            }
        }
    }

    val studentViewModel: StudentViewModel = viewModel(
        key = "student_$authoritativeUid",
        factory = viewModelFactory {
            initializer {
                StudentViewModel(
                    currentUserId = authoritativeUid,
                    userRepository = container.userRepository,
                    catalogRepository = container.catalogRepository,
                    materialRepository = container.materialRepository,
                    bookmarkRepository = container.bookmarkRepository,
                    staffAdminRepository = container.staffAdminRepository,
                )
            }
        }
    )

    val effectiveGithubRepo = appConfig.githubRepo.trim().ifBlank { BuildConfig.GITHUB_RELEASES_REPO }
    val effectiveUpdateChannel = if (
        profile.parsedRole == UserRole.SUPER_ADMIN || profile.parsedRole == UserRole.STAFF
    ) {
        UpdateChannel.ADMIN_STAFF_TEST
    } else {
        UpdateChannel.STABLE
    }
    val updateUiState by appUpdateViewModel.uiState.collectAsStateWithLifecycle()

    LaunchedEffect(effectiveGithubRepo, appConfig.minAppVersionCode, effectiveUpdateChannel) {
        if (effectiveGithubRepo.isNotBlank()) {
            appUpdateViewModel.checkAutomaticallyIfNeeded(
                repoSlug = effectiveGithubRepo,
                minRequiredVersionCode = appConfig.minAppVersionCode,
                channel = effectiveUpdateChannel,
            )
        }
    }

    val manualUpdateCheck: () -> Unit = {
        appUpdateViewModel.checkForUpdates(
            repoSlug = effectiveGithubRepo,
            minRequiredVersionCode = appConfig.minAppVersionCode,
            manualTrigger = true,
            channel = effectiveUpdateChannel,
        )
    }

    val availableUpdateRelease: GitHubReleaseInfo? = when (val state = updateUiState) {
        is AppUpdateUiState.UpdateAvailable -> state.release
        is AppUpdateUiState.Downloading -> state.release
        is AppUpdateUiState.VerifyingChecksum -> state.release
        is AppUpdateUiState.ReadyToInstall -> state.release
        is AppUpdateUiState.NeedsInstallPermission -> state.release
        is AppUpdateUiState.Error -> state.release
        else -> null
    }

    // Emergency production hold (Maintenance Mode): immediately pauses Students & Staff
    // while keeping Super Admin unblocked to diagnose, fix, or roll back.
    if (appConfig.maintenanceMode && profile.parsedRole != UserRole.SUPER_ADMIN) {
        MaintenanceModeScreen(
            onCheckForUpdates = manualUpdateCheck,
            onSignOut = handleSignOut,
        )
        return
    }

    // Hard mandatory security update lockout: blocks Students & Staff on older builds
    // whenever Super Admin raises minAppVersionCode above the installed versionCode.
    // Normal updates keep minAppVersionCode <= BuildConfig.VERSION_CODE and remain optional.
    if (appConfig.minAppVersionCode > BuildConfig.VERSION_CODE && profile.parsedRole != UserRole.SUPER_ADMIN) {
        MandatorySecurityUpdateScreen(
            currentVersionCode = BuildConfig.VERSION_CODE,
            requiredVersionCode = appConfig.minAppVersionCode,
            hasUpdateReady = availableUpdateRelease != null,
            onUpdateNow = appUpdateViewModel::reopenPopup,
            onCheckAgain = manualUpdateCheck,
            onSignOut = handleSignOut,
        )
        return
    }

    // First-login onboarding strictly for Students only (Staff & Super Admin go straight to their own portals)
    if (profile.parsedRole == UserRole.STUDENT && !profile.onboardingCompleted) {
        val states by studentViewModel.states.collectAsStateWithLifecycle()
        val boards by studentViewModel.boards.collectAsStateWithLifecycle()
        val colleges by studentViewModel.colleges.collectAsStateWithLifecycle()
        val branches by studentViewModel.branches.collectAsStateWithLifecycle()
        val semesters by studentViewModel.semesters.collectAsStateWithLifecycle()
        val isSaving by studentViewModel.isSavingProfile.collectAsStateWithLifecycle()
        val msg by studentViewModel.actionMessage.collectAsStateWithLifecycle()

        OnboardingScreen(
            userProfile = profile,
            states = states,
            boards = boards,
            colleges = colleges,
            branches = RoleGuard.allowedBranchesForStudent(profile, branches),
            semesters = semesters,
            isSaving = isSaving,
            errorMessage = msg,
            onSavePreferences = { name, stateId, boardId, collegeId, branchId, sem ->
                studentViewModel.updateAcademicPreferences(
                    displayName = name,
                    stateId = stateId,
                    boardId = boardId,
                    collegeId = collegeId,
                    branchId = branchId,
                    semester = sem,
                )
            },
            onSaveDetailedProfile = { name, mobileNumber, collegeId, collegeName, branchId, courseName, sem ->
                studentViewModel.updateAcademicPreferences(
                    displayName = name,
                    stateId = "",
                    boardId = "",
                    collegeId = collegeId,
                    branchId = branchId,
                    semester = sem,
                    mobileNumber = mobileNumber,
                    collegeName = collegeName,
                    courseName = courseName,
                )
            },
            onSkip = {
                studentViewModel.updateAcademicPreferences(
                    displayName = profile.displayName,
                    stateId = profile.stateId,
                    boardId = profile.boardId,
                    collegeId = profile.collegeId,
                    branchId = profile.branchId,
                    semester = profile.semester,
                    mobileNumber = profile.mobileNumber,
                    collegeName = profile.collegeName,
                    courseName = profile.courseName,
                )
            },
        )
        return
    }

    // Automatic role-locked root portal: Super Admin -> ADMIN, Staff -> STAFF, Student -> STUDENT
    val homePortal = remember(profile.role) {
        when (profile.parsedRole) {
            UserRole.SUPER_ADMIN -> ActivePortal.ADMIN
            UserRole.STAFF -> ActivePortal.STAFF
            UserRole.STUDENT -> ActivePortal.STUDENT
        }
    }
    var portalStack by rememberSaveable(profile.role) {
        mutableStateOf(listOf(homePortal))
    }
    val activePortal = portalStack.lastOrNull() ?: homePortal
    var activePdfId by rememberSaveable { mutableStateOf("") }
    var activePdfTitle by rememberSaveable { mutableStateOf("") }
    var activeDocumentFileName by rememberSaveable { mutableStateOf("") }
    var activeDocumentMimeType by rememberSaveable { mutableStateOf("") }
    var activeDocumentSubject by rememberSaveable { mutableStateOf("") }
    var activeDocumentBranch by rememberSaveable { mutableStateOf("") }
    var activeDocumentSemester by rememberSaveable { mutableStateOf(1) }
    var activeDocumentCategory by rememberSaveable { mutableStateOf("") }

    val navigateToPortal: (ActivePortal) -> Unit = { next ->
        if (portalStack.lastOrNull() != next) {
            portalStack = portalStack + next
        }
    }
    val popPortal: () -> Unit = {
        portalStack = when {
            portalStack.size > 1 -> portalStack.dropLast(1)
            activePortal != homePortal -> listOf(homePortal)
            else -> portalStack
        }
    }

    val openPdf: (String, String) -> Unit = { materialId, title ->
        activePdfId = materialId
        activePdfTitle = title
        activeDocumentFileName = ""
        activeDocumentMimeType = ""
        activeDocumentSubject = ""
        activeDocumentBranch = ""
        activeDocumentSemester = 1
        activeDocumentCategory = ""
        navigateToPortal(ActivePortal.PDF_VIEWER)
    }

    val publishedMaterialsState by studentViewModel.publishedMaterialsState.collectAsStateWithLifecycle()
    val allNotifications by studentViewModel.notifications.collectAsStateWithLifecycle()
    val readDocKeys by remember(authoritativeUid) {
        container.preferencesDataStore.readDocumentUpdateKeysFlow(authoritativeUid)
    }.collectAsStateWithLifecycle(initialValue = emptySet())
    val readNotificationIds by remember(authoritativeUid) {
        container.preferencesDataStore.readNotificationIdsFlow(authoritativeUid)
    }.collectAsStateWithLifecycle(initialValue = emptySet())

    val newlyUpdatedMaterials = remember(publishedMaterialsState, profile) {
        val raw = (publishedMaterialsState as? UiState.Success)?.data.orEmpty()
        raw.filter { RoleGuard.canReadMaterial(profile, it) }.sortByNewlyUpdated(limit = 30)
    }
    val unreadDocsCount = remember(newlyUpdatedMaterials, readDocKeys) {
        newlyUpdatedMaterials.count { it.updateMarkerKey() !in readDocKeys }
    }
    val unreadNotifCount = remember(allNotifications, readNotificationIds) {
        allNotifications.count { it.id !in readNotificationIds }
    }
    val unreadUpdatesCount = unreadDocsCount + unreadNotifCount

    val markDocumentRead: (com.diplomastudyhub.core.model.StudyMaterial) -> Unit = { mat ->
        scope.launch {
            container.preferencesDataStore.markDocumentUpdateRead(
                uid = authoritativeUid,
                docUpdateKey = mat.updateMarkerKey(),
            )
        }
    }
    val markNotificationRead: (com.diplomastudyhub.core.model.AppNotification) -> Unit = { notif ->
        scope.launch {
            container.preferencesDataStore.markNotificationRead(
                uid = authoritativeUid,
                notificationId = notif.id,
            )
        }
    }
    val markAllUpdatesRead: () -> Unit = {
        scope.launch {
            container.preferencesDataStore.markAllUpdatesRead(
                uid = authoritativeUid,
                docUpdateKeys = newlyUpdatedMaterials.map { it.updateMarkerKey() },
                notificationIds = allNotifications.map { it.id },
            )
        }
    }

    val openMaterialDocument: (com.diplomastudyhub.core.model.StudyMaterial) -> Unit = { mat ->
        markDocumentRead(mat)
        activePdfId = mat.id
        activePdfTitle = mat.title
        activeDocumentFileName = mat.fileName
        activeDocumentMimeType = mat.mimeType
        activeDocumentSubject = mat.subjectName
        activeDocumentBranch = mat.branchName
        activeDocumentSemester = mat.semester
        activeDocumentCategory = mat.category
        navigateToPortal(ActivePortal.PDF_VIEWER)
    }

    val openOfflineOrProgressDoc: (String, String, String, String) -> Unit = { id, title, fileName, mime ->
        activePdfId = id
        activePdfTitle = title
        activeDocumentFileName = fileName
        activeDocumentMimeType = mime
        activeDocumentSubject = ""
        activeDocumentBranch = ""
        activeDocumentSemester = 1
        activeDocumentCategory = ""
        navigateToPortal(ActivePortal.PDF_VIEWER)
    }

    when (activePortal) {
        ActivePortal.PDF_VIEWER -> {
            val isStudentReader = profile.parsedRole == UserRole.STUDENT
            SecurePdfViewerScreen(
                materialId = activePdfId,
                documentTitle = activePdfTitle,
                backendClient = container.backendClient,
                onBack = popPortal,
                fileNameHint = activeDocumentFileName,
                mimeTypeHint = activeDocumentMimeType,
                studyCompanionStore = container.studyCompanionStore,
                studentUserId = if (isStudentReader) authoritativeUid else null,
                readingProgressRepository = if (isStudentReader) container.readingProgressRepository else null,
                subjectName = activeDocumentSubject,
                branchName = activeDocumentBranch,
                semester = activeDocumentSemester,
                category = activeDocumentCategory,
                onDocumentOpened = if (isStudentReader) {
                    { openedTitle ->
                        scope.launch {
                            container.userRepository.recordUserActivity(
                                userId = authoritativeUid,
                                documentsReadDelta = 1L,
                                lastReadTitle = openedTitle,
                            )
                        }
                    }
                } else null,
                onReadingMinuteElapsed = if (isStudentReader) {
                    { minutes ->
                        scope.launch {
                            container.userRepository.recordUserActivity(
                                userId = authoritativeUid,
                                readingMinutesDelta = minutes,
                            )
                        }
                    }
                } else null,
            )
        }

        ActivePortal.NOTIFICATIONS -> {
            NotificationCenterScreen(
                notifications = allNotifications,
                newlyUpdatedMaterials = newlyUpdatedMaterials,
                readDocKeys = readDocKeys,
                readNotificationIds = readNotificationIds,
                onOpenMaterial = openPdf,
                onOpenMaterialDocument = openMaterialDocument,
                onMarkDocumentRead = markDocumentRead,
                onMarkNotificationRead = markNotificationRead,
                onMarkAllRead = markAllUpdatesRead,
                onBack = popPortal,
            )
        }

        ActivePortal.STAFF -> {
            if (!RoleGuard.canAccessStaffDashboard(profile)) {
                portalStack = listOf(homePortal)
            } else {
                val staffViewModel: StaffViewModel = viewModel(
                    key = "staff_$authoritativeUid",
                    factory = viewModelFactory {
                        initializer {
                            StaffViewModel(
                                currentUserId = authoritativeUid,
                                catalogRepository = container.catalogRepository,
                                materialRepository = container.materialRepository,
                                staffAdminRepository = container.staffAdminRepository,
                                backendClient = container.backendClient,
                            )
                        }
                    }
                )
                StaffDashboardScreen(
                    user = profile,
                    viewModel = staffViewModel,
                    adminDriveEmail = com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL,
                    maxUploadSizeMb = appConfig.maxUploadSizeMb,
                    onOpenMaterialPdf = openMaterialDocument,
                    onBackToStudentHub = null,
                    onSignOut = handleSignOut,
                    onCheckForUpdates = manualUpdateCheck,
                    themePreference = themePreference,
                    accentPalette = accentPalette,
                    onThemeChange = onThemeChange,
                    onAccentPaletteChange = onAccentPaletteChange,
                    githubRepoSlug = effectiveGithubRepo,
                    newlyUpdatedMaterials = newlyUpdatedMaterials,
                    readDocKeys = readDocKeys,
                    unreadUpdatesCount = unreadUpdatesCount,
                    onOpenNotifications = { navigateToPortal(ActivePortal.NOTIFICATIONS) },
                    onMarkDocumentRead = markDocumentRead,
                    onMarkAllUpdatesRead = markAllUpdatesRead,
                    shareInviteEnabled = appConfig.shareInviteEnabled,
                )
            }
        }

        ActivePortal.ADMIN -> {
            if (!RoleGuard.canAccessAdminDashboard(profile)) {
                portalStack = listOf(homePortal)
            } else {
                val adminViewModel: AdminViewModel = viewModel(
                    key = "admin_$authoritativeUid",
                    factory = viewModelFactory {
                        initializer {
                            AdminViewModel(
                                userRepository = container.userRepository,
                                catalogRepository = container.catalogRepository,
                                materialRepository = container.materialRepository,
                                staffAdminRepository = container.staffAdminRepository,
                                backendClient = container.backendClient,
                                onBackendUrlUpdated = { url -> container.dynamicBackendBaseUrl = url },
                            )
                        }
                    }
                )
                val adminUploadViewModel: StaffViewModel = viewModel(
                    key = "admin_upload_$authoritativeUid",
                    factory = viewModelFactory {
                        initializer {
                            StaffViewModel(
                                currentUserId = authoritativeUid,
                                catalogRepository = container.catalogRepository,
                                materialRepository = container.materialRepository,
                                staffAdminRepository = container.staffAdminRepository,
                                backendClient = container.backendClient,
                            )
                        }
                    }
                )
                AdminDashboardScreen(
                    adminUser = profile,
                    viewModel = adminViewModel,
                    onOpenMaterialPdf = openMaterialDocument,
                    onBackToStudentHub = null,
                    onCheckForUpdates = manualUpdateCheck,
                    staffViewModel = adminUploadViewModel,
                    themePreference = themePreference,
                    accentPalette = accentPalette,
                    onThemeChange = onThemeChange,
                    onAccentPaletteChange = onAccentPaletteChange,
                    onSignOut = handleSignOut,
                    githubRepoSlug = effectiveGithubRepo,
                    newlyUpdatedMaterials = newlyUpdatedMaterials,
                    readDocKeys = readDocKeys,
                    unreadUpdatesCount = unreadUpdatesCount,
                    onOpenNotifications = { navigateToPortal(ActivePortal.NOTIFICATIONS) },
                    onMarkDocumentRead = markDocumentRead,
                    onMarkAllUpdatesRead = markAllUpdatesRead,
                )
            }
        }

        ActivePortal.STUDENT -> {
            StudentShell(
                user = profile,
                viewModel = studentViewModel,
                studyCompanionStore = container.studyCompanionStore,
                readingProgressRepository = container.readingProgressRepository,
                themePreference = themePreference,
                accentPalette = accentPalette,
                availableUpdateRelease = availableUpdateRelease,
                onOpenUpdatePopup = appUpdateViewModel::reopenPopup,
                onCheckForUpdates = manualUpdateCheck,
                onThemeChange = onThemeChange,
                onAccentPaletteChange = onAccentPaletteChange,
                onOpenMaterialPdf = openMaterialDocument,
                onOpenMaterialById = openPdf,
                onOpenDocumentWithMeta = openOfflineOrProgressDoc,
                onOpenNotifications = { navigateToPortal(ActivePortal.NOTIFICATIONS) },
                onOpenStaffPortal = {
                    if (RoleGuard.canAccessStaffDashboard(profile)) navigateToPortal(ActivePortal.STAFF)
                },
                onOpenAdminPortal = {
                    if (RoleGuard.canAccessAdminDashboard(profile)) navigateToPortal(ActivePortal.ADMIN)
                },
                onSignOut = handleSignOut,
                githubRepoSlug = effectiveGithubRepo,
                newlyUpdatedMaterials = newlyUpdatedMaterials,
                readDocKeys = readDocKeys,
                unreadUpdatesCount = unreadUpdatesCount,
                onMarkDocumentRead = markDocumentRead,
                onMarkAllUpdatesRead = markAllUpdatesRead,
                shareInviteEnabled = appConfig.shareInviteEnabled,
            )
        }
    }
}
