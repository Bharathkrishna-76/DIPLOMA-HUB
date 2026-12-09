package com.diplomastudyhub.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.ui.BrandLogoMark
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ResponsiveWidthTier
import com.diplomastudyhub.core.ui.SkeletonMaterialList
import com.diplomastudyhub.core.ui.StudyMaterialCard
import com.diplomastudyhub.core.util.IndiaAcademicCatalogSeed
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.updater.GitHubReleaseInfo
import com.diplomastudyhub.updater.HomeUpdateAvailableCard
import com.example.R

@Composable
fun StudentHomeScreen(
    user: UserProfile,
    branches: List<BranchEntity>,
    boards: List<BoardEntity>,
    colleges: List<CollegeEntity>,
    materialsState: UiState<List<StudyMaterial>>,
    bookmarkedIds: Set<String>,
    notifications: List<AppNotification>,
    selectedSemester: Int?,
    searchQuery: String,
    availableUpdateRelease: GitHubReleaseInfo? = null,
    onOpenUpdatePopup: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSearchSubmit: () -> Unit,
    onSelectSemester: (Int?) -> Unit,
    onOpenBranch: (String) -> Unit,
    onOpenAllMaterials: () -> Unit,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onToggleBookmark: (StudyMaterial) -> Unit,
    onOpenNotifications: () -> Unit,
    onRetry: () -> Unit,
) {
    val activeBranchName = remember(branches, user.branchId) {
        branches.firstOrNull { it.id == user.branchId }?.shortCode
            ?: IndiaAcademicCatalogSeed.initialBranches.firstOrNull { it.id == user.branchId }?.shortCode
            ?: "All Branches"
    }
    val activeCollegeOrBoard = remember(colleges, boards, user.collegeId, user.boardId) {
        colleges.firstOrNull { it.id == user.collegeId }?.name
            ?: boards.firstOrNull { it.id == user.boardId }?.shortCode
            ?: "All India"
    }

    val displayBranches = remember(branches) {
        if (branches.isNotEmpty()) branches
        else IndiaAcademicCatalogSeed.initialBranches.map {
            BranchEntity(id = it.id, name = it.name, shortCode = it.shortCode, description = it.description, totalSemesters = it.totalSemesters)
        }
    }

    val allMaterials = (materialsState as? UiState.Success)?.data.orEmpty()
    val semesterFiltered = remember(allMaterials, selectedSemester) {
        if (selectedSemester == null) allMaterials
        else allMaterials.filter { it.semester == selectedSemester }
    }
    val recentMaterials = remember(semesterFiltered) { semesterFiltered.take(8) }

    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        val branchCardWidth = if (metrics.widthTier == ResponsiveWidthTier.NARROW) 144.dp else 160.dp

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            // 1. Clean Compact Header
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    BrandLogoMark(size = 42.dp, cornerRadius = 11.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = user.displayName.ifBlank { stringResource(R.string.app_name) },
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                        Text(
                            text = "$activeCollegeOrBoard • $activeBranchName",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    IconButton(
                        onClick = onOpenNotifications,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("home_notifications_button"),
                    ) {
                        BadgedBox(
                            badge = {
                                if (notifications.isNotEmpty()) {
                                    Badge { Text("${notifications.size.coerceAtMost(9)}") }
                                }
                            }
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = stringResource(R.string.cd_notifications),
                                tint = MaterialTheme.colorScheme.onBackground,
                            )
                        }
                    }
                }
            }

            if (availableUpdateRelease != null) {
                item(key = "home_update_available") {
                    HomeUpdateAvailableCard(
                        release = availableUpdateRelease,
                        onOpenUpdatePopup = onOpenUpdatePopup,
                    )
                }
            }

            // 2. Search Bar
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChange,
                    placeholder = { Text("Search notes, codes, PYQs") },
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = stringResource(R.string.cd_search))
                    },
                    trailingIcon = {
                        if (searchQuery.isNotBlank()) {
                            IconButton(onClick = { onSearchQueryChange("") }) {
                                Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_clear_search))
                            }
                        } else {
                            IconButton(
                                onClick = onSearchSubmit,
                                modifier = Modifier.testTag("home_search_go_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = "Browse materials")
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("home_search_input"),
                )
            }

            // 3. Semester Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSemester == null,
                            onClick = { onSelectSemester(null) },
                            label = { Text("All") },
                            modifier = Modifier.testTag("home_sem_all"),
                        )
                    }
                    items((1..6).toList()) { sem ->
                        FilterChip(
                            selected = selectedSemester == sem,
                            onClick = { onSelectSemester(if (selectedSemester == sem) null else sem) },
                            label = { Text("Sem $sem") },
                            modifier = Modifier.testTag("home_sem_$sem"),
                        )
                    }
                }
            }

            // 4. Compact Branches Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Branches",
                        actionText = "View All",
                        onAction = onOpenAllMaterials,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(displayBranches.take(8), key = { it.id }) { branch ->
                            Card(
                                shape = RoundedCornerShape(14.dp),
                                colors = CardDefaults.cardColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                                ),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                                modifier = Modifier
                                    .width(branchCardWidth)
                                    .clickable { onOpenBranch(branch.id) }
                                    .testTag("home_branch_card_${branch.id}"),
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(8.dp),
                                    ) {
                                        Text(
                                            text = branch.shortCode,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                                        )
                                    }
                                    Text(
                                        text = branch.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 5. Latest Announcement (compact)
            if (notifications.isNotEmpty()) {
                item {
                    val latest = notifications.first()
                    Card(
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenNotifications),
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Notifications,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onTertiaryContainer,
                                modifier = Modifier.size(18.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = latest.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onTertiaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (latest.body.isNotBlank()) {
                                    Text(
                                        text = latest.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 6. Recent Materials
            item {
                SectionHeader(
                    title = "Recent Materials",
                    actionText = "View All",
                    onAction = onOpenAllMaterials,
                )
            }

            when (materialsState) {
                is UiState.Loading -> item { SkeletonMaterialList(count = 3) }
                is UiState.Error -> item { ErrorRetryCard(message = materialsState.message, onRetry = onRetry) }
                is UiState.Success -> {
                    if (recentMaterials.isEmpty()) {
                        item {
                            EmptyStateCard(
                                title = "No Materials Yet",
                                subtitle = "Published notes and papers appear here.",
                                actionLabel = "Browse",
                                onAction = onOpenAllMaterials,
                            )
                        }
                    } else {
                        items(recentMaterials, key = { "recent_${it.id}" }) { material ->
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
fun StudentBranchesScreen(
    branches: List<BranchEntity>,
    subjects: List<SubjectEntity>,
    onSelectSubjectMaterials: (branchId: String, semester: Int, subjectId: String) -> Unit,
    onSelectBranchMaterials: (branchId: String, semester: Int) -> Unit,
) {
    val displayBranches = remember(branches) {
        if (branches.isNotEmpty()) branches
        else IndiaAcademicCatalogSeed.initialBranches.map {
            BranchEntity(id = it.id, name = it.name, shortCode = it.shortCode, description = it.description, totalSemesters = it.totalSemesters)
        }
    }
    val displaySubjects = remember(subjects) {
        if (subjects.isNotEmpty()) subjects
        else IndiaAcademicCatalogSeed.initialSubjects.map {
            SubjectEntity(id = it.id, name = it.name, code = it.code, branchId = it.branchId, semester = it.semester)
        }
    }

    var selectedBranchId by remember(displayBranches) {
        mutableStateOf(displayBranches.firstOrNull()?.id.orEmpty())
    }
    var selectedSemester by remember { mutableIntStateOf(3) }

    val selectedBranch = displayBranches.firstOrNull { it.id == selectedBranchId }
    val matchingSubjects = remember(displaySubjects, selectedBranchId, selectedSemester) {
        displaySubjects.filter { it.branchId == selectedBranchId && it.semester == selectedSemester }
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
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            item {
                Text(
                    text = "Branches",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                )
            }

            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    displayBranches.forEach { branch ->
                        FilterChip(
                            selected = branch.id == selectedBranchId,
                            onClick = { selectedBranchId = branch.id },
                            label = {
                                Text(
                                    text = branch.shortCode,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            modifier = Modifier.testTag("branches_chip_${branch.id}"),
                        )
                    }
                }
            }

            if (selectedBranch != null) {
                item {
                    Card(
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = selectedBranch.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items((1..selectedBranch.totalSemesters.coerceIn(1, 8)).toList()) { sem ->
                                    FilterChip(
                                        selected = selectedSemester == sem,
                                        onClick = { selectedSemester = sem },
                                        label = { Text("Sem $sem") },
                                        modifier = Modifier.testTag("branches_sem_$sem"),
                                    )
                                }
                            }
                        }
                    }
                }

                item {
                    SectionHeader(
                        title = "Sem $selectedSemester Subjects",
                        actionText = "View All",
                        onAction = { onSelectBranchMaterials(selectedBranch.id, selectedSemester) },
                    )
                }

                if (matchingSubjects.isEmpty()) {
                    item {
                        EmptyStateCard(
                            title = "No Subjects for Sem $selectedSemester",
                            subtitle = "",
                            actionLabel = "View PDFs",
                            onAction = { onSelectBranchMaterials(selectedBranch.id, selectedSemester) },
                        )
                    }
                } else {
                    items(matchingSubjects, key = { it.id }) { subject ->
                        Card(
                            shape = RoundedCornerShape(14.dp),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onSelectSubjectMaterials(selectedBranch.id, selectedSemester, subject.id)
                                }
                                .testTag("subject_card_${subject.id}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = subject.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.secondary,
                                    )
                                    Text(
                                        text = subject.name,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Open subject materials",
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionHeader(
    title: String,
    actionText: String,
    onAction: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = onAction,
            modifier = Modifier.heightIn(min = 48.dp),
        ) {
            Text(
                text = actionText,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
