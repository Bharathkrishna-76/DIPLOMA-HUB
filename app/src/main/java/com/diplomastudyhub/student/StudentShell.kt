package com.diplomastudyhub.student

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.outlined.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.Category
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.updater.GitHubReleaseInfo

enum class StudentTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home),
    BRANCHES("Branches", Icons.Filled.Category, Icons.Outlined.Category),
    MATERIALS("Materials", Icons.AutoMirrored.Filled.MenuBook, Icons.AutoMirrored.Outlined.MenuBook),
    BOOKMARKS("Bookmarks", Icons.Filled.Bookmark, Icons.Outlined.BookmarkBorder),
    PROFILE("Profile", Icons.Filled.Person, Icons.Outlined.Person),
}

@Composable
fun StudentShell(
    user: UserProfile,
    viewModel: StudentViewModel,
    themePreference: ThemePreference,
    availableUpdateRelease: GitHubReleaseInfo? = null,
    onOpenUpdatePopup: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onThemeChange: (ThemePreference) -> Unit,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onOpenMaterialById: (materialId: String, title: String) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenStaffPortal: () -> Unit,
    onOpenAdminPortal: () -> Unit,
    onSignOut: () -> Unit,
) {
    var activeTab by rememberSaveable { mutableStateOf(StudentTab.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    val states by viewModel.states.collectAsStateWithLifecycle()
    val boards by viewModel.boards.collectAsStateWithLifecycle()
    val colleges by viewModel.colleges.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val filterState by viewModel.filterState.collectAsStateWithLifecycle()
    val bookmarks by viewModel.bookmarks.collectAsStateWithLifecycle()
    val bookmarkedIds by viewModel.bookmarkedMaterialIds.collectAsStateWithLifecycle()
    val notifications by viewModel.notifications.collectAsStateWithLifecycle()
    val isSavingProfile by viewModel.isSavingProfile.collectAsStateWithLifecycle()
    val actionMessage by viewModel.actionMessage.collectAsStateWithLifecycle()

    val filteredMaterialsFlow = remember(user.uid, user.stateId, user.boardId, user.collegeId, user.role) {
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
        val fontScale = LocalDensity.current.fontScale
        val alwaysShowBottomLabels = maxWidth >= 360.dp && fontScale <= 1.2f
        val alwaysShowRailLabels = maxHeight >= 480.dp && fontScale <= 1.25f

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(windowInsets = WindowInsets.navigationBars) {
                        StudentTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                alwaysShowLabel = alwaysShowBottomLabels,
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                    )
                                },
                                label = {
                                    Text(
                                        text = tab.label,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                                modifier = Modifier.testTag("student_nav_${tab.name.lowercase()}"),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(windowInsets = WindowInsets(0, 0, 0, 0)) {
                        Column(
                            modifier = Modifier
                                .fillMaxHeight()
                                .verticalScroll(rememberScrollState()),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            StudentTab.entries.forEach { tab ->
                                val selected = activeTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { activeTab = tab },
                                    alwaysShowLabel = alwaysShowRailLabels,
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label,
                                        )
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
                            branches = branches,
                            boards = boards,
                            colleges = colleges,
                            materialsState = filteredMaterialsState,
                            bookmarkedIds = bookmarkedIds,
                            notifications = notifications,
                            selectedSemester = filterState.semester,
                            searchQuery = filterState.query,
                            availableUpdateRelease = availableUpdateRelease,
                            onOpenUpdatePopup = onOpenUpdatePopup,
                            onSearchQueryChange = viewModel::updateQuery,
                            onSearchSubmit = { activeTab = StudentTab.MATERIALS },
                            onSelectSemester = viewModel::selectSemesterFilter,
                            onOpenBranch = { branchId ->
                                viewModel.selectBranchFilter(branchId)
                                activeTab = StudentTab.MATERIALS
                            },
                            onOpenAllMaterials = { activeTab = StudentTab.MATERIALS },
                            onOpenMaterialPdf = onOpenMaterialPdf,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onOpenNotifications = onOpenNotifications,
                            onRetry = viewModel::clearFilters,
                        )

                        StudentTab.BRANCHES -> StudentBranchesScreen(
                            branches = branches,
                            subjects = subjects,
                            onSelectSubjectMaterials = { branchId, sem, subId ->
                                viewModel.selectBranchFilter(branchId)
                                viewModel.selectSemesterFilter(sem)
                                viewModel.selectSubjectFilter(subId)
                                activeTab = StudentTab.MATERIALS
                            },
                            onSelectBranchMaterials = { branchId, sem ->
                                viewModel.selectBranchFilter(branchId)
                                viewModel.selectSemesterFilter(sem)
                                activeTab = StudentTab.MATERIALS
                            },
                        )

                        StudentTab.MATERIALS -> StudentMaterialsScreen(
                            materialsState = filteredMaterialsState,
                            filterState = filterState,
                            branches = branches,
                            subjects = subjects,
                            boards = boards,
                            colleges = colleges,
                            bookmarkedIds = bookmarkedIds,
                            onQueryChange = viewModel::updateQuery,
                            onBranchSelect = viewModel::selectBranchFilter,
                            onSemesterSelect = viewModel::selectSemesterFilter,
                            onSubjectSelect = viewModel::selectSubjectFilter,
                            onCategorySelect = viewModel::selectCategoryFilter,
                            onBoardSelect = viewModel::selectBoardFilter,
                            onCollegeSelect = viewModel::selectCollegeFilter,
                            onClearFilters = viewModel::clearFilters,
                            onOpenMaterialPdf = onOpenMaterialPdf,
                            onToggleBookmark = viewModel::toggleBookmark,
                            onRetry = viewModel::clearFilters,
                        )

                        StudentTab.BOOKMARKS -> StudentBookmarksScreen(
                            bookmarks = bookmarks,
                            onOpenMaterialById = onOpenMaterialById,
                            onRemoveBookmark = viewModel::removeBookmark,
                            onBrowseMaterials = { activeTab = StudentTab.MATERIALS },
                        )

                        StudentTab.PROFILE -> StudentProfileScreen(
                            user = user,
                            states = states,
                            boards = boards,
                            colleges = colleges,
                            branches = branches,
                            themePreference = themePreference,
                            isSaving = isSavingProfile,
                            availableUpdateRelease = availableUpdateRelease,
                            onOpenUpdatePopup = onOpenUpdatePopup,
                            onCheckForUpdates = onCheckForUpdates,
                            onSavePreferences = viewModel::updateAcademicPreferences,
                            onThemeChange = onThemeChange,
                            onOpenNotifications = onOpenNotifications,
                            onOpenStaffPortal = onOpenStaffPortal,
                            onOpenAdminPortal = onOpenAdminPortal,
                            onSignOut = onSignOut,
                        )
                    }
                }
            }
        }
    }
}
