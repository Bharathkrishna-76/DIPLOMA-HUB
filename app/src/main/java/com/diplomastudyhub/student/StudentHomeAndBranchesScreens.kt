package com.diplomastudyhub.student

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.AccountBalance
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Engineering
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.BoardEntity
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.model.SubjectEntity
import com.diplomastudyhub.core.model.UserProfile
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
        branches.firstOrNull { it.id == user.branchId }?.name
            ?: IndiaAcademicCatalogSeed.initialBranches.firstOrNull { it.id == user.branchId }?.name
            ?: "All Diploma Branches"
    }
    val activeCollegeOrBoard = remember(colleges, boards, user.collegeId, user.boardId) {
        colleges.firstOrNull { it.id == user.collegeId }?.name
            ?: boards.firstOrNull { it.id == user.boardId }?.shortCode
            ?: "All India Catalog"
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
    val recentMaterials = remember(semesterFiltered) { semesterFiltered.take(5) }
    val importantPapers = remember(semesterFiltered) {
        semesterFiltered.filter {
            it.parsedCategory == MaterialCategory.IMPORTANT_QUESTIONS ||
                it.parsedCategory == MaterialCategory.PREVIOUS_PAPER ||
                it.parsedCategory == MaterialCategory.MODEL_PAPER
        }.take(4)
    }
    val popularMaterials = remember(semesterFiltered) {
        semesterFiltered.sortedByDescending { it.viewCount }.take(4)
    }

    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        val branchCardWidth = if (metrics.widthTier == ResponsiveWidthTier.NARROW) 152.dp else 172.dp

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
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            // 1. Welcome Hero Header — dynamically expands with system font scale
            item {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(IntrinsicSize.Min)
                        .heightIn(min = 164.dp)
                        .clip(RoundedCornerShape(22.dp))
                ) {
                    Image(
                        painter = painterResource(id = R.drawable.img_hero_academic_1796673432045),
                        contentDescription = stringResource(R.string.cd_hero_banner),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.matchParentSize(),
                    )
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(Color(0xF00B2545), Color(0xBB0B2545), Color(0x88133C6D))
                                )
                            )
                    )
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.Top,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Welcome back,",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFFFD89C),
                                )
                                Text(
                                    text = user.displayName.ifBlank { "Diploma Scholar" },
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = Color.White,
                                    maxLines = 2,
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
                                        tint = Color.White,
                                    )
                                }
                            }
                        }

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Surface(
                                color = Color(0x2EFFFFFF),
                                shape = RoundedCornerShape(10.dp),
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AccountBalance,
                                        contentDescription = null,
                                        tint = Color(0xFFFFD89C),
                                        modifier = Modifier.size(15.dp),
                                    )
                                    Text(
                                        text = "$activeCollegeOrBoard • $activeBranchName",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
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

        // 2. Quick Search Bar
        item {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchQueryChange,
                placeholder = { Text("Search notes, subject codes (CS301), PYQs...") },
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
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("home_search_input"),
            )
        }

        // 3. Semester Selector Strip
        item {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Quick Semester Filter",
                    style = MaterialTheme.typography.titleSmall,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedSemester == null,
                            onClick = { onSelectSemester(null) },
                            label = { Text("All Sems") },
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
        }

        // 4. Branch Cards Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                SectionHeader(
                    title = "Diploma Branches",
                    actionText = "Explore all",
                    onAction = onOpenAllMaterials,
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(displayBranches.take(8), key = { it.id }) { branch ->
                        Card(
                            shape = RoundedCornerShape(18.dp),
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
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Engineering,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(19.dp),
                                        )
                                    }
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
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                        )
                                    }
                                }
                                Text(
                                    text = branch.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = "${branch.totalSemesters} Semesters",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 5. Latest Announcement Banner (if available)
        if (notifications.isNotEmpty()) {
            item {
                val latest = notifications.first()
                Card(
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotifications),
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Notifications,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = latest.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = latest.body,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.85f),
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                }
            }
        }

        // 6. Recently Added Materials
        item {
            SectionHeader(
                title = "Recently Added Materials",
                actionText = "See all",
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
                            title = "No Published Materials Yet",
                            subtitle = "Approved study notes, lab manuals, and question papers published by verified Staff and Super Admins will appear here in real time.",
                            actionLabel = "Browse Catalog",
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

                    if (importantPapers.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Important & Previous Question Papers",
                                actionText = "View all",
                                onAction = onOpenAllMaterials,
                            )
                        }
                        items(importantPapers, key = { "imp_${it.id}" }) { material ->
                            StudyMaterialCard(
                                material = material,
                                isBookmarked = material.id in bookmarkedIds,
                                onReadClick = { onOpenMaterialPdf(material) },
                                onBookmarkToggle = { onToggleBookmark(material) },
                            )
                        }
                    }

                    if (popularMaterials.isNotEmpty()) {
                        item {
                            SectionHeader(
                                title = "Popular Study Materials",
                                actionText = "Browse",
                                onAction = onOpenAllMaterials,
                            )
                        }
                        items(popularMaterials, key = { "pop_${it.id}" }) { material ->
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
                top = 16.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text("Branches & Curriculum", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        text = "Drill down by Engineering Branch → Semester → Subject to locate syllabus-aligned materials.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
                                    text = "${branch.shortCode} • ${branch.name}",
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
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primaryContainer),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(
                        modifier = Modifier.padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Text(
                            text = selectedBranch.name,
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                        if (selectedBranch.description.isNotBlank()) {
                            Text(
                                text = selectedBranch.description,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                            )
                        }
                        Spacer(Modifier.height(4.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items((1..selectedBranch.totalSemesters.coerceIn(1, 8)).toList()) { sem ->
                                FilterChip(
                                    selected = selectedSemester == sem,
                                    onClick = { selectedSemester = sem },
                                    label = { Text("Semester $sem") },
                                    modifier = Modifier.testTag("branches_sem_$sem"),
                                )
                            }
                        }
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Semester $selectedSemester Subjects",
                    actionText = "All Sem $selectedSemester PDFs",
                    onAction = { onSelectBranchMaterials(selectedBranch.id, selectedSemester) },
                )
            }

            if (matchingSubjects.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Subjects Configured for Sem $selectedSemester",
                        subtitle = "Super Admins can add new subjects and codes for any branch and semester without an app update.",
                        actionLabel = "View All Branch Materials",
                        onAction = { onSelectBranchMaterials(selectedBranch.id, selectedSemester) },
                    )
                }
            } else {
                items(matchingSubjects, key = { it.id }) { subject ->
                    Card(
                        shape = RoundedCornerShape(16.dp),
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
                            modifier = Modifier.padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.secondaryContainer),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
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
            maxLines = 2,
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
