package com.diplomastudyhub.staff

import android.app.Activity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.ReportProblem
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.outlined.CloudUpload
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Person
import androidx.compose.material.icons.outlined.PersonAdd
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diplomastudyhub.admin.AddVerifiedStudentPanel
import com.diplomastudyhub.authentication.CatalogDropdownSelector
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.model.VisibilityScope
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.theme.RoseScale
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.theme.VioletScale
import com.diplomastudyhub.core.ui.CategoryPill
import com.diplomastudyhub.core.ui.ColorfulPillTabs
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.GradientHeroCard
import com.diplomastudyhub.core.ui.PaletteSwatchChip
import com.diplomastudyhub.core.ui.PortalMenuAction
import com.diplomastudyhub.core.ui.PortalMenuTab
import com.diplomastudyhub.core.ui.PortalQuickMenuSheet
import com.diplomastudyhub.core.ui.PortalTopBar
import com.diplomastudyhub.core.ui.ReferFriendsCard
import com.diplomastudyhub.core.ui.ReferFriendsDialog
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.ui.SkeletonMaterialList
import com.diplomastudyhub.core.ui.StatusBadge
import com.diplomastudyhub.core.util.CatalogSyncResolver
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.notifications.NewlyUpdatedDocumentsCard
import com.example.BuildConfig
import com.example.R
import kotlinx.coroutines.launch

enum class StaffSection(val label: String) {
    OVERVIEW("Home"),
    UPLOAD("Upload"),
    MY_UPLOADS("All"),
    PENDING("Pending"),
    APPROVED("Approved"),
    REJECTED("Rejected"),
    ACTIVITY("Activity"),
    ADD_STUDENT("Add Student"),
    PROFILE("Profile"),
}

enum class StaffNavCategory(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val sections: List<StaffSection>,
) {
    HOME(
        label = "Home",
        selectedIcon = Icons.Filled.Home,
        unselectedIcon = Icons.Outlined.Home,
        sections = listOf(StaffSection.OVERVIEW),
    ),
    UPLOAD(
        label = "Upload",
        selectedIcon = Icons.Filled.CloudUpload,
        unselectedIcon = Icons.Outlined.CloudUpload,
        sections = listOf(StaffSection.UPLOAD),
    ),
    LIBRARY(
        label = "Library",
        selectedIcon = Icons.Filled.Folder,
        unselectedIcon = Icons.Outlined.Folder,
        sections = listOf(
            StaffSection.MY_UPLOADS,
            StaffSection.PENDING,
            StaffSection.APPROVED,
            StaffSection.REJECTED,
            StaffSection.ACTIVITY,
        ),
    ),
    STUDENTS(
        label = "Students",
        selectedIcon = Icons.Filled.PersonAdd,
        unselectedIcon = Icons.Outlined.PersonAdd,
        sections = listOf(StaffSection.ADD_STUDENT),
    ),
    PROFILE(
        label = "Profile",
        selectedIcon = Icons.Filled.Person,
        unselectedIcon = Icons.Outlined.Person,
        sections = listOf(StaffSection.PROFILE),
    );

    companion object {
        fun forSection(section: StaffSection): StaffNavCategory =
            entries.firstOrNull { section in it.sections } ?: HOME
    }
}

private data class StaffKpiItem(
    val label: String,
    val value: String,
    val icon: ImageVector,
    val gradient: List<Color>,
)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun StaffDashboardScreen(
    user: UserProfile,
    viewModel: StaffViewModel,
    adminDriveEmail: String,
    maxUploadSizeMb: Int,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onBackToStudentHub: (() -> Unit)? = null,
    onSignOut: () -> Unit,
    onCheckForUpdates: () -> Unit = {},
    themePreference: ThemePreference = ThemePreference.SYSTEM,
    accentPalette: AccentPalette = AccentPalette.AURORA,
    onThemeChange: (ThemePreference) -> Unit = {},
    onAccentPaletteChange: (AccentPalette) -> Unit = {},
    githubRepoSlug: String = BuildConfig.GITHUB_RELEASES_REPO,
    newlyUpdatedMaterials: List<StudyMaterial> = emptyList(),
    readDocKeys: Set<String> = emptySet(),
    unreadUpdatesCount: Int = 0,
    onOpenNotifications: () -> Unit = {},
    onMarkDocumentRead: (StudyMaterial) -> Unit = {},
    onMarkAllUpdatesRead: () -> Unit = {},
    shareInviteEnabled: Boolean = true,
) {
    val gradients = LocalDesignGradients.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var activeSection by rememberSaveable { mutableStateOf(StaffSection.OVERVIEW) }
    var editingMaterial by remember { mutableStateOf<StudyMaterial?>(null) }
    var showReferDialog by rememberSaveable { mutableStateOf(false) }
    var showQuickMenu by rememberSaveable { mutableStateOf(false) }
    var lastBackPressMs by remember { mutableLongStateOf(0L) }
    val snackbarHostState = remember { SnackbarHostState() }

    val handleBack: () -> Unit = {
        if (activeSection != StaffSection.OVERVIEW) {
            activeSection = StaffSection.OVERVIEW
        } else if (onBackToStudentHub != null) {
            onBackToStudentHub()
        } else {
            val now = System.currentTimeMillis()
            if (now - lastBackPressMs <= 2000L) {
                (context as? Activity)?.finish()
            } else {
                lastBackPressMs = now
                scope.launch { snackbarHostState.showSnackbar("Press back again to exit") }
            }
        }
    }
    BackHandler(onBack = handleBack)

    val uploadsState by viewModel.myUploadsState.collectAsStateWithLifecycle()
    val assignment by viewModel.assignment.collectAsStateWithLifecycle()
    val colleges by viewModel.colleges.collectAsStateWithLifecycle()
    val branches by viewModel.branches.collectAsStateWithLifecycle()
    val semesters by viewModel.semesters.collectAsStateWithLifecycle()
    val subjects by viewModel.subjects.collectAsStateWithLifecycle()
    val categories by viewModel.categories.collectAsStateWithLifecycle()
    val studentInvites by viewModel.studentInvites.collectAsStateWithLifecycle()
    val studentVerificationState by viewModel.studentGmailVerificationState.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploading.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()

    val categoryOptions = remember(categories) {
        val map = linkedMapOf<String, String>()
        MaterialCategory.entries.forEach { map[it.name] = it.displayLabel }
        categories.forEach { cat ->
            val key = cat.code.ifBlank { cat.name }.uppercase()
            if (key !in map) {
                map[key] = cat.name
            }
        }
        map.entries.map { it.key to it.value }
    }

    LaunchedEffect(statusMessage) {
        if (statusMessage != null) {
            kotlinx.coroutines.delay(4_500L)
            viewModel.consumeMessage()
        }
    }

    val allUploads = (uploadsState as? UiState.Success)?.data.orEmpty()
    val pendingUploads = remember(allUploads) { allUploads.filter { it.parsedStatus == MaterialStatus.PENDING } }
    val approvedUploads = remember(allUploads) { allUploads.filter { it.parsedStatus == MaterialStatus.PUBLISHED } }
    val rejectedUploads = remember(allUploads) { allUploads.filter { it.parsedStatus == MaterialStatus.REJECTED } }

    val allowedBranches = remember(branches, assignment, user.role) {
        if (user.parsedRole == UserRole.SUPER_ADMIN) {
            branches
        } else {
            val a = assignment
            when {
                a == null || !a.active -> emptyList()
                a.canUploadAnyBranch -> branches
                else -> branches.filter { it.id in a.branchIds }
            }
        }
    }
    val canUploadAnyBranch = user.parsedRole == UserRole.SUPER_ADMIN ||
        (assignment?.active == true && assignment?.canUploadAnyBranch == true)
    val canPublishDirectly = user.parsedRole == UserRole.SUPER_ADMIN ||
        (assignment?.active == true && assignment?.canPublishDirectly == true)
    val totalApprovedViews = remember(approvedUploads) {
        approvedUploads.sumOf { it.viewCount.coerceAtLeast(0L) }
    }
    val reviewedCount = approvedUploads.size + rejectedUploads.size
    val approvalRatePercent = if (reviewedCount > 0) {
        ((approvedUploads.size * 100f) / reviewedCount).toInt()
    } else 0

    val activeCategory = remember(activeSection) { StaffNavCategory.forSection(activeSection) }
    val categorySections = activeCategory.sections
    val staffTabItems = remember(activeCategory, pendingUploads.size) {
        categorySections.map { section ->
            val badge = if (section == StaffSection.PENDING && pendingUploads.isNotEmpty()) {
                " (${pendingUploads.size})"
            } else ""
            "${section.label}$badge" to "staff_tab_${section.name.lowercase()}"
        }
    }
    val selectCategory: (StaffNavCategory) -> Unit = { category ->
        if (category != activeCategory) {
            activeSection = category.sections.first()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 720.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            topBar = {
                PortalTopBar(
                    title = if (activeCategory == StaffNavCategory.HOME) "Staff Portal" else activeCategory.label,
                    subtitle = user.displayName.ifBlank { user.email },
                    roleBadgeText = "STAFF",
                    roleBadgeColor = CyanScale.S600,
                    unreadUpdatesCount = unreadUpdatesCount,
                    showBackButton = activeSection != StaffSection.OVERVIEW || onBackToStudentHub != null,
                    onBack = handleBack,
                    onOpenNotifications = onOpenNotifications,
                    onOpenMenu = { showQuickMenu = true },
                    bellTestTag = "staff_notifications_button",
                    menuTestTag = "staff_menu_button",
                )
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        StaffNavCategory.entries.forEach { category ->
                            val selected = category == activeCategory
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectCategory(category) },
                                modifier = Modifier.testTag("staff_nav_${category.name.lowercase()}"),
                                icon = {
                                    if (category == StaffNavCategory.LIBRARY && pendingUploads.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge { Text(pendingUploads.size.coerceAtMost(99).toString()) }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (selected) category.selectedIcon else category.unselectedIcon,
                                                contentDescription = category.label,
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) category.selectedIcon else category.unselectedIcon,
                                            contentDescription = category.label,
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = category.label,
                                        style = MaterialTheme.typography.labelSmall,
                                        maxLines = 1,
                                        softWrap = false,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                },
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(gradients.surfaceGlow)
                    .padding(innerPadding)
                    .consumeWindowInsets(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        modifier = Modifier.fillMaxHeight(),
                        containerColor = MaterialTheme.colorScheme.surface,
                    ) {
                        StaffNavCategory.entries.forEach { category ->
                            val selected = category == activeCategory
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectCategory(category) },
                                modifier = Modifier.testTag("staff_rail_${category.name.lowercase()}"),
                                icon = {
                                    if (category == StaffNavCategory.LIBRARY && pendingUploads.isNotEmpty()) {
                                        BadgedBox(
                                            badge = {
                                                Badge { Text(pendingUploads.size.coerceAtMost(99).toString()) }
                                            },
                                        ) {
                                            Icon(
                                                imageVector = if (selected) category.selectedIcon else category.unselectedIcon,
                                                contentDescription = category.label,
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) category.selectedIcon else category.unselectedIcon,
                                            contentDescription = category.label,
                                        )
                                    }
                                },
                                label = { Text(category.label) },
                            )
                        }
                    }
                }

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight(),
                ) {
                    AnimatedVisibility(
                        visible = categorySections.size > 1,
                        enter = expandVertically() + fadeIn(),
                        exit = shrinkVertically() + fadeOut(),
                    ) {
                        ColorfulPillTabs(
                            items = staffTabItems,
                            selectedIndex = categorySections.indexOf(activeSection).coerceAtLeast(0),
                            onSelect = { idx ->
                                categorySections.getOrNull(idx)?.let { activeSection = it }
                            },
                        )
                    }

            statusMessage?.let { msg ->
                Surface(
                    color = MaterialTheme.colorScheme.primaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("staff_status_banner"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        IconButton(
                            onClick = viewModel::consumeMessage,
                            modifier = Modifier.size(32.dp),
                        ) {
                            Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }

            when (activeSection) {
                StaffSection.OVERVIEW -> {
                    val staffKpis = listOf(
                        StaffKpiItem("Total", allUploads.size.toString(), Icons.Filled.PictureAsPdf, listOf(IndigoScale.S600, VioletScale.S500)),
                        StaffKpiItem("Pending", pendingUploads.size.toString(), Icons.Filled.HourglassTop, listOf(AmberScale.S600, RoseScale.S500)),
                        StaffKpiItem("Approved", approvedUploads.size.toString(), Icons.Filled.CheckCircle, listOf(EmeraldScale.S600, CyanScale.S500)),
                        StaffKpiItem("Rejected", rejectedUploads.size.toString(), Icons.Filled.ReportProblem, listOf(RoseScale.S600, VioletScale.S600)),
                    )
                    val scopePillLabel = when {
                        canUploadAnyBranch -> "ANY BRANCH ENABLED"
                        allowedBranches.isNotEmpty() -> "REGISTERED BRANCHES (${allowedBranches.size})"
                        else -> "NO BRANCH ASSIGNED"
                    }
                    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("staff_dashboard_list"),
                            contentPadding = PaddingValues(
                                start = metrics.horizontalPadding,
                                end = metrics.horizontalPadding,
                                top = 10.dp,
                                bottom = 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            item {
                                GradientHeroCard(shape = RoundedCornerShape(22.dp)) {
                                    Column(
                                        modifier = Modifier.padding(18.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Staff Dashboard",
                                                style = MaterialTheme.typography.titleLarge,
                                                fontWeight = FontWeight.Bold,
                                                color = Color.White,
                                            )
                                            Surface(
                                                color = Color.White.copy(alpha = 0.22f),
                                                shape = RoundedCornerShape(999.dp),
                                            ) {
                                                Text(
                                                    text = scopePillLabel,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = Color.White,
                                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                                )
                                            }
                                        }
                                        Text(
                                            text = buildString {
                                                append(
                                                    if (canUploadAnyBranch) {
                                                        "Cross-branch uploads enabled."
                                                    } else if (allowedBranches.isNotEmpty()) {
                                                        "Upload scope: ${allowedBranches.joinToString(", ") { it.shortCode.ifBlank { it.name } }}."
                                                    } else {
                                                        "No upload branch is currently assigned to your staff account."
                                                    }
                                                )
                                                append(
                                                    if (canPublishDirectly) {
                                                        " Direct Publish is ON — your documents go live immediately."
                                                    } else {
                                                        " Uploads go to Super Admin for approval before Students see them."
                                                    }
                                                )
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color.White.copy(alpha = 0.88f),
                                        )
                                    }
                                }
                            }

                            item {
                                ResponsiveCardGrid(
                                    items = staffKpis,
                                    columns = metrics.kpiColumns,
                                ) { item, cardModifier ->
                                    StaffKpiCard(item, cardModifier)
                                }
                            }

                            item {
                                GlassSurfaceCard(
                                    contentPadding = 16.dp,
                                    modifier = Modifier.testTag("staff_performance_card"),
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Submission Performance & Reach",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                            )
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Icon(
                                                    Icons.Filled.Visibility,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(16.dp),
                                                )
                                                Text(
                                                    text = "$totalApprovedViews views",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.primary,
                                                )
                                            }
                                        }
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                        ) {
                                            Text(
                                                text = "Approval Rate ($reviewedCount reviewed)",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                            Text(
                                                text = if (reviewedCount > 0) "$approvalRatePercent%" else "—",
                                                style = MaterialTheme.typography.labelMedium,
                                                fontWeight = FontWeight.Bold,
                                            )
                                        }
                                        LinearProgressIndicator(
                                            progress = { if (reviewedCount > 0) approvalRatePercent / 100f else 0f },
                                            strokeCap = StrokeCap.Round,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp),
                                        )
                                        FlowRow(
                                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                                            verticalArrangement = Arrangement.spacedBy(6.dp),
                                        ) {
                                            if (canPublishDirectly) {
                                                ScopePill("DIRECT PUBLISH ON")
                                            }
                                            if (canUploadAnyBranch) {
                                                ScopePill("ANY BRANCH")
                                            } else if (allowedBranches.isEmpty()) {
                                                ScopePill("NO BRANCH ASSIGNED")
                                            } else {
                                                allowedBranches.forEach { b ->
                                                    ScopePill(b.shortCode.ifBlank { b.name })
                                                }
                                            }
                                        }
                                    }
                                }
                            }

                            item {
                                Surface(
                                    color = if (canPublishDirectly) EmeraldScale.S500.copy(alpha = 0.14f) else AmberScale.S500.copy(alpha = 0.14f),
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(14.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = if (canPublishDirectly) "Direct Publish Enabled" else "Staff Review Workflow",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = if (canPublishDirectly) {
                                                "Super Admin granted Direct Publish permission. Uploaded documents go live to Students immediately."
                                            } else {
                                                "1. Upload to Cloud Storage → 2. Super Admin Reviews & Approves → 3. Published to Students"
                                            },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }

                            item {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    GradientButton(
                                        text = if (canPublishDirectly) "Publish Document Directly" else "Submit Document for Review",
                                        icon = Icons.Filled.CloudUpload,
                                        onClick = { activeSection = StaffSection.UPLOAD },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("staff_start_upload_button"),
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { activeSection = StaffSection.PENDING },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Pending (${pendingUploads.size})")
                                        }
                                        OutlinedButton(
                                            onClick = { activeSection = StaffSection.APPROVED },
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text("Approved (${approvedUploads.size})")
                                        }
                                        if (rejectedUploads.isNotEmpty()) {
                                            OutlinedButton(
                                                onClick = { activeSection = StaffSection.REJECTED },
                                                shape = RoundedCornerShape(12.dp),
                                                modifier = Modifier.heightIn(min = 48.dp),
                                            ) {
                                                Text("Needs Revision (${rejectedUploads.size})")
                                            }
                                        }
                                    }
                                }
                            }

                            if (newlyUpdatedMaterials.isNotEmpty()) {
                                item(key = "staff_newly_updated_docs") {
                                    NewlyUpdatedDocumentsCard(
                                        materials = newlyUpdatedMaterials,
                                        readDocKeys = readDocKeys,
                                        onOpenDocument = onOpenMaterialPdf,
                                        onMarkDocumentRead = onMarkDocumentRead,
                                        onMarkAllRead = onMarkAllUpdatesRead,
                                        onViewAllUpdates = onOpenNotifications,
                                    )
                                }
                            }

                            item {
                                Text(
                                    text = "Recent Submissions",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                )
                            }

                            when (uploadsState) {
                                is UiState.Loading -> item { SkeletonMaterialList(2) }
                                is UiState.Error -> item {
                                    ErrorRetryCard(
                                        message = (uploadsState as UiState.Error).message,
                                        onRetry = viewModel::retryLoadUploads,
                                    )
                                }
                                is UiState.Success -> {
                                    if (allUploads.isEmpty()) {
                                        item {
                                            EmptyStateCard(
                                                title = "No Uploads Yet",
                                                subtitle = "Upload PDF, Word, PPTX, or Notebook files.",
                                                actionLabel = "Upload",
                                                onAction = { activeSection = StaffSection.UPLOAD },
                                            )
                                        }
                                    } else {
                                        items(allUploads.take(5), key = { it.id }) { mat ->
                                            StaffMaterialRow(
                                                material = mat,
                                                onRead = { onOpenMaterialPdf(mat) },
                                                onEdit = if (mat.parsedStatus == MaterialStatus.PENDING || mat.parsedStatus == MaterialStatus.REJECTED) {
                                                    { editingMaterial = mat }
                                                } else null,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StaffSection.UPLOAD -> {
                    StaffUploadForm(
                        user = user,
                        adminDriveEmail = adminDriveEmail,
                        colleges = colleges,
                        allowedBranches = allowedBranches,
                        semesters = semesters,
                        subjects = subjects,
                        categoryOptions = categoryOptions,
                        isUploading = isUploading,
                        maxUploadSizeMb = maxUploadSizeMb,
                        viewModel = viewModel,
                        totalBranchesCount = branches.size,
                        canUploadAnyBranch = canUploadAnyBranch,
                        canPublishDirectly = canPublishDirectly,
                        onUploadSubmitted = {
                            activeSection = if (canPublishDirectly) {
                                StaffSection.APPROVED
                            } else {
                                StaffSection.PENDING
                            }
                        },
                    )
                }

                StaffSection.MY_UPLOADS -> StaffMaterialsListSection(
                    items = allUploads,
                    emptyTitle = "No Uploads",
                    emptySubtitle = "Your submitted files appear here.",
                    onRead = onOpenMaterialPdf,
                    onEdit = { editingMaterial = it },
                )

                StaffSection.PENDING -> StaffMaterialsListSection(
                    items = pendingUploads,
                    emptyTitle = "No Pending Files",
                    emptySubtitle = "All submissions have been reviewed.",
                    onRead = onOpenMaterialPdf,
                    onEdit = { editingMaterial = it },
                )

                StaffSection.APPROVED -> StaffMaterialsListSection(
                    items = approvedUploads,
                    emptyTitle = "No Approved Files",
                    emptySubtitle = "Approved uploads appear here.",
                    onRead = onOpenMaterialPdf,
                    onEdit = null,
                )

                StaffSection.REJECTED -> StaffMaterialsListSection(
                    items = rejectedUploads,
                    emptyTitle = "No Rejected Files",
                    emptySubtitle = "Files needing revision appear here.",
                    onRead = onOpenMaterialPdf,
                    onEdit = { editingMaterial = it },
                )

                StaffSection.ACTIVITY -> {
                    ResponsiveScreenContainer(maxContentWidth = 840.dp) { metrics ->
                        LazyColumn(
                            modifier = Modifier.fillMaxSize(),
                            contentPadding = PaddingValues(
                                start = metrics.horizontalPadding,
                                end = metrics.horizontalPadding,
                                top = 10.dp,
                                bottom = 24.dp,
                            ),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            item {
                                Text("Activity", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            if (allUploads.isEmpty()) {
                                item {
                                    EmptyStateCard(
                                        title = "No Activity",
                                        subtitle = "Recent submission updates appear here.",
                                    )
                                }
                            } else {
                                items(allUploads, key = { "act_${it.id}" }) { mat ->
                                    GlassSurfaceCard(contentPadding = 14.dp) {
                                        Row(
                                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                                            verticalAlignment = Alignment.Top,
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(36.dp)
                                                    .clip(RoundedCornerShape(10.dp))
                                                    .background(MaterialTheme.colorScheme.primaryContainer),
                                                contentAlignment = Alignment.Center,
                                            ) {
                                                Icon(
                                                    Icons.Filled.History,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.primary,
                                                    modifier = Modifier.size(18.dp),
                                                )
                                            }
                                            Column(
                                                modifier = Modifier.weight(1f),
                                                verticalArrangement = Arrangement.spacedBy(4.dp),
                                            ) {
                                                Text(mat.title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text(
                                                    text = "${mat.parsedStatus.displayLabel} • ${FormatUtils.formatDateTime(mat.updatedAt ?: mat.uploadedAt)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                                if (mat.rejectionReason.isNotBlank()) {
                                                    Text(
                                                        text = "Note: ${mat.rejectionReason}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = MaterialTheme.colorScheme.error,
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                StaffSection.ADD_STUDENT -> {
                    AddVerifiedStudentPanel(
                        availableBranches = allowedBranches,
                        allBranches = branches,
                        studentInvites = studentInvites,
                        verificationState = studentVerificationState,
                        canGrantAllBranches = canUploadAnyBranch,
                        isBusy = isUploading,
                        onEmailChanged = viewModel::resetStudentGmailVerification,
                        onVerifyGmail = viewModel::verifyStudentCandidateGmail,
                        onGrantStudentAccess = { name, email, branchIds, allBranches ->
                            viewModel.grantVerifiedStudentAccess(
                                staffUser = user,
                                displayName = name,
                                rawEmail = email,
                                branchIds = branchIds,
                                canAccessAllBranches = allBranches,
                            )
                        },
                        onRevokeInvite = { email -> viewModel.revokeStudentInvite(user, email) },
                        canRevokeInvite = { invite ->
                            user.parsedRole == UserRole.SUPER_ADMIN || invite.invitedBy == user.uid
                        },
                        headerTitle = "Add Verified Student",
                        headerSubtitle = if (canUploadAnyBranch) {
                            "Verify a student's Gmail and grant access to specific branch(es) or all branches."
                        } else {
                            "Verify a student's Gmail and grant access within your assigned branch(es)."
                        },
                    )
                }

                StaffSection.PROFILE -> {
                    val assignedBranchNames = remember(branches, assignment, canUploadAnyBranch) {
                        val ids = assignment?.branchIds.orEmpty()
                        val labels = ids.map { id ->
                            branches.firstOrNull { it.id == id }?.let { "${it.shortCode} — ${it.name}" } ?: id
                        }
                        when {
                            canUploadAnyBranch -> listOf("Any Branch Upload Enabled") + labels
                            labels.isEmpty() -> listOf("No Registered Branch Assigned")
                            else -> labels
                        }
                    }
                    ResponsiveScreenContainer(maxContentWidth = 680.dp) { metrics ->
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .padding(
                                    start = metrics.horizontalPadding,
                                    end = metrics.horizontalPadding,
                                    top = 10.dp,
                                    bottom = 24.dp,
                                ),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                        ) {
                            GradientHeroCard(shape = RoundedCornerShape(22.dp)) {
                                Column(
                                    modifier = Modifier.padding(18.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    Text(
                                        text = user.displayName.ifBlank { "Staff Member" },
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                    )
                                    Text(
                                        text = user.email,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.86f),
                                    )
                                    Surface(
                                        color = Color.White.copy(alpha = 0.22f),
                                        shape = RoundedCornerShape(999.dp),
                                    ) {
                                        Text(
                                            text = "VERIFIED STAFF ACCOUNT",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                            }

                            GlassSurfaceCard(contentPadding = 16.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                    Text("Assigned Branches & Upload Rule", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        assignedBranchNames.forEach { label ->
                                            ScopePill(label)
                                        }
                                    }
                                    Text(
                                        text = buildString {
                                            append(
                                                if (canUploadAnyBranch) {
                                                    "Branch Scope: Any-Branch Upload is enabled."
                                                } else {
                                                    "Branch Scope: Restricted to your assigned branch(es)."
                                                }
                                            )
                                            append(
                                                if (canPublishDirectly) {
                                                    " Publishing: Direct Publish is ON (no Admin approval wait)."
                                                } else {
                                                    " Publishing: Requires Super Admin approval before going live."
                                                }
                                            )
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }

                            if (shareInviteEnabled) {
                                ReferFriendsCard(
                                    user = user,
                                    githubRepoSlug = githubRepoSlug,
                                    onOpenFullSheet = { showReferDialog = true },
                                    onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
                                )
                            }

                            GlassSurfaceCard(contentPadding = 16.dp) {
                                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.DarkMode, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        Text("Theme Mode", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        ThemePreference.entries.forEach { pref ->
                                            FilterChip(
                                                selected = themePreference == pref,
                                                onClick = { onThemeChange(pref) },
                                                label = { Text(pref.name.lowercase().replaceFirstChar { it.uppercase() }) },
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.Palette, contentDescription = null, tint = MaterialTheme.colorScheme.secondary, modifier = Modifier.size(20.dp))
                                        Text("Color Palette", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                    }
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        AccentPalette.entries.forEach { palette ->
                                            PaletteSwatchChip(
                                                palette = palette,
                                                selected = accentPalette == palette,
                                                onClick = { onAccentPaletteChange(palette) },
                                            )
                                        }
                                    }
                                    HorizontalDivider()
                                    Text(
                                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    OutlinedButton(
                                        onClick = onCheckForUpdates,
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Check Updates")
                                    }
                                    OutlinedButton(
                                        onClick = onSignOut,
                                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                                        shape = RoundedCornerShape(14.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag("staff_profile_sign_out_button"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text(stringResource(R.string.sign_out), color = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
    }
    }

    editingMaterial?.let { mat ->
        val (origBase, origExt) = remember(mat.id, mat.fileName) { FormatUtils.splitFileName(mat.fileName) }
        var editTitle by remember(mat.id) { mutableStateOf(mat.title) }
        var editFileBase by remember(mat.id) { mutableStateOf(origBase) }
        var editDesc by remember(mat.id) { mutableStateOf(mat.description) }
        var editCat by remember(mat.id) { mutableStateOf(mat.category.ifBlank { MaterialCategory.NOTES.name }) }
        val resolvedPreviewFileName = FormatUtils.buildCleanFileName(editFileBase, mat.fileName)

        AlertDialog(
            onDismissRequest = { editingMaterial = null },
            title = { Text("Edit & Rename Document") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = editTitle,
                        onValueChange = { editTitle = it },
                        label = { Text("Document Title *") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_edit_title_input"),
                    )
                    OutlinedTextField(
                        value = editFileBase,
                        onValueChange = { editFileBase = it },
                        label = { Text("Attached File Name (Rename)") },
                        suffix = {
                            Text(
                                text = origExt,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        },
                        supportingText = {
                            Text("Saved as: $resolvedPreviewFileName")
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_edit_filename_input"),
                    )
                    OutlinedTextField(
                        value = editDesc,
                        onValueChange = { editDesc = it },
                        label = { Text("Description") },
                        minLines = 2,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CatalogDropdownSelector(
                        label = "Category",
                        selectedLabel = categoryOptions.firstOrNull { it.first.equals(editCat, ignoreCase = true) }?.second
                            ?: editCat.replace('_', ' '),
                        options = categoryOptions,
                        onSelect = { editCat = it },
                        testTag = "staff_edit_category",
                    )
                }
            },
            confirmButton = {
                GradientButton(
                    text = "Save & Resubmit",
                    onClick = {
                        viewModel.resubmitOwnMaterial(
                            user = user,
                            material = mat,
                            newTitle = editTitle,
                            newDescription = editDesc,
                            newCategory = editCat,
                            newFileName = resolvedPreviewFileName,
                        )
                        editingMaterial = null
                    },
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { editingMaterial = null },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Cancel") }
            },
        )
    }

    if (showQuickMenu) {
        PortalQuickMenuSheet(
            userName = user.displayName.ifBlank { "Staff Member" },
            userEmail = user.email,
            roleBadgeText = "STAFF",
            roleBadgeColor = CyanScale.S600,
            tabs = listOf(
                PortalMenuTab("Home", Icons.Filled.Home, activeSection == StaffSection.OVERVIEW) { activeSection = StaffSection.OVERVIEW },
                PortalMenuTab("Upload", Icons.Filled.CloudUpload, activeSection == StaffSection.UPLOAD) { activeSection = StaffSection.UPLOAD },
                PortalMenuTab("All Docs", Icons.Filled.Folder, activeSection == StaffSection.MY_UPLOADS) { activeSection = StaffSection.MY_UPLOADS },
                PortalMenuTab("Pending", Icons.Filled.HourglassTop, activeSection == StaffSection.PENDING, badgeCount = pendingUploads.size) { activeSection = StaffSection.PENDING },
                PortalMenuTab("Approved", Icons.Filled.CheckCircle, activeSection == StaffSection.APPROVED) { activeSection = StaffSection.APPROVED },
                PortalMenuTab("Rejected", Icons.Filled.ReportProblem, activeSection == StaffSection.REJECTED, badgeCount = rejectedUploads.size) { activeSection = StaffSection.REJECTED },
                PortalMenuTab("Activity", Icons.Filled.History, activeSection == StaffSection.ACTIVITY) { activeSection = StaffSection.ACTIVITY },
                PortalMenuTab("Add Student", Icons.Filled.PersonAdd, activeSection == StaffSection.ADD_STUDENT) { activeSection = StaffSection.ADD_STUDENT },
                PortalMenuTab("Profile", Icons.Filled.Person, activeSection == StaffSection.PROFILE) { activeSection = StaffSection.PROFILE },
            ),
            actions = buildList {
                add(
                    PortalMenuAction(
                        title = if (canPublishDirectly) "Publish Document Directly" else "Submit Document for Review",
                        subtitle = "Upload PDF, Word, PPTX, or Notebook files",
                        icon = Icons.Filled.CloudUpload,
                        accentColor = CyanScale.S600,
                        onClick = { activeSection = StaffSection.UPLOAD },
                    )
                )
                add(
                    PortalMenuAction(
                        title = "Add Verified Student",
                        subtitle = "Verify student Gmail & grant branch access",
                        icon = Icons.Filled.PersonAdd,
                        accentColor = EmeraldScale.S600,
                        onClick = { activeSection = StaffSection.ADD_STUDENT },
                    )
                )
                add(
                    PortalMenuAction(
                        title = "Newly Updated Docs & Alerts",
                        subtitle = "View newly updated documents & mark read",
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
                            subtitle = "Share Diploma Study Hub via WhatsApp or link",
                            icon = Icons.Filled.Share,
                            accentColor = EmeraldScale.S600,
                            testTag = "staff_refer_friends_button",
                            onClick = { showReferDialog = true },
                        )
                    )
                }
                add(
                    PortalMenuAction(
                        title = "Check for App Updates",
                        subtitle = "Check Test & Production GitHub Releases",
                        icon = Icons.Filled.SystemUpdate,
                        accentColor = VioletScale.S600,
                        testTag = "staff_check_updates_button",
                        onClick = onCheckForUpdates,
                    )
                )
            },
            onSignOut = onSignOut,
            signOutTestTag = "staff_topbar_sign_out",
            onDismiss = { showQuickMenu = false },
        )
    }

    if (showReferDialog && shareInviteEnabled) {
        ReferFriendsDialog(
            user = user,
            githubRepoSlug = githubRepoSlug,
            onDismiss = { showReferDialog = false },
            onFeedback = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } },
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun StaffUploadForm(
    user: UserProfile,
    adminDriveEmail: String,
    colleges: List<com.diplomastudyhub.core.model.CollegeEntity>,
    allowedBranches: List<com.diplomastudyhub.core.model.BranchEntity>,
    subjects: List<com.diplomastudyhub.core.model.SubjectEntity>,
    categoryOptions: List<Pair<String, String>>,
    isUploading: Boolean,
    maxUploadSizeMb: Int,
    viewModel: StaffViewModel,
    onUploadSubmitted: () -> Unit,
    semesters: List<SemesterEntity> = emptyList(),
    totalBranchesCount: Int = allowedBranches.size,
    canUploadAnyBranch: Boolean = user.parsedRole == UserRole.SUPER_ADMIN,
    canPublishDirectly: Boolean = user.parsedRole == UserRole.SUPER_ADMIN,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val uploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()

    var selectedPdf by remember { mutableStateOf<SelectedPdfMeta?>(null) }
    var customFileBaseName by remember { mutableStateOf("") }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var selectedCollegeId by remember { mutableStateOf("") }
    var selectedBranchId by remember { mutableStateOf(allowedBranches.firstOrNull()?.id.orEmpty()) }
    val selectedBranchObj = remember(allowedBranches, selectedBranchId) {
        allowedBranches.firstOrNull { it.id == selectedBranchId }
    }
    val semesterNumbers = remember(selectedBranchObj, semesters) {
        CatalogSyncResolver.resolveSemestersForBranch(selectedBranchObj, semesters)
    }
    var selectedSemester by remember {
        mutableIntStateOf(semesterNumbers.firstOrNull { it == 3 } ?: semesterNumbers.firstOrNull() ?: 1)
    }
    var selectedSubjectId by remember { mutableStateOf("") }
    var customSubjectName by remember { mutableStateOf("") }
    var customSubjectCode by remember { mutableStateOf("") }
    var useCustomSubject by remember { mutableStateOf(false) }
    var selectedCategory by remember { mutableStateOf(MaterialCategory.NOTES.name) }
    var showCreateCategoryDialog by remember { mutableStateOf(false) }

    LaunchedEffect(allowedBranches) {
        selectedBranchId = CatalogSyncResolver.resolveSelectedId(
            currentId = selectedBranchId,
            availableIds = allowedBranches.map { it.id },
        )
    }
    LaunchedEffect(semesterNumbers) {
        if (selectedSemester !in semesterNumbers && semesterNumbers.isNotEmpty()) {
            selectedSemester = semesterNumbers.first()
        }
    }

    val pdfPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val inspected = viewModel.inspectSelectedPdf(context, uri)
                selectedPdf = inspected
                if (inspected != null) {
                    customFileBaseName = FormatUtils.splitFileName(inspected.fileName).first
                    if (title.isBlank()) {
                        title = FormatUtils.suggestReadableTitle(inspected.fileName)
                    }
                }
            }
        }
    }

    val filteredSubjects = remember(subjects, selectedBranchId, selectedSemester) {
        subjects.filter { it.branchId == selectedBranchId && it.semester == selectedSemester }
    }

    val needsCustomSubject = useCustomSubject || filteredSubjects.isEmpty()

    ResponsiveScreenContainer(maxContentWidth = 680.dp) { metrics ->
        Column(modifier = Modifier.fillMaxSize()) {
            AnimatedUploadProgressCard(
                progressState = uploadProgress,
                modifier = Modifier.padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 8.dp,
                    bottom = 4.dp,
                ),
            )
            Column(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(
                        start = metrics.horizontalPadding,
                        end = metrics.horizontalPadding,
                        top = 10.dp,
                        bottom = 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                val isAdminUploader = user.parsedRole == UserRole.SUPER_ADMIN
                val isDirectPublish = isAdminUploader || canPublishDirectly
                Text(
                    text = when {
                        isAdminUploader -> "Direct Publish (Super Admin)"
                        canPublishDirectly -> "Direct Publish (Approved Staff)"
                        else -> "Submit Document for Approval"
                    },
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
            Surface(
                color = if (isDirectPublish) EmeraldScale.S500.copy(alpha = 0.16f) else AmberScale.S500.copy(alpha = 0.15f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = when {
                        isAdminUploader -> "Direct Publish: Saves to ${com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL} → ${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER} and goes LIVE immediately to Students (Max ${maxUploadSizeMb} MB)."
                        canPublishDirectly -> "Direct Publish Enabled by Admin: Uploads go LIVE immediately to Students without waiting for approval (Max ${maxUploadSizeMb} MB)."
                        else -> "Staff Submission: Saves to ${com.diplomastudyhub.core.model.DocumentFormat.LOCKED_ADMIN_DRIVE_EMAIL} → ${com.diplomastudyhub.core.model.DocumentFormat.APP_DRIVE_ROOT_FOLDER} and awaits Super Admin approval before Students can view (Max ${maxUploadSizeMb} MB)."
                    },
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                )
            }

            GlassSurfaceCard(contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    val attachedMeta = selectedPdf
                    val resolvedAttachedFileName = attachedMeta?.let {
                        FormatUtils.buildCleanFileName(customFileBaseName, it.fileName)
                    }

                    OutlinedButton(
                        onClick = { pdfPicker.launch(com.diplomastudyhub.core.model.DocumentFormat.pickerMimeTypes) },
                        enabled = !isUploading,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 50.dp)
                            .testTag("staff_select_pdf_button"),
                    ) {
                        Icon(Icons.Filled.AttachFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = attachedMeta?.let {
                                val fmt = com.diplomastudyhub.core.model.DocumentFormat.fromFileName(it.fileName)?.badge ?: "FILE"
                                "[$fmt] ${resolvedAttachedFileName ?: it.fileName} (${FormatUtils.formatFileSize(it.sizeBytes)})"
                            } ?: "Select PDF, Word, PPTX, or Notebook",
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    if (attachedMeta != null) {
                        val (_, lockedExt) = FormatUtils.splitFileName(attachedMeta.fileName)
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(14.dp),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(16.dp),
                                        )
                                        Text(
                                            text = "Rename Attached Document",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    if (title.trim().length >= 3) {
                                        TextButton(
                                            onClick = { customFileBaseName = title.trim() },
                                            modifier = Modifier
                                                .heightIn(min = 40.dp)
                                                .testTag("staff_match_title_filename_button"),
                                        ) {
                                            Text("Use Title")
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = customFileBaseName,
                                    onValueChange = { customFileBaseName = it },
                                    label = { Text("New File Name (Easy to understand)") },
                                    placeholder = { Text("e.g., Unit 1 Thermodynamics Notes") },
                                    suffix = {
                                        Text(
                                            text = lockedExt,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    },
                                    supportingText = {
                                        Text("Will be saved as: ${resolvedAttachedFileName ?: attachedMeta.fileName}")
                                    },
                                    enabled = !isUploading,
                                    singleLine = true,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("staff_rename_attached_file_input"),
                                )
                            }
                        }
                    }

                    OutlinedTextField(
                        value = title,
                        onValueChange = { title = it },
                        label = { Text("Document Title *") },
                        placeholder = { Text("e.g., Unit 1 — Thermodynamics Complete Notes") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_upload_title_input"),
                    )

                    OutlinedTextField(
                        value = description,
                        onValueChange = { description = it },
                        label = { Text("Description") },
                        minLines = 2,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    )

                    if (colleges.isNotEmpty()) {
                        CatalogDropdownSelector(
                            label = "Institution (Optional)",
                            selectedLabel = colleges.firstOrNull { it.id == selectedCollegeId }?.name ?: "All Institutions",
                            options = listOf("" to "All Institutions") + colleges.map { it.id to it.name },
                            onSelect = { selectedCollegeId = it },
                            testTag = "staff_upload_college",
                        )
                    }

                    if (allowedBranches.isEmpty()) {
                        val isStaffRestricted = !isAdminUploader && totalBranchesCount > 0 && !canUploadAnyBranch
                        Surface(
                            color = if (isStaffRestricted) {
                                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f)
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_branch_restricted_banner"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = if (isStaffRestricted) {
                                        "Upload Restricted: You can only upload to your registered/assigned branch(es). Ask Super Admin to assign your branch or enable 'Allow Upload to Any Branch' in Admin → Permissions."
                                    } else {
                                        "No branches available yet. Ask the Super Admin to add branches in Admin → Branches, or tap Refresh."
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (isStaffRestricted) {
                                        MaterialTheme.colorScheme.onErrorContainer
                                    } else {
                                        MaterialTheme.colorScheme.onSecondaryContainer
                                    },
                                    modifier = Modifier.weight(1f),
                                )
                                TextButton(
                                    onClick = viewModel::retryLoadUploads,
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Text("Refresh")
                                }
                            }
                        }
                    } else {
                        if (!isAdminUploader) {
                            ScopePill(
                                if (canUploadAnyBranch) "ANY BRANCH UPLOAD ENABLED"
                                else "REGISTERED BRANCHES ONLY (${allowedBranches.size})",
                            )
                        }
                        CatalogDropdownSelector(
                            label = "Branch *",
                            selectedLabel = allowedBranches.firstOrNull { it.id == selectedBranchId }?.name ?: "Select Branch",
                            options = allowedBranches.map { it.id to "${it.shortCode} — ${it.name}" },
                            onSelect = { selectedBranchId = it; selectedSubjectId = "" },
                            testTag = "staff_upload_branch",
                        )
                    }

                    Text("Semester *", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Medium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        semesterNumbers.forEach { sem ->
                            FilterChip(
                                selected = selectedSemester == sem,
                                onClick = { selectedSemester = sem; selectedSubjectId = "" },
                                label = { Text("Sem $sem") },
                            )
                        }
                    }

                    if (filteredSubjects.isNotEmpty()) {
                        CatalogDropdownSelector(
                            label = "Subject *",
                            selectedLabel = if (useCustomSubject) {
                                "Custom Subject"
                            } else {
                                filteredSubjects.firstOrNull { it.id == selectedSubjectId }
                                    ?.let { "${it.code} — ${it.name}" }
                                    ?: "Select Subject"
                            },
                            options = filteredSubjects.map { it.id to "${it.code} — ${it.name}" } +
                                ("__CUSTOM__" to "+ Enter custom subject"),
                            onSelect = { picked ->
                                if (picked == "__CUSTOM__") {
                                    useCustomSubject = true
                                    selectedSubjectId = ""
                                } else {
                                    useCustomSubject = false
                                    selectedSubjectId = picked
                                }
                            },
                            testTag = "staff_upload_subject",
                        )
                    }

                    if (needsCustomSubject) {
                        OutlinedTextField(
                            value = customSubjectName,
                            onValueChange = { customSubjectName = it },
                            label = { Text("Subject Name *") },
                            placeholder = { Text("e.g., Data Structures") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("staff_custom_subject_name"),
                        )
                        OutlinedTextField(
                            value = customSubjectCode,
                            onValueChange = { customSubjectCode = it },
                            label = { Text("Subject Code (Optional)") },
                            placeholder = { Text("e.g., CS301") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }

                    CatalogDropdownSelector(
                        label = "Category *",
                        selectedLabel = categoryOptions.firstOrNull { it.first.equals(selectedCategory, ignoreCase = true) }?.second
                            ?: selectedCategory.replace('_', ' '),
                        options = categoryOptions,
                        onSelect = { selectedCategory = it },
                        testTag = "staff_upload_category",
                    )

                    OutlinedButton(
                        onClick = { showCreateCategoryDialog = true },
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("staff_create_category_button"),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Create New Category")
                    }
                }
            }

                val livePercent = (uploadProgress.progress * 100f).toInt().coerceIn(0, 100)
                GradientButton(
                    text = when {
                        user.parsedRole == UserRole.SUPER_ADMIN -> "Publish Document"
                        canPublishDirectly -> "Publish Document Directly"
                        else -> "Submit Document"
                    },
                    icon = Icons.Filled.CloudUpload,
                    isLoading = isUploading,
                    loadingText = if (uploadProgress.active) {
                        if (uploadProgress.completed) "Upload Complete (100%)" else "Uploading $livePercent%..."
                    } else {
                        "Uploading..."
                    },
                    enabled = !isUploading,
                    onClick = {
                        val collegeObj = colleges.firstOrNull { it.id == selectedCollegeId }
                        val branchObj = allowedBranches.firstOrNull { it.id == selectedBranchId }
                        val subjectObj = if (needsCustomSubject) null else filteredSubjects.firstOrNull { it.id == selectedSubjectId }
                        val renamedPdf = selectedPdf?.let { meta ->
                            meta.copy(fileName = FormatUtils.buildCleanFileName(customFileBaseName, meta.fileName))
                        }
                        viewModel.submitMaterialUpload(
                            user = user,
                            selectedPdf = renamedPdf,
                            title = title,
                            description = description,
                            stateId = "",
                            stateName = "",
                            boardId = "",
                            boardName = "",
                            collegeId = selectedCollegeId,
                            collegeName = collegeObj?.name.orEmpty(),
                            visibilityScope = VisibilityScope.NATIONAL,
                            branchId = selectedBranchId,
                            branchName = branchObj?.name.orEmpty(),
                            semester = selectedSemester,
                            subjectId = subjectObj?.id.orEmpty(),
                            subjectName = subjectObj?.name ?: customSubjectName,
                            subjectCode = subjectObj?.code ?: customSubjectCode,
                            category = selectedCategory,
                            adminDriveEmail = adminDriveEmail,
                            maxUploadSizeMb = maxUploadSizeMb,
                            onComplete = {
                                selectedPdf = null
                                customFileBaseName = ""
                                title = ""
                                description = ""
                                customSubjectName = ""
                                customSubjectCode = ""
                                onUploadSubmitted()
                            },
                        )
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("staff_submit_upload_button"),
                )
            }
        }
    }

    if (showCreateCategoryDialog) {
        var newCatName by remember { mutableStateOf("") }
        var newCatDesc by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showCreateCategoryDialog = false },
            title = { Text("New Category") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = newCatName,
                        onValueChange = { newCatName = it },
                        label = { Text("Category Name *") },
                        placeholder = { Text("e.g., Formula Sheets") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("staff_new_category_name_input"),
                    )
                    OutlinedTextField(
                        value = newCatDesc,
                        onValueChange = { newCatDesc = it },
                        label = { Text("Description (Optional)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            },
            confirmButton = {
                GradientButton(
                    text = "Create",
                    enabled = newCatName.trim().length >= 2 && !isUploading,
                    onClick = {
                        viewModel.createCategory(
                            user = user,
                            name = newCatName,
                            description = newCatDesc,
                            onCreated = { createdCode ->
                                selectedCategory = createdCode
                            },
                        )
                        showCreateCategoryDialog = false
                    },
                )
            },
            dismissButton = {
                TextButton(
                    onClick = { showCreateCategoryDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun StaffKpiCard(
    item: StaffKpiItem,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier
            .shadow(
                elevation = 6.dp,
                shape = RoundedCornerShape(18.dp),
                ambientColor = item.gradient.first().copy(alpha = 0.35f),
                spotColor = item.gradient.last().copy(alpha = 0.35f),
            )
            .clip(RoundedCornerShape(18.dp))
            .background(Brush.linearGradient(item.gradient))
            .padding(14.dp),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(Color.White.copy(alpha = 0.22f)),
                contentAlignment = Alignment.Center,
            ) {
                Icon(item.icon, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
            }
            Text(
                text = item.value,
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold,
                color = Color.White,
            )
            Text(
                text = item.label,
                style = MaterialTheme.typography.labelMedium,
                color = Color.White.copy(alpha = 0.88f),
            )
        }
    }
}

@Composable
private fun StaffMaterialsListSection(
    items: List<StudyMaterial>,
    emptyTitle: String,
    emptySubtitle: String,
    onRead: (StudyMaterial) -> Unit,
    onEdit: ((StudyMaterial) -> Unit)?,
) {
    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            if (items.isEmpty()) {
                item { EmptyStateCard(title = emptyTitle, subtitle = emptySubtitle) }
            } else {
                items(items, key = { it.id }) { mat ->
                    StaffMaterialRow(
                        material = mat,
                        onRead = { onRead(mat) },
                        onEdit = if (onEdit != null && (mat.parsedStatus == MaterialStatus.PENDING || mat.parsedStatus == MaterialStatus.REJECTED)) {
                            { onEdit(mat) }
                        } else null,
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StaffMaterialRow(
    material: StudyMaterial,
    onRead: () -> Unit,
    onEdit: (() -> Unit)?,
) {
    GlassSurfaceCard(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                StatusBadge(material.parsedStatus)
                CategoryPill(material.categoryDisplayLabel)
                ScopePill("SEM ${material.semester}")
            }
            Text(
                text = material.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = "${material.subjectName} • ${material.branchName}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.primary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (material.rejectionReason.isNotBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(
                        text = "Feedback: ${material.rejectionReason}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(10.dp),
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedButton(
                    onClick = onRead,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Preview")
                }
                if (onEdit != null) {
                    GradientButton(
                        text = "Edit",
                        icon = Icons.Filled.Edit,
                        onClick = onEdit,
                    )
                }
            }
        }
    }
}
