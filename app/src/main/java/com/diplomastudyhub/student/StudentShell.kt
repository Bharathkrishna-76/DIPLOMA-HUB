package com.diplomastudyhub.student

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import kotlinx.coroutines.launch
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.ui.PortalMenuAction
import com.diplomastudyhub.core.ui.PortalMenuTab
import com.diplomastudyhub.core.ui.PortalQuickMenuSheet
import com.diplomastudyhub.core.ui.ReferFriendsDialog
import com.diplomastudyhub.data.local.StudyCompanionStore
import com.diplomastudyhub.data.local.StudyInsights
import com.diplomastudyhub.data.repository.ReadingProgressRepository
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.updater.GitHubReleaseInfo
import com.example.BuildConfig

enum class StudentTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    BRANCHES("Branches", Icons.Filled.Category, Icons.Outlined.Category),
    MATERIALS("Library", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    BOOKMARKS("Saved", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
}

@Composable
fun StudentShell(
    user: UserProfile,
    viewModel: StudentViewModel,
    themePreference: ThemePreference,
    accentPalette: AccentPalette = AccentPalette.AURORA,
    availableUpdateRelease: GitHubReleaseInfo? = null,
    onOpenUpdatePopup: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onThemeChange: (ThemePreference) -> Unit,
    onAccentPaletteChange: (AccentPalette) -> Unit = {},
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onOpenMaterialById: (materialId: String, title: String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenStaffPortal: () -> Unit,
    onOpenAdminPortal: () -> Unit,
    onSignOut: () -> Unit,
    studyCompanionStore: StudyCompanionStore? = null,
    readingProgressRepository: ReadingProgressRepository? = null,
    onOpenDocumentWithMeta: ((materialId: String, title: String, fileName: String, mimeType: String) -> Unit)? = null,
    githubRepoSlug: String = BuildConfig.GITHUB_RELEASES_REPO,
    newlyUpdatedMaterials: List<StudyMaterial> = emptyList(),
    readDocKeys: Set<String> = emptySet(),
    unreadUpdatesCount: Int = 0,
    onMarkDocumentRead: (StudyMaterial) -> Unit = {},
    onMarkAllUpdatesRead: () -> Unit = {},
    shareInviteEnabled: Boolean = true,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var tabBackStack by rememberSaveable { mutableStateOf(listOf(StudentTab.HOME)) }
    val activeTab = tabBackStack.lastOrNull() ?: StudentTab.HOME
    var lastHomeBackMs by remember { mutableLongStateOf(0L) }
    var showReferDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickMenu by rememberSaveable { mutableStateOf(false) }
    val snackbarHostState = remember { SnackbarHostState() }

    val navigateToTab: (StudentTab) -> Unit = { target ->
        if (target != activeTab) {
            tabBackStack = if (target == StudentTab.HOME) {
                listOf(StudentTab.HOME)
            } else {
                (tabBackStack.filterNot { it == target } + target).takeLast(6)
            }
        }
    }

    BackHandler {
        when {
            tabBackStack.size > 1 -> tabBackStack = tabBackStack.dropLast(1)
            activeTab != StudentTab.HOME -> tabBackStack = listOf(StudentTab.HOME)
            else -> {
                val now = System.currentTimeMillis()
                if (now - lastHomeBackMs <= 2000L) {
                    (context as? Activity)?.finish()
                } else {
                    lastHomeBackMs = now
                    scope.launch {
                        snackbarHostState.showSnackbar("Press back again to exit")
                    }
                }
            }
        }
    }

    val states by viewModel.states.collectAsStateWithLifecycle()
    val boards by viewModel.boards.collectAsStateWithLifecycle()
    val colleges by viewModel.colleges.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val semesters by viewModel.semesters.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val bookmarkedIds by viewModel.bookmarkedMaterialIds.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val studentUid = user.uid.takeIf { user.parsedRole == com.diplomastudyhub.core.model.UserRole.STUDENT && it.isNotBlank() }

    val offlineEntries by remember(studentUid, studyCompanionStore) {
        if (studentUid != null && studyCompanionStore != null) {
            studyCompanionStore.offlineEntriesFlow(studentUid)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val localReadingProgress by remember(studentUid, studyCompanionStore) {
        if (studentUid != null && studyCompanionStore != null) {
            studyCompanionStore.readingProgressListFlow(studentUid)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val cloudReadingProgress by remember(studentUid, readingProgressRepository) {
        if (studentUid != null && readingProgressRepository != null) {
            readingProgressRepository.observeStudentReadingProgress(studentUid)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    LaunchedEffect(studentUid, cloudReadingProgress) {
        if (studentUid != null && cloudReadingProgress.isNotEmpty()) {
            studyCompanionStore?.mergeSyncedReadingProgress(studentUid, cloudReadingProgress)
        }
    }

    val readingProgressList = remember(localReadingProgress, cloudReadingProgress) {
        val merged = LinkedHashMap<String, com.diplomastudyhub.data.local.ReadingProgressEntry>()
        localReadingProgress.forEach { entry -> merged[entry.materialId] = entry }
        cloudReadingProgress.forEach { remote ->
            val existing = merged[remote.materialId]
            if (existing == null || remote.updatedAtMs >= existing.updatedAtMs) {
                merged[remote.materialId] = remote
            }
        }
        merged.values.sortedByDescending { it.updatedAtMs }
    }

    val documentNotes by remember(studentUid, studyCompanionStore) {
        if (studentUid != null && studyCompanionStore != null) {
            studyCompanionStore.documentNotesFlow(studentUid)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())

    val studyInsights by remember(studentUid, studyCompanionStore) {
        if (studentUid != null && studyCompanionStore != null) {
            studyCompanionStore.studyInsightsFlow(studentUid)
        } else {
            kotlinx.coroutines.flow.flowOf(StudyInsights())
        }
    }.collectAsStateWithLifecycle(initialValue = StudyInsights())

    val visibleBranches = remember(user, branches) {
        RoleGuard.allowedBranchesForStudent(user, branches)
    }

    val filteredMaterialsFlow = remember(
        user.uid,
        user.stateId,
        user.boardId,
        user.collegeId,
        user.role,
        user.allowedBranchIds,
        user.canAccessAllBranches,
    ) {
        viewModel.filteredMaterials(user)
    }
    val filteredMaterialsState by filteredMaterialsFlow.collectAsStateWithLifecycle()

    LaunchedEffect(actionMessage) {
        actionMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.consumeActionMessage()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp
        val density = LocalDensity.current
        val fontScale = density.fontScale
        val isImeVisible = WindowInsets.ime.getBottom(density) > 0
        val showBottomLabels = maxWidth >= 320.dp && fontScale <= 1.25f
        val alwaysShowRailLabels = maxHeight >= 480.dp && fontScale <= 1.25f

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !isImeVisible) {
                    FloatingPillNavBar(
                        activeTab = activeTab,
                        bookmarkCount = bookmarks.size,
                        showLabels = showBottomLabels,
                        onSelectTab = navigateToTab,
                    )
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(LocalDesignGradients.current.surfaceGlow)
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        windowInsets = WindowInsets(0, 0, 0, 0),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState())
                                .padding(vertical = 8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            StudentTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { navigateToTab(tab) },
                                    alwaysShowLabel = alwaysShowRailLabels,
                                    icon = {
                                        if (tab == StudentTab.BOOKMARKS && bookmarks.isNotEmpty()) {
                                            BadgedBox(badge = { Badge { Text("${bookmarks.size.coerceAtMost(99)}") } }) {
                                                Icon(
                                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                    contentDescription = tab.label,
                                                )
                                            }
                                        } else {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label,
                                            )
                                        }
                                    },
                                    label = {
                                        Text(
                                            text = tab.label,
                                            maxLines = 1,
                                            softWrap = false,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    modifier = Modifier.testTag("student_rail_${tab.name.lowercase()}"),
                                )
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        StudentTab.HOME -> StudentHomeScreen(
                            user = user,
                            branches = visibleBranches,
                            boards = boards,
                            colleges = colleges,
                            semesters = semesters,
                            customCategories = categories,
                            materialsState = filteredMaterialsState,
                            bookmarkedIds = bookmarkedIds,
                            notifications = notifications,
                            selectedSemester = filterState.semester,
                            searchQuery = filterState.query,
                            availableUpdateRelease = availableUpdateRelease,
                            recentReading = readingProgressList.firstOrNull(),
                            studyInsights = studyInsights,
                            offlineLockerCount = offlineEntries.size,
                            onResumeReading = { entry ->
                                if (onOpenDocumentWithMeta != null) {
                                    onOpenDocumentWithMeta(entry.materialId, entry.title, entry.fileName, entry.mimeType)
                                } else {
                                    onOpenMaterialById(entry.materialId, entry.title)
                                }
                            },
                            onFocusSessionCompleted = { minutes ->
                                scope.launch {
                                    studentUid?.let { uid ->
                                        studyCompanionStore?.recordFocusSession(uid, minutes)
                                    }
                                    snackbarHostState.showSnackbar("Focus session complete (+${minutes}m)!")
                                }
                            },
                            onSelectCategoryCode = { code ->
                                viewModel.selectCategoryCode(code)
                                navigateToTab(StudentTab.MATERIALS)
                            },
                            onOpenUpdatePopup = onOpenUpdatePopup,
                            onSearchQueryChange = viewModel::updateQuery,
                            onSearchSubmit = { navigateToTab(StudentTab.MATERIALS) },
                            onSelectSemester = viewModel::selectSemesterFilter,
                            onSelectCategory = { category ->
                                viewModel.selectCategoryFilter(category)
                                navigateToTab(StudentTab.MATERIALS)
                            },
                            onOpenBranch = { branchId ->
                                viewModel.selectBranchFilter(branchId)
                                navigateToTab(StudentTab.MATERIALS)
                            },
                            onOpenAllMaterials = { navigateToTab(StudentTab.MATERIALS) },
                            onOpenMaterialPdf = onOpenMaterialPdf,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onOpenNotifications = onOpenNotifications,
                            onRetry = {
                                viewModel.clearFilters()
                                viewModel.refreshCatalogAndMaterials()
                            },
                            githubRepoSlug = githubRepoSlug,
                            onOpenReferFriends = { if (shareInviteEnabled) showReferDialog = true },
                            onOpenQuickMenu = { showQuickMenu = true },
                            onShareFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                            newlyUpdatedMaterials = newlyUpdatedMaterials,
                            readDocKeys = readDocKeys,
                            unreadUpdatesCount = unreadUpdatesCount,
                            onMarkDocumentRead = onMarkDocumentRead,
                            onMarkAllUpdatesRead = onMarkAllUpdatesRead,
                            shareInviteEnabled = shareInviteEnabled,
                        )

                        StudentTab.BRANCHES -> StudentBranchesScreen(
                            branches = visibleBranches,
                            subjects = subjects,
                            semesters = semesters,
                            onSelectSubjectMaterials = { branchId, sem, subId ->
                                viewModel.selectBranchFilter(branchId)
                                viewModel.selectSemesterFilter(sem)
                                viewModel.selectSubjectFilter(subId)
                                navigateToTab(StudentTab.MATERIALS)
                            },
                            onSelectBranchMaterials = { branchId, sem ->
                                viewModel.selectBranchFilter(branchId)
                                viewModel.selectSemesterFilter(sem)
                                navigateToTab(StudentTab.MATERIALS)
                            },
                        )

                        StudentTab.MATERIALS -> StudentMaterialsScreen(
                            materialsState = filteredMaterialsState,
                            filterState = filterState,
                            branches = visibleBranches,
                            subjects = subjects,
                            boards = boards,
                            colleges = colleges,
                            semesters = semesters,
                            customCategories = categories,
                            bookmarkedIds = bookmarkedIds,
                            onQueryChange = viewModel::updateQuery,
                            onBranchSelect = viewModel::selectBranchFilter,
                            onSemesterSelect = viewModel::selectSemesterFilter,
                            onSubjectSelect = viewModel::selectSubjectFilter,
                            onCategorySelect = viewModel::selectCategoryFilter,
                            onCategoryCodeSelect = viewModel::selectCategoryCode,
                            onBoardSelect = viewModel::selectBoardFilter,
                            onCollegeSelect = viewModel::selectCollegeFilter,
                            onClearFilters = viewModel::clearFilters,
                            onOpenMaterialPdf = onOpenMaterialPdf,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onRetry = {
                                viewModel.clearFilters()
                                viewModel.refreshCatalogAndMaterials()
                            },
                        )

                        StudentTab.BOOKMARKS -> StudentBookmarksScreen(
                            bookmarks = bookmarks,
                            offlineEntries = offlineEntries,
                            documentNotes = documentNotes,
                            onOpenMaterialById = onOpenMaterialById,
                            onOpenOfflineEntry = { entry ->
                                if (onOpenDocumentWithMeta != null) {
                                    onOpenDocumentWithMeta(entry.materialId, entry.title, entry.fileName, entry.mimeType)
                                } else {
                                    onOpenMaterialById(entry.materialId, entry.title)
                                }
                            },
                            onRemoveOfflineEntry = { materialId ->
                                scope.launch {
                                    studentUid?.let { uid ->
                                        studyCompanionStore?.removeFromOfflineLocker(uid, materialId)
                                    }
                                    snackbarHostState.showSnackbar("Removed from Offline Locker")
                                }
                            },
                            onDeleteDocumentNote = { materialId ->
                                scope.launch {
                                    studentUid?.let { uid ->
                                        studyCompanionStore?.deleteDocumentNote(uid, materialId)
                                    }
                                    snackbarHostState.showSnackbar("Study note deleted")
                                }
                            },
                            onRemoveBookmark = viewModel::removeBookmark,
                            onBrowseMaterials = { navigateToTab(StudentTab.MATERIALS) },
                        )

                        StudentTab.PROFILE -> StudentProfileScreen(
                            user = user,
                            states = states,
                            boards = boards,
                            colleges = colleges,
                            branches = visibleBranches,
                            semesters = semesters,
                            themePreference = themePreference,
                            accentPalette = accentPalette,
                            isSaving = isSavingProfile,
                            availableUpdateRelease = availableUpdateRelease,
                            onOpenUpdatePopup = onOpenUpdatePopup,
                            onCheckForUpdates = onCheckForUpdates,
                            onSavePreferences = { name, stateId, boardId, collegeId, branchId, sem ->
                                viewModel.updateAcademicPreferences(
                                    displayName = name,
                                    stateId = stateId,
                                    boardId = boardId,
                                    collegeId = collegeId,
                                    branchId = branchId,
                                    semester = sem,
                                )
                            },
                            onSaveDetailedProfile = { name, mobile, collegeId, collegeName, branchId, courseName, sem ->
                                viewModel.updateAcademicPreferences(
                                    displayName = name,
                                    stateId = "",
                                    boardId = "",
                                    collegeId = collegeId,
                                    branchId = branchId,
                                    semester = sem,
                                    mobileNumber = mobile,
                                    collegeName = collegeName,
                                    courseName = courseName,
                                )
                            },
                            onThemeChange = onThemeChange,
                            onAccentPaletteChange = onAccentPaletteChange,
                            onOpenNotifications = onOpenNotifications,
                            onOpenStaffPortal = onOpenStaffPortal,
                            onOpenAdminPortal = onOpenAdminPortal,
                            onSignOut = onSignOut,
                            githubRepoSlug = githubRepoSlug,
                            onOpenReferFriends = { if (shareInviteEnabled) showReferDialog = true },
                            onShareFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                            shareInviteEnabled = shareInviteEnabled,
                        )
                    }
                }
            }
        }
    }

    if (showQuickMenu) {
        PortalQuickMenuSheet(
            userName = user.displayName.ifBlank { "Student" },
            userEmail = user.email,
            roleBadgeText = "STUDENT",
            roleBadgeColor = IndigoScale.S600,
            tabs = StudentTab.entries.map { tab ->
                PortalMenuTab(
                    label = tab.label,
                    icon = tab.selectedIcon,
                    selected = activeTab == tab,
                    badgeCount = if (tab == StudentTab.BOOKMARKS) bookmarks.size else 0,
                    onClick = { navigateToTab(tab) },
                )
            },
            actions = buildList {
                add(
                    PortalMenuAction(
                        title = "Newly Updated Docs & Alerts",
                        subtitle = "See newly added study notes & mark read",
                        icon = Icons.Filled.Notifications,
                        accentColor = IndigoScale.S600,
                        badgeText = if (unreadUpdatesCount > 0) "$unreadUpdatesCount New" else null,
                        onClick = onOpenNotifications,
                    )
                )
                if (shareInviteEnabled) {
                    add(
                        PortalMenuAction(
                            title = "Refer Friends",
                            subtitle = "Invite classmates via WhatsApp, Telegram or link",
                            icon = Icons.Filled.Share,
                            accentColor = EmeraldScale.S600,
                            testTag = "home_refer_friends_button",
                            onClick = { showReferDialog = true },
                        )
                    )
                }
                add(
                    PortalMenuAction(
                        title = "Check for App Updates",
                        subtitle = "Check for the latest verified APK release",
                        icon = Icons.Filled.SystemUpdate,
                        accentColor = CyanScale.S600,
                        onClick = onCheckForUpdates,
                    )
                )
            },
            onSignOut = onSignOut,
            signOutTestTag = "student_menu_sign_out",
            onDismiss = { showQuickMenu = false },
        )
    }

    if (showReferDialog && shareInviteEnabled) {
        val branchLabel = remember(visibleBranches, user.branchId, user.courseName) {
            user.courseName.takeIf { it.isNotBlank() }
                ?: visibleBranches.firstOrNull { it.id == user.branchId }?.name.orEmpty()
        }
        ReferFriendsDialog(
            user = user,
            githubRepoSlug = githubRepoSlug,
            branchLabel = branchLabel,
            onDismiss = { showReferDialog = false },
            onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        )
    }
}

@Composable
private fun FloatingPillNavBar(
    activeTab: StudentTab,
    bookmarkCount: Int,
    showLabels: Boolean,
    onSelectTab: (StudentTab) -> Unit,
) {
    val gradients = LocalDesignGradients.current
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 8.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        val isCompactWidth = maxWidth < 360.dp
        val activePillHorizontalPadding = if (isCompactWidth) 10.dp else 14.dp
        val labelFontSize = if (isCompactWidth) 10.sp else 11.sp

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 560.dp)
                .shadow(
                    elevation = 10.dp,
                    shape = RoundedCornerShape(24.dp),
                    ambientColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                    spotColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                )
                .clip(RoundedCornerShape(24.dp))
                .background(gradients.glassSurface)
                .border(1.dp, gradients.cardBorder, RoundedCornerShape(24.dp))
                .padding(horizontal = 4.dp, vertical = 5.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            StudentTab.entries.forEach { tab ->
                val selected = activeTab == tab
                val scale by animateFloatAsState(
                    targetValue = if (selected) 1.02f else 1f,
                    animationSpec = spring(stiffness = Spring.StiffnessMedium),
                    label = "nav_scale_${tab.name}",
                )
                val labelColor by animateColorAsState(
                    targetValue = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    animationSpec = tween(200),
                    label = "nav_color_${tab.name}",
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .scale(scale)
                        .clip(RoundedCornerShape(18.dp))
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = ripple(color = MaterialTheme.colorScheme.primary),
                            onClick = { onSelectTab(tab) },
                        )
                        .padding(horizontal = 2.dp, vertical = 4.dp)
                        .testTag("student_nav_${tab.name.lowercase()}"),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .then(
                                if (selected) Modifier.background(gradients.primaryButton)
                                else Modifier
                            )
                            .padding(horizontal = activePillHorizontalPadding, vertical = 4.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        val iconTint = if (selected) Color.White else MaterialTheme.colorScheme.onSurfaceVariant
                        if (tab == StudentTab.BOOKMARKS && bookmarkCount > 0) {
                            BadgedBox(
                                badge = {
                                    Badge { Text("${bookmarkCount.coerceAtMost(99)}") }
                                }
                            ) {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = iconTint,
                                    modifier = Modifier.size(20.dp),
                                )
                            }
                        } else {
                            Icon(
                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                contentDescription = tab.label,
                                tint = iconTint,
                                modifier = Modifier.size(20.dp),
                            )
                        }
                    }
                    if (showLabels) {
                        Text(
                            text = tab.label,
                            style = MaterialTheme.typography.labelSmall,
                            fontSize = labelFontSize,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = labelColor,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(top = 2.dp),
                        )
                    }
                }
            }
        }
    }
}
