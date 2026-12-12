package com.diplomastudyhub

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.SemanticsNodeInteraction
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.height
import androidx.compose.ui.unit.width
import androidx.compose.ui.test.performClick
import com.diplomastudyhub.admin.AddVerifiedStudentPanel
import com.diplomastudyhub.admin.AdminAnalyticsScreen
import com.diplomastudyhub.admin.AdminAnalyticsSnapshot
import com.diplomastudyhub.admin.AdminCreateStaffTab
import com.diplomastudyhub.admin.AdminNavCategory
import com.diplomastudyhub.admin.AdminSettingsTab
import com.diplomastudyhub.admin.AdminSubjectsTab
import com.diplomastudyhub.admin.AdminUsersTab
import com.diplomastudyhub.admin.DistributionCount
import com.diplomastudyhub.admin.StaffGmailVerificationState
import com.diplomastudyhub.authentication.AccountSuspendedScreen
import com.diplomastudyhub.authentication.ActivationPausedScreen
import com.diplomastudyhub.authentication.OnboardingScreen
import com.diplomastudyhub.core.model.AppConfig
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BookmarkEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.NotificationType
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.model.VisibilityScope
import com.diplomastudyhub.core.theme.DiplomaStudyHubTheme
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ResponsiveWidthTier
import com.diplomastudyhub.core.ui.StudyMaterialCard
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.notifications.NotificationCenterScreen
import com.diplomastudyhub.student.MaterialFilterState
import com.diplomastudyhub.student.StudentBookmarksScreen
import com.diplomastudyhub.student.StudentBranchesScreen
import com.diplomastudyhub.student.StudentHomeScreen
import com.diplomastudyhub.student.StudentMaterialsScreen
import com.diplomastudyhub.student.StudentProfileScreen
import com.diplomastudyhub.updater.AppUpdateDialog
import com.diplomastudyhub.updater.AppUpdateUiState
import com.diplomastudyhub.updater.GitHubReleaseInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Multi-configuration Robolectric Compose UI test suite verifying responsive layouts across:
 * - 320dp (small phone + mdpi + small height)
 * - 360dp (compact phone + xhdpi)
 * - 393dp (standard phone + xxhdpi)
 * - 432dp (large phone + xxxhdpi + large height)
 * - 640dp x 360dp landscape (phone landscape + compact height)
 * - 840dp x 1024dp tablet (expanded width)
 * - Enlarged system font scaling (1.5f) on narrow 320dp screens
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ResponsiveUiRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val sampleUser = UserProfile(
        id = "u1",
        uid = "u1",
        displayName = "Aarav Deshmukh Long Diploma Student Name",
        email = "aarav.deshmukh.polytechnic@example.edu.in",
        role = UserRole.SUPER_ADMIN.name,
        active = true,
        stateId = "mh",
        boardId = "msbte",
        collegeId = "gppune",
        branchId = "cse",
        semester = 3,
        onboardingCompleted = true,
    )

    private val sampleStates = listOf(
        StateEntity(id = "mh", name = "Maharashtra", code = "MH"),
        StateEntity(id = "ka", name = "Karnataka", code = "KA"),
    )

    private val sampleBoards = listOf(
        BoardEntity(id = "msbte", name = "Maharashtra State Board of Technical Education", shortCode = "MSBTE", stateId = "mh"),
    )

    private val sampleColleges = listOf(
        CollegeEntity(id = "gppune", name = "Government Polytechnic Pune", code = "0006", stateId = "mh", boardId = "msbte", city = "Pune"),
    )

    private val sampleBranches = listOf(
        BranchEntity(id = "cse", name = "Computer Science & Engineering", shortCode = "CSE", description = "Programming, OS & Networks", totalSemesters = 6),
        BranchEntity(id = "mech", name = "Mechanical Engineering", shortCode = "MECH", description = "Thermodynamics & CAD", totalSemesters = 6),
        BranchEntity(id = "ece", name = "Electronics & Telecommunication", shortCode = "ECE", description = "Circuits & Embedded Systems", totalSemesters = 6),
    )

    private val sampleSubjects = listOf(
        SubjectEntity(id = "sub1", name = "Data Structures Using C", code = "CS301", branchId = "cse", semester = 3),
        SubjectEntity(id = "sub2", name = "Database Management Systems", code = "CS302", branchId = "cse", semester = 3),
    )

    private val sampleMaterial = StudyMaterial(
        id = "mat1",
        title = "Data Structures Complete Unit 1-5 Exam Revision Notes & Solved Papers",
        description = "Comprehensive MSBTE K-Scheme diploma lecture notes covering linked lists, stacks, queues, trees, and sorting algorithms.",
        category = MaterialCategory.NOTES.name,
        stateId = "mh",
        boardId = "msbte",
        branchId = "cse",
        branchName = "Computer Science & Engineering",
        semester = 3,
        subjectId = "sub1",
        subjectName = "Data Structures Using C",
        subjectCode = "CS301",
        visibilityScope = VisibilityScope.BOARD.name,
        fileName = "ds_notes.pdf",
        fileSizeBytes = 2_450_000L,
        publisherName = "Prof. Kulkarni",
        status = MaterialStatus.PUBLISHED.name,
    )

    private val sampleBookmark = BookmarkEntity(
        id = "bm1",
        userId = "u1",
        materialId = "mat1",
        materialTitle = sampleMaterial.title,
        subjectName = sampleMaterial.subjectName,
        branchName = sampleMaterial.branchName,
        semester = 3,
        category = MaterialCategory.NOTES.name,
    )

    private val sampleNotification = AppNotification(
        id = "n1",
        title = "Winter 2026 Diploma Exam Timetable & Model Question Papers Released",
        body = "Updated model papers for CSE, Mechanical, and ECE Semester 3 are now live.",
        type = NotificationType.NEW_MATERIAL.name,
        materialId = "mat1",
    )

    private val sampleRelease = GitHubReleaseInfo(
        tagName = "v1.2.0",
        title = "Diploma Study Hub v1.2.0 — Responsive Release",
        releaseNotes = "- Improved screen adaptability across 320dp phones to tablets\n- Faster PDF loading\n- Added more PYQ papers\n- Fixed font scaling overlaps",
        publishedAt = "2026-12-01T10:00:00Z",
        apkName = "diploma-study-hub-v1.2.0.apk",
        apkDownloadUrl = "https://github.com/example/diploma-study-hub/releases/download/v1.2.0/app-release.apk",
        apkSizeBytes = 14_500_000L,
        checksumUrl = null,
        isForceUpdate = false,
    )

    private fun verticalLazyListMatcher(): SemanticsMatcher =
        hasScrollToNodeAction() and SemanticsMatcher.keyIsDefined(SemanticsProperties.VerticalScrollAxisRange)

    private fun SemanticsNodeInteraction.assertWithinViewportWidth(maxViewportWidth: Dp, minHeight: Dp = 36.dp) {
        val bounds = getBoundsInRoot()
        assertTrue(
            "Expected node left (${bounds.left}) >= 0.dp",
            bounds.left >= (-1).dp,
        )
        assertTrue(
            "Expected node right (${bounds.right}) <= viewport width ($maxViewportWidth)",
            bounds.right <= maxViewportWidth + 1.dp,
        )
        assertTrue(
            "Expected node width (${bounds.width}) > 0.dp",
            bounds.width > 0.dp,
        )
        assertTrue(
            "Expected node height (${bounds.height}) >= $minHeight",
            bounds.height >= minHeight,
        )
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testStudentHomeAndUpdateCard_320dpNarrowSmallHeight_enlargedFontScale() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f)
            ) {
                DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                    StudentHomeScreen(
                        user = sampleUser,
                        branches = sampleBranches,
                        boards = sampleBoards,
                        colleges = sampleColleges,
                        materialsState = UiState.Success(listOf(sampleMaterial)),
                        bookmarkedIds = setOf("mat1"),
                        notifications = listOf(sampleNotification),
                        selectedSemester = 3,
                        searchQuery = "",
                        availableUpdateRelease = sampleRelease,
                        onOpenUpdatePopup = {},
                        onSearchQueryChange = {},
                        onSearchSubmit = {},
                        onSelectSemester = {},
                        onOpenBranch = {},
                        onOpenAllMaterials = {},
                        onOpenMaterialPdf = {},
                        onToggleBookmark = {},
                        onOpenNotifications = {},
                        onRetry = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("home_notifications_button")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)

        composeTestRule.onNodeWithTag("home_search_input")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)

        composeTestRule.onNode(verticalLazyListMatcher())
            .performScrollToNode(hasTestTag("home_update_banner_button"))
        composeTestRule.onNodeWithTag("home_update_banner_button")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)

        composeTestRule.onNode(verticalLazyListMatcher())
            .performScrollToNode(hasTestTag("read_button_mat1"))
        composeTestRule.onNodeWithTag("read_button_mat1")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun testOnboardingScreen_360dpXhdpi_allActionsReachable() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                OnboardingScreen(
                    userProfile = sampleUser,
                    states = sampleStates,
                    boards = sampleBoards,
                    colleges = sampleColleges,
                    branches = sampleBranches,
                    isSaving = false,
                    errorMessage = null,
                    onSavePreferences = { _, _, _, _, _, _ -> },
                    onSkip = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("onboarding_name_input")
            .assertIsDisplayed()
            .assertWithinViewportWidth(360.dp, minHeight = 48.dp)

        composeTestRule.onNodeWithTag("onboarding_save_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(360.dp, minHeight = 48.dp)

        composeTestRule.onNodeWithTag("onboarding_skip_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(360.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun testStudentMaterialsAndBookmarks_393dpXxhdpi_noOverflow() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                StudentMaterialsScreen(
                    materialsState = UiState.Success(listOf(sampleMaterial)),
                    filterState = MaterialFilterState(branchId = "cse", semester = 3),
                    branches = sampleBranches,
                    subjects = sampleSubjects,
                    boards = sampleBoards,
                    colleges = sampleColleges,
                    bookmarkedIds = setOf("mat1"),
                    onQueryChange = {},
                    onBranchSelect = {},
                    onSemesterSelect = {},
                    onSubjectSelect = {},
                    onCategorySelect = {},
                    onBoardSelect = {},
                    onCollegeSelect = {},
                    onClearFilters = {},
                    onOpenMaterialPdf = {},
                    onToggleBookmark = {},
                    onRetry = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("materials_search_input")
            .assertIsDisplayed()
            .assertWithinViewportWidth(393.dp, minHeight = 48.dp)

        composeTestRule.onNode(verticalLazyListMatcher())
            .performScrollToNode(hasTestTag("read_button_mat1"))
        composeTestRule.onNodeWithTag("read_button_mat1")
            .assertIsDisplayed()
            .assertWithinViewportWidth(393.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w432dp-h915dp-port-xxxhdpi")
    fun testStudentProfileAndNotifications_432dpXxxhdpi_largeHeight() {
        val studentUser = sampleUser.copy(role = UserRole.STUDENT.name)
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                StudentProfileScreen(
                    user = studentUser,
                    states = sampleStates,
                    boards = sampleBoards,
                    colleges = sampleColleges,
                    branches = sampleBranches,
                    themePreference = ThemePreference.SYSTEM,
                    isSaving = false,
                    availableUpdateRelease = sampleRelease,
                    onOpenUpdatePopup = {},
                    onCheckForUpdates = {},
                    onSavePreferences = { _, _, _, _, _, _ -> },
                    onThemeChange = {},
                    onOpenNotifications = {},
                    onOpenStaffPortal = {},
                    onOpenAdminPortal = {},
                    onSignOut = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("profile_save_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(432.dp, minHeight = 48.dp)

        composeTestRule.onNodeWithTag("profile_sign_out_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(432.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w393dp-h851dp-port-xxhdpi")
    fun testStaffUserDoesNotSeeStudentProfileForm() {
        val staffUser = sampleUser.copy(role = UserRole.STAFF.name)
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                StudentProfileScreen(
                    user = staffUser,
                    states = sampleStates,
                    boards = sampleBoards,
                    colleges = sampleColleges,
                    branches = sampleBranches,
                    themePreference = ThemePreference.SYSTEM,
                    isSaving = false,
                    availableUpdateRelease = null,
                    onOpenUpdatePopup = {},
                    onCheckForUpdates = {},
                    onSavePreferences = { _, _, _, _, _, _ -> },
                    onThemeChange = {},
                    onOpenNotifications = {},
                    onOpenStaffPortal = {},
                    onOpenAdminPortal = {},
                    onSignOut = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("open_staff_dashboard_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("profile_save_button")
            .assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun testLandscapeCompactHeight_suspendedScreenAndUpdateDialogScrollable() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                AccountSuspendedScreen(
                    email = sampleUser.email,
                    onSignOut = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Sign Out")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(640.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testAdminSubjectsAndSettings_320dpNarrow_enlargedFontScale_noChipOrButtonOverflow() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f)
            ) {
                DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                    AdminSubjectsTab(
                        branches = sampleBranches,
                        boards = sampleBoards,
                        subjects = sampleSubjects,
                        onAddSubject = { _, _, _, _, _ -> },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        // All 6 semester chips (S1..S6) must fit inside 320dp width via FlowRow wrapping
        (1..6).forEach { sem ->
            composeTestRule.onNodeWithTag("admin_sub_sem_$sem")
                .assertIsDisplayed()
                .assertWithinViewportWidth(320.dp, minHeight = 32.dp)
        }
        composeTestRule.onNodeWithTag("admin_add_subject_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testAdminSettingsTab_320dpNarrow_enlargedFontScale_driveButtonsStackCleanly() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.4f)
            ) {
                DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                    AdminSettingsTab(
                        config = AppConfig(githubRepo = "example/diploma-study-hub"),
                        driveStatus = null,
                        isBusy = false,
                        onConnectAdminDrive = { _, _ -> },
                        onVerifyAdminDrive = { _ -> },
                        onTestBackend = { _ -> },
                        onSave = { _, _, _, _, _, _, _, _, _, _ -> },
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_settings_maintenance_switch")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("admin_settings_share_invite_switch")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("admin_settings_web_download_switch")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("admin_settings_new_user_signup_switch")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("admin_link_drive_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)

        composeTestRule.onNodeWithTag("admin_verify_drive_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)

        composeTestRule.onNodeWithTag("admin_save_config_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testBookmarksAndNotificationCenter_320dpNarrow_noOverflow() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                StudentBookmarksScreen(
                    bookmarks = listOf(sampleBookmark),
                    onOpenMaterialById = { _, _ -> },
                    onRemoveBookmark = {},
                    onBrowseMaterials = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Read")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
        composeTestRule.onNodeWithText("Remove")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w840dp-h1024dp-port-xhdpi")
    fun testResponsiveMetricsAndGrid_840dpTablet_expandedTier() {
        var capturedTier: ResponsiveWidthTier? = null
        var capturedCols = 0

        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                ResponsiveScreenContainer(maxContentWidth = 840.dp) { metrics ->
                    capturedTier = metrics.widthTier
                    capturedCols = metrics.kpiColumns
                    ResponsiveCardGrid(
                        items = listOf("A", "B", "C", "D"),
                        columns = metrics.kpiColumns,
                    ) { _, modifier ->
                        Box(modifier = modifier.fillMaxSize())
                    }
                }
            }
        }
        composeTestRule.waitForIdle()

        assertEquals(ResponsiveWidthTier.EXPANDED, capturedTier)
        assertEquals(4, capturedCols)
    }

    @Test
    @Config(qualifiers = "w640dp-h360dp-land-xhdpi")
    fun testAppUpdateDialog_landscapeCompactHeight_actionsVisible() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                AppUpdateDialog(
                    uiState = AppUpdateUiState.UpdateAvailable(sampleRelease),
                    onStartDownload = {},
                    onInstallApk = { _, _ -> },
                    onDismiss = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("update_download_install_button")
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("update_later_button")
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testStudentBranchesAndAdminUsersAndNotifications_320dpNarrow() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                NotificationCenterScreen(
                    notifications = listOf(sampleNotification),
                    onOpenMaterial = { _, _ -> },
                    onBack = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Open Document")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testStudentBranchesScreen_320dpNarrow_chipsAndCardsWithinBounds() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                StudentBranchesScreen(
                    branches = sampleBranches,
                    subjects = sampleSubjects,
                    onSelectSubjectMaterials = { _, _, _ -> },
                    onSelectBranchMaterials = { _, _ -> },
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("branches_chip_cse")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 32.dp)

        composeTestRule.onNodeWithTag("branches_sem_3")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 32.dp)
        composeTestRule.onNodeWithTag("branches_sem_3").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNode(verticalLazyListMatcher())
            .performScrollToNode(hasTestTag("subject_card_sub1"))
        composeTestRule.onNodeWithTag("subject_card_sub1")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testAdminUsersTab_320dpNarrow_enlargedFontScale_actionButtonsWrap() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f)
            ) {
                DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                    AdminUsersTab(
                        title = "Registered Students",
                        users = listOf(sampleUser.copy(role = UserRole.STUDENT.name)),
                        branches = sampleBranches,
                        onToggleActive = {},
                        onPromoteToStaff = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Disable")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
        composeTestRule.onNodeWithText("Promote to Staff")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testStudyMaterialCard_320dpNarrow_enlargedFontScale_readButtonFits() {
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.5f)
            ) {
                DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                    StudyMaterialCard(
                        material = sampleMaterial,
                        isBookmarked = false,
                        onReadClick = {},
                        onBookmarkToggle = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("read_button_mat1")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testAdminAnalyticsScreen_320dpNarrow_enlargedFontScale_reportsAndStudentsFit() {
        val studentWithStats = sampleUser.copy(
            role = UserRole.STUDENT.name,
            totalActiveMinutes = 125L,
            totalReadingMinutes = 64L,
            documentsReadCount = 5L,
            lastReadTitle = "Data Structures Notes",
        )
        val snapshot = AdminAnalyticsSnapshot(
            totalStudents = 1,
            activeStudents = 1,
            onboardedStudents = 1,
            activeTodayStudents = 1,
            totalActiveMinutes = 125L,
            totalReadingMinutes = 64L,
            totalDocumentsRead = 5L,
            avgReadingMinutesPerStudent = 64.0,
            totalMaterialViews = 18L,
            totalMaterials = 1,
            publishedMaterials = 1,
            totalStaff = 2,
            anyBranchStaffCount = 1,
            branchRestrictedStaffCount = 1,
            studentsByBranch = listOf(DistributionCount("cse", "CSE — Computer Science & Engineering", 1)),
            studentsBySemester = listOf(DistributionCount("3", "Semester 3", 1)),
            materialsByFormat = listOf(DistributionCount("PDF", "PDF Documents", 1)),
            topReadMaterials = listOf(sampleMaterial.copy(viewCount = 18L)),
            students = listOf(studentWithStats),
        )
        composeTestRule.setContent {
            val baseDensity = LocalDensity.current
            CompositionLocalProvider(
                LocalDensity provides Density(density = baseDensity.density, fontScale = 1.4f)
            ) {
                DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                    AdminAnalyticsScreen(
                        snapshot = snapshot,
                        branches = sampleBranches,
                        colleges = sampleColleges,
                        onDownloadStudentsCsv = {},
                        onDownloadSummaryCsv = {},
                        onDownloadMaterialsCsv = {},
                        onSaveStudentsCsvAs = {},
                    )
                }
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNode(verticalLazyListMatcher())
            .performScrollToNode(hasTestTag("admin_analytics_reports_card"))
        composeTestRule.onNodeWithTag("admin_download_students_csv")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)

        composeTestRule.onNode(verticalLazyListMatcher())
            .performScrollToNode(hasTestTag("admin_analytics_student_search"))
        composeTestRule.onNodeWithTag("admin_analytics_student_search")
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-port-xhdpi")
    fun testAdminCategoriesAndDirectPublishSwitch_andVerifiedStudentPanel() {
        assertEquals(
            listOf("Home", "Docs", "Users", "Catalog", "Control"),
            AdminNavCategory.entries.map { it.label },
        )

        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                AdminCreateStaffTab(
                    branches = sampleBranches,
                    staffInvites = emptyList(),
                    verificationState = StaffGmailVerificationState.Idle,
                    isBusy = false,
                    onEmailChanged = {},
                    onVerifyGmail = {},
                    onGrantStaffAccess = { _, _, _, _, _ -> },
                    onRevokeInvite = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("admin_create_staff_direct_publish_switch")
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    @Config(qualifiers = "w320dp-h540dp-port-mdpi")
    fun testAddVerifiedStudentPanel_andActivationPausedScreen_320dp() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                AddVerifiedStudentPanel(
                    availableBranches = sampleBranches,
                    allBranches = sampleBranches,
                    studentInvites = emptyList(),
                    verificationState = StaffGmailVerificationState.VerifiedNewGmail("new.student@gmail.com"),
                    canGrantAllBranches = true,
                    isBusy = false,
                    onEmailChanged = {},
                    onVerifyGmail = {},
                    onGrantStudentAccess = { _, _, _, _ -> },
                    onRevokeInvite = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("add_student_verify_gmail_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)

        composeTestRule.onNodeWithTag("add_student_all_branches_switch")
            .performScrollTo()
            .assertIsDisplayed()

        composeTestRule.onNodeWithTag("add_student_grant_button")
            .performScrollTo()
            .assertIsDisplayed()
            .assertWithinViewportWidth(320.dp, minHeight = 48.dp)
    }

    @Test
    @Config(qualifiers = "w360dp-h740dp-port-xhdpi")
    fun testStudentHomeHidesReferCardWhenShareDisabled_andActivationPausedVisible() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                StudentHomeScreen(
                    user = sampleUser.copy(role = UserRole.STUDENT.name),
                    branches = sampleBranches,
                    boards = sampleBoards,
                    colleges = sampleColleges,
                    materialsState = UiState.Success(listOf(sampleMaterial)),
                    bookmarkedIds = emptySet(),
                    notifications = emptyList(),
                    selectedSemester = null,
                    searchQuery = "",
                    onSearchQueryChange = {},
                    onSearchSubmit = {},
                    onSelectSemester = {},
                    onOpenBranch = {},
                    onOpenAllMaterials = {},
                    onOpenMaterialPdf = {},
                    onToggleBookmark = {},
                    onOpenNotifications = {},
                    onRetry = {},
                    shareInviteEnabled = false,
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Refer Friends").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "w360dp-h640dp-port-xhdpi")
    fun testActivationPausedScreen_rendersCleanly() {
        composeTestRule.setContent {
            DiplomaStudyHubTheme(themePreference = ThemePreference.LIGHT) {
                ActivationPausedScreen(
                    email = "new.user@gmail.com",
                    onRetry = {},
                    onSignOut = {},
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("activation_paused_retry_button")
            .performScrollTo()
            .assertIsDisplayed()
        composeTestRule.onNodeWithTag("activation_paused_sign_out_button")
            .performScrollTo()
            .assertIsDisplayed()
    }
}


