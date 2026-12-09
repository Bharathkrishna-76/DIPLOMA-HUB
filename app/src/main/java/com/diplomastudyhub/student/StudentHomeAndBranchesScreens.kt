package com.diplomastudyhub.student

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.MenuBook
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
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
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.ui.BentoFeatureTile
import com.diplomastudyhub.core.ui.BrandLogoMark
import com.diplomastudyhub.core.ui.ColorfulPillTabs
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientHeroCard
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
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
    onSelectCategory: (MaterialCategory) -> Unit = {},
    onOpenBranch: (String) -> Unit,
    onOpenAllMaterials: () -> Unit,
    onOpenMaterialPdf: (StudyMaterial) -> Unit,
    onToggleBookmark: (StudyMaterial) -> Unit,
    onOpenNotifications: () -> Unit,
    onRetry: () -> Unit,
) {
    val gradients = LocalDesignGradients.current

    val activeBranchLabel = remember(branches, user.branchId, user.courseName) {
        user.courseName.takeIf { it.isNotBlank() }
            ?: branches.firstOrNull { it.id == user.branchId }?.shortCode
            ?: IndiaAcademicCatalogSeed.initialBranches.firstOrNull { it.id == user.branchId }?.shortCode
            ?: "All Courses"
    }
    val activeInstitution = remember(colleges, user.collegeId, user.collegeName) {
        user.collegeName.takeIf { it.isNotBlank() }
            ?: colleges.firstOrNull { it.id == user.collegeId }?.name
    }
    val subtitleBadge = remember(activeInstitution, activeBranchLabel, user.semester) {
        if (!activeInstitution.isNullOrBlank()) "$activeInstitution • $activeBranchLabel • Sem ${user.semester.coerceIn(1, 6)}"
        else "$activeBranchLabel • Sem ${user.semester.coerceIn(1, 6)}"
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

    val notesCount = remember(allMaterials) { allMaterials.count { it.parsedCategory == MaterialCategory.NOTES } }
    val papersCount = remember(allMaterials) {
        allMaterials.count {
            it.parsedCategory == MaterialCategory.PREVIOUS_PAPER ||
                it.parsedCategory == MaterialCategory.MODEL_PAPER ||
                it.parsedCategory == MaterialCategory.IMPORTANT_QUESTIONS
        }
    }
    val labsCount = remember(allMaterials) { allMaterials.count { it.parsedCategory == MaterialCategory.LAB_MANUAL } }
    val modelCount = remember(allMaterials) { allMaterials.count { it.parsedCategory == MaterialCategory.MODEL_PAPER } }

    val semTabs = remember {
        listOf("All" to "home_sem_all") + (1..6).map { "Sem $it" to "home_sem_$it" }
    }
    val selectedSemIndex = remember(selectedSemester) {
        if (selectedSemester == null) 0 else selectedSemester.coerceIn(1, 6)
    }

    val bentoItems = remember(notesCount, papersCount, labsCount, modelCount, gradients) {
        listOf(
            Quad("Notes", "$notesCount PDFs", Icons.Filled.Description, gradients.bentoNotes to MaterialCategory.NOTES),
            Quad("Exam Papers", "$papersCount PDFs", Icons.Filled.Quiz, gradients.bentoPapers to MaterialCategory.PREVIOUS_PAPER),
            Quad("Lab Manuals", "$labsCount PDFs", Icons.Filled.Science, gradients.bentoLabs to MaterialCategory.LAB_MANUAL),
            Quad("Model Papers", "$modelCount PDFs", Icons.Filled.MenuBook, gradients.bentoSyllabus to MaterialCategory.MODEL_PAPER),
        )
    }

    ResponsiveScreenContainer(maxContentWidth = 880.dp) { metrics ->
        val branchCardWidth = if (metrics.widthTier == ResponsiveWidthTier.NARROW) 144.dp else 160.dp

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 12.dp,
                bottom = 24.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // 1. Vibrant Gradient Hero Header
            item {
                GradientHeroCard(shape = RoundedCornerShape(24.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            BrandLogoMark(size = 46.dp, cornerRadius = 13.dp)
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = user.displayName.ifBlank { stringResource(R.string.app_name) },
                                    style = MaterialTheme.typography.titleLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    text = subtitleBadge,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color.White.copy(alpha = 0.85f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            Surface(
                                color = Color.White.copy(alpha = 0.18f),
                                shape = CircleShape,
                            ) {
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
                        }

                        // Compact live stats strip inside hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HeroStatChip(
                                value = "${allMaterials.size}",
                                label = "PDFs",
                                modifier = Modifier.weight(1f),
                            )
                            HeroStatChip(
                                value = "${bookmarkedIds.size}",
                                label = "Saved",
                                modifier = Modifier.weight(1f),
                            )
                            HeroStatChip(
                                value = "S${user.semester.coerceIn(1, 6)}",
                                label = "Active",
                                modifier = Modifier.weight(1f),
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
                    placeholder = { Text("Search notes, codes, papers") },
                    leadingIcon = {
                        Icon(
                            Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.primary,
                        )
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
                                Icon(
                                    Icons.AutoMirrored.Filled.ArrowForward,
                                    contentDescription = "Browse materials",
                                    tint = MaterialTheme.colorScheme.primary,
                                )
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
                        .testTag("home_search_input"),
                )
            }

            // 3. Colorful Bento Grid Category Shortcuts
            item {
                val bentoCols = if (metrics.kpiColumns >= 4) 4 else 2
                ResponsiveCardGrid(
                    items = bentoItems,
                    columns = bentoCols,
                ) { item, cardModifier ->
                    BentoFeatureTile(
                        title = item.first,
                        subtitle = item.second,
                        icon = item.third,
                        gradientColors = item.fourth.first,
                        onClick = { onSelectCategory(item.fourth.second) },
                        modifier = cardModifier.testTag("home_bento_${item.fourth.second.name.lowercase()}"),
                    )
                }
            }

            // 4. Colorful Animated Pill Tabs for Semester Filter
            item {
                ColorfulPillTabs(
                    items = semTabs,
                    selectedIndex = selectedSemIndex,
                    onSelect = { idx ->
                        val nextSem = if (idx == 0) null else idx
                        onSelectSemester(if (selectedSemester == nextSem) null else nextSem)
                    },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                )
            }

            // 5. Colorful Branches Strip
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    SectionHeader(
                        title = "Branches",
                        actionText = "View All",
                        onAction = onOpenAllMaterials,
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        itemsIndexed(displayBranches.take(8), key = { _, b -> b.id }) { idx, branch ->
                            val accent = gradients.branchAccents[idx % gradients.branchAccents.size]
                            Box(
                                modifier = Modifier
                                    .width(branchCardWidth)
                                    .clip(RoundedCornerShape(16.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .border(1.dp, gradients.cardBorder, RoundedCornerShape(16.dp))
                                    .clickable { onOpenBranch(branch.id) }
                                    .padding(12.dp)
                                    .testTag("home_branch_card_${branch.id}"),
                            ) {
                                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.fillMaxWidth(),
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(32.dp)
                                                .clip(RoundedCornerShape(10.dp))
                                                .background(Brush.linearGradient(accent)),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Engineering,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(17.dp),
                                            )
                                        }
                                        Box(
                                            modifier = Modifier
                                                .clip(RoundedCornerShape(8.dp))
                                                .background(accent.first().copy(alpha = 0.14f))
                                                .padding(horizontal = 8.dp, vertical = 3.dp),
                                        ) {
                                            Text(
                                                text = branch.shortCode,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = accent.first(),
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                        }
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

            // 6. Latest Announcement (glass card)
            if (notifications.isNotEmpty()) {
                item {
                    val latest = notifications.first()
                    GlassSurfaceCard(
                        shape = RoundedCornerShape(16.dp),
                        contentPadding = 12.dp,
                        onClick = onOpenNotifications,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(36.dp)
                                    .clip(CircleShape)
                                    .background(gradients.primaryButton),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Notifications,
                                    contentDescription = null,
                                    tint = Color.White,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = latest.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                if (latest.body.isNotBlank()) {
                                    Text(
                                        text = latest.body,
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

            // 7. Recent Materials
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

private data class Quad<A, B, C, D>(val first: A, val second: B, val third: C, val fourth: D)

@Composable
private fun HeroStatChip(
    value: String,
    label: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = Color.White.copy(alpha = 0.16f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier,
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.8f),
                maxLines = 1,
            )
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
    val gradients = LocalDesignGradients.current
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
                    GradientHeroCard(shape = RoundedCornerShape(20.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Text(
                                text = selectedBranch.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                            )
                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items((1..selectedBranch.totalSemesters.coerceIn(1, 8)).toList()) { sem ->
                                    val selected = selectedSemester == sem
                                    Surface(
                                        onClick = { selectedSemester = sem },
                                        shape = CircleShape,
                                        color = if (selected) Color.White else Color.White.copy(alpha = 0.18f),
                                        modifier = Modifier
                                            .heightIn(min = 36.dp)
                                            .testTag("branches_sem_$sem"),
                                    ) {
                                        Box(
                                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                            contentAlignment = Alignment.Center,
                                        ) {
                                            Text(
                                                text = "Sem $sem",
                                                style = MaterialTheme.typography.labelLarge,
                                                fontWeight = FontWeight.SemiBold,
                                                color = if (selected) MaterialTheme.colorScheme.primary else Color.White,
                                            )
                                        }
                                    }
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
                    itemsIndexed(matchingSubjects, key = { _, s -> s.id }) { idx, subject ->
                        val accent = gradients.branchAccents[idx % gradients.branchAccents.size]
                        GlassSurfaceCard(
                            shape = RoundedCornerShape(16.dp),
                            contentPadding = 14.dp,
                            onClick = {
                                onSelectSubjectMaterials(selectedBranch.id, selectedSemester, subject.id)
                            },
                            modifier = Modifier.testTag("subject_card_${subject.id}"),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(42.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .background(Brush.linearGradient(accent)),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                                        contentDescription = null,
                                        tint = Color.White,
                                        modifier = Modifier.size(20.dp),
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = subject.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = accent.first(),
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
                                    tint = MaterialTheme.colorScheme.primary,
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
            fontWeight = FontWeight.Bold,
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
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}
