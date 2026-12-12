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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.FilterList
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.authentication.CatalogDropdownSelector
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.Lock
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BookmarkEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.SemesterEntity
import com.diplomastudyhub.core.model.StateEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.model.UserRole
import com.diplomastudyhub.core.theme.AccentPalette
import com.diplomastudyhub.core.theme.ThemePreference
import com.diplomastudyhub.core.ui.BrandLogoMark
import com.diplomastudyhub.core.ui.CategoryPill
import com.diplomastudyhub.core.ui.ColorfulPillTabs
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.GradientHeroCard
import com.diplomastudyhub.core.ui.PaletteSwatchChip
import com.diplomastudyhub.core.ui.ReferFriendsCard
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.ui.SkeletonMaterialList
import com.diplomastudyhub.core.ui.StudyMaterialCard
import com.diplomastudyhub.core.util.FormatUtils
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.data.local.DocumentNoteEntry
import com.diplomastudyhub.data.local.OfflineVaultEntry
import com.diplomastudyhub.security.RoleGuard
import com.diplomastudyhub.updater.GitHubReleaseInfo
import com.example.BuildConfig
import com.example.R

private enum class MaterialSortOption(val label: String) {
    NEWEST("Newest"),
    POPULAR("Popular"),
    TITLE_AZ("A–Z"),
}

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
    customCategories: List<CategoryEntity> = emptyList(),
    onCategoryCodeSelect: ((String?) -> Unit)? = null,
    semesters: List<SemesterEntity> = emptyList(),
) {
    var showAdvancedFilters by remember { mutableStateOf(false) }
    var sortOption by remember { mutableStateOf(MaterialSortOption.NEWEST) }
    val semesterNumbers = remember(semesters) {
        semesters.map { it.number }.filter { it in 1..8 }.distinct().sorted().ifEmpty { (1..6).toList() }
    }

    val branchOptions = remember(branches) {
        listOf("" to "All Branches") + branches.map { it.id to "${it.shortCode} — ${it.name}" }
    }
    val collegeOptions = remember(colleges) {
        listOf("" to "All Institutions") + colleges.map { it.id to it.name }
    }
    val subjectOptions = remember(subjects, filterState.branchId, filterState.semester) {
        listOf("" to "All Subjects") + subjects
            .filter { filterState.branchId.isBlank() || it.branchId == filterState.branchId }
            .filter { filterState.semester == null || it.semester == filterState.semester }
            .map { it.id to "${it.code} — ${it.name}" }
    }

    // Combined list of (code?, label, testTag) starting with "All"
    val allCategoryEntries = remember(customCategories) {
        val builtIns = MaterialCategory.entries.map { Triple<String?, String, String>(it.name, it.shortLabel, "materials_cat_${it.name}") }
        val builtInCodes = MaterialCategory.entries.map { it.name.uppercase() }.toSet()
        val customs = customCategories
            .filter { it.code.uppercase() !in builtInCodes && it.name.isNotBlank() }
            .map { Triple<String?, String, String>(it.code.ifBlank { it.name }, it.name, "materials_cat_${it.id}") }
        listOf(Triple<String?, String, String>(null, "All", "materials_cat_all")) + builtIns + customs
    }
    val categoryTabs = remember(allCategoryEntries) {
        allCategoryEntries.map { it.second to it.third }
    }
    val activeCategoryCode = filterState.categoryCode ?: filterState.category?.name
    val selectedCategoryIndex = remember(activeCategoryCode, allCategoryEntries) {
        if (activeCategoryCode.isNullOrBlank()) 0
        else allCategoryEntries.indexOfFirst { it.first.equals(activeCategoryCode, ignoreCase = true) }.coerceAtLeast(0)
    }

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
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    Text(
                        text = "Library",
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
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.primary,
                        )
                    },
                    trailingIcon = {
                        if (filterState.query.isNotBlank()) {
                            IconButton(onClick = { onQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_search))
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("materials_search_input"),
                )
            }

            // Colorful category tabs (built-in + Admin/Staff custom categories)
            item {
                ColorfulPillTabs(
                    items = categoryTabs,
                    selectedIndex = selectedCategoryIndex,
                    onSelect = { idx ->
                        val pickedCode = allCategoryEntries.getOrNull(idx)?.first
                        val nextCode = if (pickedCode != null && pickedCode.equals(activeCategoryCode, ignoreCase = true)) {
                            null
                        } else {
                            pickedCode
                        }
                        if (onCategoryCodeSelect != null) {
                            onCategoryCodeSelect(nextCode)
                        } else {
                            val builtIn = nextCode?.let { raw -> MaterialCategory.entries.firstOrNull { it.name == raw } }
                            onCategorySelect(builtIn)
                        }
                    },
                    contentPadding = PaddingValues(0.dp),
                )
            }

            // Semester & Sort row
            item {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    item {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Sort,
                            contentDescription = "Sort",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    items(MaterialSortOption.entries) { opt ->
                        FilterChip(
                            selected = sortOption == opt,
                            onClick = { sortOption = opt },
                            label = { Text(opt.label) },
                        )
                    }
                    item {
                        FilterChip(
                            selected = filterState.semester == null,
                            onClick = { onSemesterSelect(null) },
                            label = { Text("Any Sem") },
                        )
                    }
                    items(semesterNumbers) { sem ->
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
                    GlassSurfaceCard(
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = 14.dp,
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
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
                            if (colleges.isNotEmpty()) {
                                CatalogDropdownSelector(
                                    label = "Institution",
                                    selectedLabel = collegeOptions.firstOrNull { it.first == filterState.collegeId }?.second ?: "All Institutions",
                                    options = collegeOptions,
                                    onSelect = onCollegeSelect,
                                    testTag = "filter_college_dropdown",
                                )
                            }
                        }
                    }
                }
            }

            when (materialsState) {
                is UiState.Loading -> item { SkeletonMaterialList(count = 4) }
                is UiState.Error -> item { ErrorRetryCard(message = materialsState.message, onRetry = onRetry) }
                is UiState.Success -> {
                    val sortedMaterials = when (sortOption) {
                        MaterialSortOption.NEWEST -> materialsState.data
                        MaterialSortOption.POPULAR -> materialsState.data.sortedByDescending { it.viewCount }
                        MaterialSortOption.TITLE_AZ -> materialsState.data.sortedBy { it.title.lowercase() }
                    }
                    if (sortedMaterials.isEmpty()) {
                        val hasFilters = filterState != MaterialFilterState()
                        item {
                            EmptyStateCard(
                                title = "Coming Soon ✨",
                                subtitle = if (filterState.query.isNotBlank()) {
                                    "No documents match your search yet — new study materials are being uploaded soon! 📚🚀"
                                } else if (hasFilters) {
                                    "Study notes & papers for this section will be uploaded shortly. Stay tuned! 🎓🚀"
                                } else {
                                    "Study notes, question papers & lab manuals are on the way. Stay tuned! 🎓🚀"
                                },
                                actionLabel = if (hasFilters) "Reset Filters" else null,
                                onAction = if (hasFilters) onClearFilters else null,
                                emojiBadge = if (filterState.query.isNotBlank()) "🔍" else "📚",
                            )
                        }
                    } else {
                        items(sortedMaterials, key = { it.id }) { material ->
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
    offlineEntries: List<OfflineVaultEntry> = emptyList(),
    documentNotes: List<DocumentNoteEntry> = emptyList(),
    onOpenOfflineEntry: (OfflineVaultEntry) -> Unit = { onOpenMaterialById(it.materialId, it.title) },
    onRemoveOfflineEntry: (String) -> Unit = {},
    onDeleteDocumentNote: (String) -> Unit = {},
) {
    var selectedSection by remember { mutableIntStateOf(0) }
    val savedTabs = remember(bookmarks.size, offlineEntries.size, documentNotes.size) {
        listOf(
            "Bookmarks (${bookmarks.size})" to "saved_tab_bookmarks",
            "Offline Locker (${offlineEntries.size})" to "saved_tab_offline",
            "My Notes (${documentNotes.size})" to "saved_tab_notes",
        )
    }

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
                    text = "Saved & Study Locker",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            item {
                ColorfulPillTabs(
                    items = savedTabs,
                    selectedIndex = selectedSection,
                    onSelect = { selectedSection = it },
                    contentPadding = PaddingValues(0.dp),
                )
            }

            when (selectedSection) {
                0 -> {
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
                            GlassSurfaceCard(
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = 14.dp,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        CategoryPill(bm.categoryDisplayLabel)
                                        ScopePill("SEM ${bm.semester}")
                                    }
                                    Text(
                                        text = bm.materialTitle,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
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
                                        GradientButton(
                                            text = "Read",
                                            icon = Icons.AutoMirrored.Filled.MenuBook,
                                            onClick = { onOpenMaterialById(bm.materialId, bm.materialTitle) },
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                1 -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(Icons.Filled.Lock, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                                Text(
                                    text = "App-Private Offline Locker: Documents saved here open offline strictly inside this app — never exported or shareable.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                        }
                    }
                    if (offlineEntries.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "Offline Locker Empty",
                                subtitle = "Open any document and tap the cloud-save icon to read it offline inside the app.",
                                actionLabel = "Browse Library",
                                onAction = onBrowseMaterials,
                            )
                        }
                    } else {
                        items(offlineEntries, key = { "offline_${it.materialId}" }) { entry ->
                            GlassSurfaceCard(
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = 14.dp,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                    ) {
                                        CategoryPill(entry.format.badge)
                                        ScopePill("OFFLINE VIEW ONLY")
                                        if (entry.fileSizeBytes > 0L) {
                                            ScopePill(FormatUtils.formatFileSize(entry.fileSizeBytes))
                                        }
                                    }
                                    Text(
                                        text = entry.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    if (entry.subjectName.isNotBlank() || entry.branchName.isNotBlank()) {
                                        Text(
                                            text = listOf(entry.subjectName, entry.branchName).filter { it.isNotBlank() }.joinToString(" • "),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onRemoveOfflineEntry(entry.materialId) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Remove")
                                        }
                                        GradientButton(
                                            text = "Read Offline",
                                            icon = Icons.Filled.CloudDone,
                                            onClick = { onOpenOfflineEntry(entry) },
                                            shape = RoundedCornerShape(12.dp),
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                else -> {
                    if (documentNotes.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Study Notes Yet",
                                subtitle = "Tap the Notes icon inside the document reader to save personal revision notes.",
                                actionLabel = "Browse Library",
                                onAction = onBrowseMaterials,
                            )
                        }
                    } else {
                        items(documentNotes, key = { "note_${it.materialId}" }) { note ->
                            GlassSurfaceCard(
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = 14.dp,
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.EditNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                                        Text(
                                            text = note.materialTitle,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        if (note.pageLabel.isNotBlank()) {
                                            ScopePill(note.pageLabel)
                                        }
                                    }
                                    Text(
                                        text = note.noteText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    FlowRow(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        OutlinedButton(
                                            onClick = { onDeleteDocumentNote(note.materialId) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(6.dp))
                                            Text("Delete")
                                        }
                                        GradientButton(
                                            text = "Open Doc",
                                            icon = Icons.AutoMirrored.Filled.MenuBook,
                                            onClick = { onOpenMaterialById(note.materialId, note.materialTitle) },
                                            shape = RoundedCornerShape(12.dp),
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
    accentPalette: AccentPalette = AccentPalette.AURORA,
    isSaving: Boolean,
    availableUpdateRelease: GitHubReleaseInfo? = null,
    onOpenUpdatePopup: () -> Unit = {},
    onCheckForUpdates: () -> Unit = {},
    onSavePreferences: (String, String, String, String, String, Int) -> Unit,
    onThemeChange: (ThemePreference) -> Unit,
    onAccentPaletteChange: (AccentPalette) -> Unit = {},
    onOpenNotifications: () -> Unit,
    onOpenStaffPortal: () -> Unit,
    onOpenAdminPortal: () -> Unit,
    onSignOut: () -> Unit,
    onSaveDetailedProfile: (
        (
            displayName: String,
            mobileNumber: String,
            collegeId: String,
            collegeName: String,
            branchId: String,
            courseName: String,
            semester: Int,
        ) -> Unit
    )? = null,
    semesters: List<SemesterEntity> = emptyList(),
    githubRepoSlug: String = BuildConfig.GITHUB_RELEASES_REPO,
    onOpenReferFriends: () -> Unit = {},
    onShareFeedback: (String) -> Unit = {},
    shareInviteEnabled: Boolean = true,
) {
    val branchOptions = remember(branches) {
        branches.map { it.id to "${it.shortCode} — ${it.name}" }
    }
    val collegeOptions = remember(colleges) {
        listOf("" to "None / Enter manually") + colleges.map { it.id to it.name }
    }
    val semesterNumbers = remember(semesters) {
        semesters.map { it.number }.filter { it in 1..8 }.distinct().sorted().ifEmpty { (1..6).toList() }
    }

    var displayName by remember(user.displayName) { mutableStateOf(user.displayName) }
    var mobileNumber by remember(user.mobileNumber) { mutableStateOf(user.mobileNumber) }
    var collegeId by remember(user.collegeId) { mutableStateOf(user.collegeId) }
    var collegeName by remember(user.collegeName) { mutableStateOf(user.collegeName) }
    var branchId by remember(user.branchId) { mutableStateOf(user.branchId) }
    var courseName by remember(user.courseName) { mutableStateOf(user.courseName) }
    var semester by remember(user.semester, semesterNumbers) {
        mutableIntStateOf(user.semester.takeIf { it in semesterNumbers } ?: semesterNumbers.first())
    }

    ResponsiveScreenContainer(maxContentWidth = 680.dp) { metrics ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(
                    start = metrics.horizontalPadding,
                    end = metrics.horizontalPadding,
                    top = 14.dp,
                    bottom = 24.dp,
                ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Vibrant Gradient Profile Hero Card
            GradientHeroCard(shape = RoundedCornerShape(22.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    BrandLogoMark(size = 54.dp, cornerRadius = 15.dp)
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = user.displayName.ifBlank { "Student" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                            Surface(
                                color = Color.White.copy(alpha = 0.22f),
                                shape = RoundedCornerShape(8.dp),
                            ) {
                                Text(
                                    text = user.parsedRole.displayLabel.uppercase(),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                )
                            }
                        }
                        Text(
                            text = user.email,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.85f),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            // Role portals (strictly for Staff / Super Admin)
            if (RoleGuard.canAccessStaffDashboard(user) || RoleGuard.canAccessAdminDashboard(user)) {
                GlassSurfaceCard(shape = RoundedCornerShape(18.dp), contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Workspaces",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        if (RoleGuard.canAccessStaffDashboard(user)) {
                            GradientButton(
                                text = "Staff Portal",
                                icon = Icons.Filled.UploadFile,
                                onClick = onOpenStaffPortal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_staff_dashboard_button"),
                            )
                        }
                        if (RoleGuard.canAccessAdminDashboard(user)) {
                            GradientButton(
                                text = "Admin Console",
                                icon = Icons.Filled.AdminPanelSettings,
                                onClick = onOpenAdminPortal,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("open_admin_dashboard_button"),
                            )
                        }
                    }
                }
            }

            // Student Profile Details — strictly shown only for Student accounts
            if (user.parsedRole == UserRole.STUDENT) {
                GlassSurfaceCard(shape = RoundedCornerShape(18.dp), contentPadding = 16.dp) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Student Profile",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                        )
                        OutlinedTextField(
                            value = displayName,
                            onValueChange = { displayName = it },
                            label = { Text("Full Name") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )
                        OutlinedTextField(
                            value = mobileNumber,
                            onValueChange = { raw ->
                                mobileNumber = raw.filter { it.isDigit() || it == '+' || it == ' ' || it == '-' }.take(20)
                            },
                            label = { Text("Mobile Number") },
                            placeholder = { Text("e.g., 9876543210") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_mobile_input"),
                        )
                        if (colleges.isNotEmpty()) {
                            CatalogDropdownSelector(
                                label = "College / Institute (Optional)",
                                selectedLabel = collegeOptions.firstOrNull { it.first == collegeId }?.second ?: "None / Enter manually",
                                options = collegeOptions,
                                onSelect = { pickedId ->
                                    collegeId = pickedId
                                    val pickedName = colleges.firstOrNull { it.id == pickedId }?.name.orEmpty()
                                    if (pickedName.isNotBlank()) collegeName = pickedName
                                },
                                testTag = "profile_college_dropdown",
                            )
                        }
                        OutlinedTextField(
                            value = collegeName,
                            onValueChange = { collegeName = it.take(180) },
                            label = { Text("College / Institute Name (Optional)") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_college_name_input"),
                        )
                        CatalogDropdownSelector(
                            label = "Course / Branch",
                            selectedLabel = branchOptions.firstOrNull { it.first == branchId }?.second
                                ?: if (branchOptions.isEmpty()) "No branches created by Admin yet" else "Select Branch",
                            options = branchOptions,
                            onSelect = { pickedId ->
                                branchId = pickedId
                                val matchedName = branches.firstOrNull { it.id == pickedId }?.name.orEmpty()
                                if (matchedName.isNotBlank()) courseName = matchedName
                            },
                            testTag = "profile_branch_dropdown",
                            emptyPlaceholder = "No branches created by Admin yet",
                        )
                        OutlinedTextField(
                            value = courseName,
                            onValueChange = { courseName = it.take(120) },
                            label = { Text("Course / Specialization") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_course_input"),
                        )
                        Text("Semester", style = MaterialTheme.typography.labelMedium)
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            semesterNumbers.forEach { sem ->
                                FilterChip(
                                    selected = semester == sem,
                                    onClick = { semester = sem },
                                    label = { Text("Sem $sem") },
                                )
                            }
                        }
                        GradientButton(
                            text = "Save",
                            enabled = !isSaving,
                            isLoading = isSaving,
                            onClick = {
                                if (onSaveDetailedProfile != null) {
                                    onSaveDetailedProfile(
                                        displayName,
                                        mobileNumber,
                                        collegeId,
                                        collegeName,
                                        branchId,
                                        courseName,
                                        semester,
                                    )
                                } else {
                                    onSavePreferences(displayName, "", "", collegeId, branchId, semester)
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_save_button"),
                        )
                    }
                }
            }

            // Refer to Friends Card (only when Admin enables Share & Invite)
            if (shareInviteEnabled) {
                ReferFriendsCard(
                    user = user,
                    githubRepoSlug = githubRepoSlug,
                    branchLabel = courseName.ifBlank {
                        branches.firstOrNull { it.id == branchId }?.name.orEmpty()
                    },
                    onOpenFullSheet = onOpenReferFriends,
                    onFeedback = onShareFeedback,
                )
            }

            // Theme & Color Palette Customizer + App Actions
            GlassSurfaceCard(shape = RoundedCornerShape(18.dp), contentPadding = 16.dp) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.DarkMode,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Theme Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            Icons.Filled.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text("Color Palette", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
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
                                modifier = Modifier.testTag("palette_chip_${palette.name}"),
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
                        GradientButton(
                            text = "Update (${availableUpdateRelease.tagName})",
                            icon = Icons.Filled.SystemUpdate,
                            onClick = onOpenUpdatePopup,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("profile_install_update_button"),
                        )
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
