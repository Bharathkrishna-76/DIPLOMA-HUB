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
import androidx.compose.material.icons.filled.LocalFireDepartment
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Quiz
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import com.diplomastudyhub.core.model.CategoryEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.SemesterEntity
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
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.GradientHeroCard
import com.diplomastudyhub.core.ui.ReferFriendsCard
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ResponsiveWidthTier
import com.diplomastudyhub.core.ui.SkeletonMaterialList
import com.diplomastudyhub.core.ui.StudyMaterialCard
import com.diplomastudyhub.core.util.CatalogSyncResolver
import com.diplomastudyhub.core.util.UiState
import com.diplomastudyhub.data.local.ReadingProgressEntry
import com.diplomastudyhub.data.local.StudyInsights
import com.diplomastudyhub.notifications.NewlyUpdatedDocumentsCard
import com.diplomastudyhub.updater.GitHubReleaseInfo
import com.diplomastudyhub.updater.HomeUpdateAvailableCard
import com.example.BuildConfig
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
    semesters: List<SemesterEntity> = emptyList(),
    customCategories: List<CategoryEntity> = emptyList(),
    recentReading: ReadingProgressEntry? = null,
    studyInsights: StudyInsights = StudyInsights(),
    offlineLockerCount: Int = 0,
    onResumeReading: (ReadingProgressEntry) -> Unit = {},
    onFocusSessionCompleted: (Int) -> Unit = {},
    onSelectCategoryCode: (String) -> Unit = {},
    githubRepoSlug: String = BuildConfig.GITHUB_RELEASES_REPO,
    onOpenReferFriends: () -> Unit = {},
    onOpenQuickMenu: () -> Unit = onOpenReferFriends,
    onShareFeedback: (String) -> Unit = {},
    newlyUpdatedMaterials: List<StudyMaterial> = emptyList(),
    readDocKeys: Set<String> = emptySet(),
    unreadUpdatesCount: Int = 0,
    onMarkDocumentRead: (StudyMaterial) -> Unit = {},
    onMarkAllUpdatesRead: () -> Unit = {},
    shareInviteEnabled: Boolean = true,
) {
    val gradients = LocalDesignGradients.current

    val activeBranchLabel = remember(branches, user.branchId, user.courseName) {
        branches.firstOrNull { it.id == user.branchId }?.shortCode
            ?: user.courseName.takeIf { it.isNotBlank() }
            ?: "All Courses"
    }
    val activeInstitution = remember(colleges, user.collegeId, user.collegeName) {
        user.collegeName.takeIf { it.isNotBlank() }
            ?: colleges.firstOrNull { it.id == user.collegeId }?.name
    }
    val subtitleBadge = remember(activeInstitution, activeBranchLabel, user.semester) {
        if (!activeInstitution.isNullOrBlank()) "$activeInstitution • $activeBranchLabel • Sem ${user.semester.coerceIn(1, 8)}"
        else "$activeBranchLabel • Sem ${user.semester.coerceIn(1, 8)}"
    }

    val displayBranches = branches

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

    val semesterNumbers = remember(semesters) {
        semesters.map { it.number }.filter { it in 1..8 }.distinct().sorted().ifEmpty { (1..6).toList() }
    }
    val semTabs = remember(semesterNumbers) {
        listOf("All" to "home_sem_all") + semesterNumbers.map { "Sem $it" to "home_sem_$it" }
    }
    val selectedSemIndex = remember(selectedSemester, semesterNumbers) {
        if (selectedSemester == null) 0
        else (semesterNumbers.indexOf(selectedSemester) + 1).coerceAtLeast(0)
    }

    val extraCustomCategories = remember(customCategories) {
        val builtInCodes = MaterialCategory.entries.map { it.name.uppercase() }.toSet()
        customCategories.filter { it.code.uppercase() !in builtInCodes && it.name.isNotBlank() }
    }

    val bentoItems = remember(notesCount, papersCount, labsCount, modelCount, gradients) {
        listOf(
            Quad("Notes", "$notesCount Docs", Icons.Filled.Description, gradients.bentoNotes to MaterialCategory.NOTES),
            Quad("Exam Papers", "$papersCount Docs", Icons.Filled.Quiz, gradients.bentoPapers to MaterialCategory.PREVIOUS_PAPER),
            Quad("Lab Manuals", "$labsCount Docs", Icons.Filled.Science, gradients.bentoLabs to MaterialCategory.LAB_MANUAL),
            Quad("Model Papers", "$modelCount Docs", Icons.AutoMirrored.Filled.MenuBook, gradients.bentoSyllabus to MaterialCategory.MODEL_PAPER),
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
                                color = Color.White.copy(alpha = 0.20f),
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
                                            if (unreadUpdatesCount > 0) {
                                                Badge { Text(if (unreadUpdatesCount > 99) "99+" else "$unreadUpdatesCount") }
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
                            Surface(
                                color = Color.White.copy(alpha = 0.22f),
                                shape = CircleShape,
                            ) {
                                IconButton(
                                    onClick = onOpenQuickMenu,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("student_menu_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Menu,
                                        contentDescription = stringResource(R.string.cd_open_menu),
                                        tint = Color.White,
                                    )
                                }
                            }
                        }

                        // Compact live stats + study streak strip inside hero
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            HeroStatChip(
                                value = "${allMaterials.size}",
                                label = "Docs",
                                modifier = Modifier.weight(1f),
                            )
                            HeroStatChip(
                                value = "${studyInsights.currentStreakDays}d",
                                label = "Streak",
                                modifier = Modifier.weight(1f),
                            )
                            HeroStatChip(
                                value = "$offlineLockerCount",
                                label = "Offline",
                                modifier = Modifier.weight(1f),
                            )
                            HeroStatChip(
                                value = "S${user.semester.coerceIn(1, 8)}",
                                label = "Sem",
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

            // Continue Reading auto-resume card (appears once student opens any document)
            if (recentReading != null) {
                item(key = "home_continue_reading") {
                    GlassSurfaceCard(
                        shape = RoundedCornerShape(18.dp),
                        contentPadding = 14.dp,
                        modifier = Modifier.testTag("home_continue_reading_card"),
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.PlayCircle,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Column {
                                        Text(
                                            text = "Continue Reading",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.primary,
                                            fontWeight = FontWeight.Bold,
                                        )
                                        Text(
                                            text = recentReading.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    }
                                }
                                GradientButton(
                                    text = "Resume",
                                    onClick = { onResumeReading(recentReading) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.testTag("home_resume_reading_button"),
                                )
                            }
                            LinearProgressIndicator(
                                progress = { recentReading.progressFraction },
                                modifier = Modifier.fillMaxWidth(),
                            )
                            Text(
                                text = "Page ${recentReading.currentPage + 1} of ${recentReading.totalPages} • ${(recentReading.progressFraction * 100).toInt()}% completed",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
            }

            // Built-in Pomodoro Study Focus Timer
            item(key = "home_focus_timer") {
                StudyFocusTimerCard(
                    focusSessionsCompleted = studyInsights.focusSessionsCompleted,
                    totalFocusMinutes = studyInsights.totalFocusMinutes,
                    onFocusSessionCompleted = onFocusSessionCompleted,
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

            // Admin / Staff Custom Categories quick row
            if (extraCustomCategories.isNotEmpty()) {
                item(key = "home_custom_categories") {
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(extraCustomCategories, key = { it.id }) { cat ->
                            FilterChip(
                                selected = false,
                                onClick = { onSelectCategoryCode(cat.code.ifBlank { cat.name }) },
                                label = { Text(cat.name) },
                                modifier = Modifier.testTag("home_custom_cat_${cat.id}"),
                            )
                        }
                    }
                }
            }

            // 4. Colorful Animated Pill Tabs for Semester Filter (dynamic from Admin catalog)
            item {
                ColorfulPillTabs(
                    items = semTabs,
                    selectedIndex = selectedSemIndex,
                    onSelect = { idx ->
                        val nextSem = if (idx == 0) null else semesterNumbers.getOrNull(idx - 1)
                        onSelectSemester(if (selectedSemester == nextSem) null else nextSem)
                    },
                    contentPadding = PaddingValues(horizontal = 0.dp, vertical = 2.dp),
                )
            }

            // 5. Colorful Branches Strip (strictly Admin-created standard branches)
            if (displayBranches.isNotEmpty()) {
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

            // 6b. Newly Updated Documents in Main List (with NEW badge & Mark Read)
            if (newlyUpdatedMaterials.isNotEmpty() || allMaterials.isNotEmpty()) {
                item(key = "home_newly_updated_docs") {
                    NewlyUpdatedDocumentsCard(
                        materials = newlyUpdatedMaterials.ifEmpty { allMaterials },
                        readDocKeys = readDocKeys,
                        onOpenDocument = onOpenMaterialPdf,
                        onMarkDocumentRead = onMarkDocumentRead,
                        onMarkAllRead = onMarkAllUpdatesRead,
                        onViewAllUpdates = onOpenNotifications,
                    )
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
                                title = "Coming Soon ✨",
                                subtitle = "Fresh study notes, question papers & lab manuals are on the way! 🚀📖",
                                actionLabel = "Browse Library",
                                onAction = onOpenAllMaterials,
                                emojiBadge = "📚",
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

            // 8. Refer to Friends Invite Card (only when Admin enables Share & Invite)
            if (shareInviteEnabled) {
                item(key = "home_refer_friends") {
                    ReferFriendsCard(
                        user = user,
                        githubRepoSlug = githubRepoSlug,
                        branchLabel = activeBranchLabel,
                        onOpenFullSheet = onOpenReferFriends,
                        onFeedback = onShareFeedback,
                    )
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
    semesters: List<SemesterEntity> = emptyList(),
) {
    val gradients = LocalDesignGradients.current
    val displayBranches = branches
    val displaySubjects = subjects

    var selectedBranchId by remember {
        mutableStateOf(displayBranches.firstOrNull()?.id.orEmpty())
    }
    LaunchedEffect(displayBranches) {
        selectedBranchId = CatalogSyncResolver.resolveSelectedId(
            currentId = selectedBranchId,
            availableIds = displayBranches.map { it.id },
        )
    }

    val selectedBranch = displayBranches.firstOrNull { it.id == selectedBranchId }
    val branchSemesters = remember(selectedBranch, semesters) {
        CatalogSyncResolver.resolveSemestersForBranch(selectedBranch, semesters)
    }
    var selectedSemester by remember { mutableIntStateOf(branchSemesters.firstOrNull() ?: 1) }
    LaunchedEffect(branchSemesters) {
        if (selectedSemester !in branchSemesters && branchSemesters.isNotEmpty()) {
            selectedSemester = branchSemesters.first()
        }
    }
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

            if (displayBranches.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "Coming Soon ✨",
                        subtitle = "Diploma branches & study resources are being set up and will appear here soon! 📚🚀",
                        emojiBadge = "🎓",
                    )
                }
            } else {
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
                                items(branchSemesters) { sem ->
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
                            title = "Coming Soon ✨",
                            subtitle = "Subjects & study materials for Sem $selectedSemester are being added soon! 🎓🚀",
                            actionLabel = "View Documents",
                            onAction = { onSelectBranchMaterials(selectedBranch.id, selectedSemester) },
                            emojiBadge = "📖",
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
