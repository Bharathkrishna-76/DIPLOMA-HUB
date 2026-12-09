package com.diplomastudyhub.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.authentication.CatalogDropdownSelector
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BookmarkEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.ui.CategoryPill
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.ui.SkeletonMaterialList
import com.diplomastudyhub.core.ui.StudyMaterialCard
import com.diplomastudyhub.core.util.IndiaAcademicCatalogSeed
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.updater.GitHubReleaseInfo
import com.example.BuildConfig
import com.example.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentMaterialsScreen(
    materialsState: UiState<List<StudyMaterial>>,
    filterState: MaterialFilterState,
    branches: List<BranchEntity>,
    subjects: List<SubjectEntity>,
    boards: List<BoardEntity>,
    colleges: List<CollegeEntity>,
    bookmarkedIds: Set<String>,
    onQueryChange: (String) -> Unit,
    onBranchSelect: (String) -> Unit,
    onSemesterSelect: (Int?) -> Unit,
    onSubjectSelect: (String) -> Unit,
    onCategorySelect: (MaterialCategory?) -> Unit,
    onBoardSelect: (String) -> Unit,
    onCollegeSelect: (String) -> Unit,
    onClearFilters: () -> Unit,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onToggleBookmark: (StudyMaterial) -> Unit,
    onRetry: () -> Unit,
) {
    var showAdvancedFilters by remember { mutableStateOf(false) }
    val branchOptions = remember(branches) {
        listOf("" to "All Branches") + if (branches.isNotEmpty()) {
            branches.map { it.id to "${it.shortCode} — ${it.name}" }
        } else {
            IndiaAcademicCatalogSeed.initialBranches.map { it.id to "${it.shortCode} — ${it.name}" }
        }
    }
    val boardOptions = remember(boards) {
        listOf("" to "All Boards") + if (boards.isNotEmpty()) {
            boards.map { it.id to "${it.shortCode} — ${it.name}" }
        } else {
            IndiaAcademicCatalogSeed.initialBoards.map { it.id to "${it.shortCode} — ${it.name}" }
        }
    }
    val collegeOptions = remember(colleges, filterState.boardId) {
        listOf("" to "All Colleges") + colleges
            .filter { filterState.boardId.isBlank() || it.boardId == filterState.boardId }
            .map { it.id to it.name }
    }
    val subjectOptions = remember(subjects, filterState.branchId, filterState.semester) {
        listOf("" to "All Subjects") + subjects
            .filter { filterState.branchId.isBlank() || it.branchId == filterState.branchId }
            .filter { filterState.semester == null || it.semester == filterState.semester }
            .map { it.id to "${it.code} — ${it.name}" }
    }

    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 14.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            item {
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Materials",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.align(Alignment.CenterVertically),
                    )
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        TextButton(
                            onClick = { showAdvancedFilters = !showAdvancedFilters },
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("materials_toggle_filters"),
                        ) {
                            Icon(Icons.Filled.FilterList, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text(if (showAdvancedFilters) "Hide" else "Filters")
                        }
                        if (filterState != MaterialFilterState()) {
                            TextButton(
                                onClick = onClearFilters,
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) { Text("Reset") }
                        }
                    }
                }
            }

            item {
                OutlinedTextField(
                    value = filterState.query,
                    onValueChange = onQueryChange,
                    placeholder = { Text("Search title, subject, code") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.cd_search)) },
                    trailingIcon = {
                        if (filterState.query.isNotBlank()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("materials_search_input"),
                )
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterState.category == null,
                            onClick = { onCategorySelect(null) },
                            label = { Text("All") },
                        )
                    }
                    items(MaterialCategory.entries) { cat ->
                        FilterChip(
                            selected = filterState.category == cat,
                            onClick = { onCategorySelect(if (filterState.category == cat) null else cat) },
                            label = { Text(cat.shortLabel) },
                            modifier = Modifier.testTag("materials_cat_${cat.name}"),
                        )
                    }
                }
            }

            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = filterState.semester == null,
                            onClick = { onSemesterSelect(null) },
                            label = { Text("Any Sem") },
                        )
                    }
                    items((1..6).toList()) { sem ->
                        FilterChip(
                            selected = filterState.semester == sem,
                            onClick = { onSemesterSelect(if (filterState.semester == sem) null else sem) },
                            label = { Text("Sem $sem") },
                        )
                    }
                }
            }

            if (showAdvancedFilters) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            CatalogDropdownSelector(
                                label = "Branch",
                                selectedLabel = branchOptions.firstOrNull { it.first == filterState.branchId }?.second ?: "All Branches",
                                options = branchOptions,
                                onSelect = onBranchSelect,
                                testTag = "filter_branch_dropdown",
                            )
                            CatalogDropdownSelector(
                                label = "Subject",
                                selectedLabel = subjectOptions.firstOrNull { it.first == filterState.subjectId }?.second ?: "All Subjects",
                                options = subjectOptions,
                                onSelect = onSubjectSelect,
                                testTag = "filter_subject_dropdown",
                            )
                            CatalogDropdownSelector(
                                label = "Board",
                                selectedLabel = boardOptions.firstOrNull { it.first == filterState.boardId }?.second ?: "All Boards",
                                options = boardOptions,
                                onSelect = onBoardSelect,
                                testTag = "filter_board_dropdown",
                            )
                            CatalogDropdownSelector(
                                label = "College",
                                selectedLabel = collegeOptions.firstOrNull { it.first == filterState.collegeId }?.second ?: "All Colleges",
                                options = collegeOptions,
                                onSelect = onCollegeSelect,
                                testTag = "filter_college_dropdown",
                            )
                        }
                    }
                }
            }

            when (materialsState) {
                is UiState.Loading -> item { SkeletonMaterialList(count = 4) }
                is UiState.Error -> item { ErrorRetryCard(message = materialsState.message, onRetry = onRetry) }
                is UiState.Success -> {
                    if (materialsState.data.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Materials Found",
                                subtitle = "Try clearing active filters.",
                                actionLabel = "Reset",
                                onAction = onClearFilters,
                            )
                        }
                    } else {
                        items(materialsState.data, key = { it.id }) { material ->
                            StudyMaterialCard(
                                material = material,
                                isBookmarked = material.id in bookmarkedIds,
                                onReadClick = { onOpenMaterialPdf(material) },
                                onBookmarkToggle = { onToggleBookmark(material) },
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentBookmarksScreen(
    bookmarks: List<BookmarkEntity>,
    onOpenMaterialById: (materialId: String, title: String) -> Unit,
    onRemoveBookmark: (bookmarkId: String) -> Unit,
    onBrowseMaterials: () -> Unit,
) {
    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 14.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Text(
                    text = "Bookmarks",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            if (bookmarks.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Bookmarks",
                        subtitle = "Save materials for quick access.",
                        actionLabel = "Browse",
                        onAction = onBrowseMaterials,
                    )
                }
            } else {
                items(bookmarks, key = { it.id }) { bm ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                CategoryPill(bm.parsedCategory.shortLabel)
                                ScopePill("SEM ${bm.semester}")
                            }
                            Text(
                                text = bm.materialTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${bm.subjectName} • ${bm.branchName}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            FlowRow(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                OutlinedButton(
                                    onClick = { onRemoveBookmark(bm.id) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Remove")
                                }
                                Button(
                                    onClick = { onOpenMaterialById(bm.materialId, bm.materialTitle) },
                                    modifier = Modifier.heightIn(min = 48.dp),
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Read PDF")
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudentProfileScreen(
    user: UserProfile,
    states: List<StateEntity>,
    boards: List<BoardEntity>,
    colleges: List<CollegeEntity>,
    branches: List<BranchEntity>,
    themePreference: ThemePreference,
    isSaving: Boolean,
    availableUpdateRelease: GitHubReleaseInfo? = null,
    onOpenUpdatePopup: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onSavePreferences: (String, String, String, String, String, Int) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onOpenNotifications: () -> Unit,
    onOpenStaffPortal: () -> Unit,
    onOpenAdminPortal: () -> Unit,
    onSignOut: () -> Unit,
) {
    val stateOptions = remember(states) {
        if (states.isNotEmpty()) states.map { it.id to it.name }
        else IndiaAcademicCatalogSeed.allStatesAndUTs.map { it.id to it.name }
    }
    val branchOptions = remember(branches) {
        if (branches.isNotEmpty()) branches.map { it.id to "${it.shortCode} — ${it.name}" }
        else IndiaAcademicCatalogSeed.initialBranches.map { it.id to "${it.shortCode} — ${it.name}" }
    }

    var displayName by remember(user.displayName) { mutableStateOf(user.displayName) }
    var stateId by remember(user.stateId) { mutableStateOf(user.stateId) }
    var boardId by remember(user.boardId) { mutableStateOf(user.boardId) }
    var collegeId by remember(user.collegeId) { mutableStateOf(user.collegeId) }
    var branchId by remember(user.branchId) { mutableStateOf(user.branchId) }
    var semester by remember(user.semester) { mutableIntStateOf(user.semester.coerceIn(1, 6)) }

    val boardOptions = remember(boards, stateId) {
        if (boards.isNotEmpty()) {
            boards.filter { stateId.isBlank() || it.stateId == stateId }
                .map { it.id to "${it.shortCode} — ${it.name}" }
        } else {
            IndiaAcademicCatalogSeed.initialBoards.filter { stateId.isBlank() || it.stateId == stateId }
                .map { it.id to "${it.shortCode} — ${it.name}" }
        }
    }
    val collegeOptions = remember(colleges, boardId) {
        if (colleges.isNotEmpty()) {
            colleges.filter { boardId.isBlank() || it.boardId == boardId }.map { it.id to it.name }
        } else {
            IndiaAcademicCatalogSeed.initialColleges.filter { boardId.isBlank() || it.boardId == boardId }
                .map { it.id to it.name }
        }
    }

    ResponsiveScreenContainer(maxContentWidth = 680.dp) { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 14.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // Account summary card
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = user.displayName.ifBlank { "Student" },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            color = MaterialTheme.colorScheme.primary,
                            shape = RoundedCornerShape(8.dp),
                        ) {
                            Text(
                                text = user.parsedRole.displayLabel.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            )
                        }
                    }
                    Text(
                        text = user.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            // Role portals (strictly for Staff / Super Admin)
            if (RoleGuard.canAccessStaffDashboard(user) || RoleGuard.canAccessAdminDashboard(user)) {
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.secondaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Text(
                            text = "Workspaces",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                        if (RoleGuard.canAccessStaffDashboard(user)) {
                            Button(
                                onClick = onOpenStaffPortal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_staff_dashboard_button"),
                            ) {
                                Icon(Icons.Filled.UploadFile, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Staff Portal", textAlign = TextAlign.Center)
                            }
                        }
                        if (RoleGuard.canAccessAdminDashboard(user)) {
                            Button(
                                onClick = onOpenAdminPortal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 48.dp)
                                    .testTag("open_admin_dashboard_button"),
                            ) {
                                Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(8.dp))
                                Text("Admin Console", textAlign = TextAlign.Center)
                            }
                        }
                    }
                }
            }

            // Academic Preferences
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Profile", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it },
                        label = { Text("Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    CatalogDropdownSelector(
                        label = "State / UT",
                        selectedLabel = stateOptions.firstOrNull { it.first == stateId }?.second ?: "Select State",
                        options = stateOptions,
                        onSelect = { stateId = it; boardId = ""; collegeId = "" },
                        testTag = "profile_state_dropdown",
                    )
                    CatalogDropdownSelector(
                        label = "Board",
                        selectedLabel = boardOptions.firstOrNull { it.first == boardId }?.second ?: "Select Board",
                        options = boardOptions,
                        onSelect = { boardId = it; collegeId = "" },
                        testTag = "profile_board_dropdown",
                    )
                    CatalogDropdownSelector(
                        label = "College",
                        selectedLabel = collegeOptions.firstOrNull { it.first == collegeId }?.second ?: "Select College",
                        options = collegeOptions,
                        onSelect = { collegeId = it },
                        testTag = "profile_college_dropdown",
                    )
                    CatalogDropdownSelector(
                        label = "Branch",
                        selectedLabel = branchOptions.firstOrNull { it.first == branchId }?.second ?: "Select Branch",
                        options = branchOptions,
                        onSelect = { branchId = it },
                        testTag = "profile_branch_dropdown",
                    )
                    Text("Semester", style = MaterialTheme.typography.labelMedium)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        (1..6).forEach { sem ->
                            FilterChip(
                                selected = semester == sem,
                                onClick = { semester = sem },
                                label = { Text("Sem $sem") },
                            )
                        }
                    }
                    Button(
                        onClick = { onSavePreferences(displayName, stateId, boardId, collegeId, branchId, semester) },
                        enabled = !isSaving,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_save_button"),
                    ) {
                        if (isSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Text("Save", textAlign = TextAlign.Center)
                        }
                    }
                }
            }

            // Settings & App Info
            Card(
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(Icons.Filled.DarkMode, contentDescription = null, modifier = Modifier.size(20.dp))
                        Text("Theme", style = MaterialTheme.typography.titleMedium)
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
                                modifier = Modifier.testTag("theme_chip_${pref.name}"),
                            )
                        }
                    }
                    HorizontalDivider()
                    OutlinedButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.Notifications, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Notifications", textAlign = TextAlign.Center)
                    }
                    HorizontalDivider()
                    Text(
                        text = "Version ${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    if (availableUpdateRelease != null) {
                        Button(
                            onClick = onOpenUpdatePopup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_install_update_button"),
                        ) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Update (${availableUpdateRelease.tagName})", textAlign = TextAlign.Center)
                        }
                    } else {
                        OutlinedButton(
                            onClick = onCheckForUpdates,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag("profile_check_updates_button"),
                        ) {
                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check Updates", textAlign = TextAlign.Center)
                        }
                    }
                    OutlinedButton(
                        onClick = onSignOut,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("profile_sign_out_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Logout,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = stringResource(R.string.sign_out),
                            color = MaterialTheme.colorScheme.error,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}
