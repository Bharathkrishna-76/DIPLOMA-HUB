package com.diplomastudyhub.admin

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.automirrored.filled.TrendingUp
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.AutoStories
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.BranchEntity
import com.diplomastudyhub.core.model.CollegeEntity
import com.diplomastudyhub.core.model.UserProfile
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.RoseScale
import com.diplomastudyhub.core.theme.VioletScale
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.core.ui.ResponsiveCardGrid
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.ui.ScopePill
import com.diplomastudyhub.core.util.FormatUtils

private enum class StudentAnalyticsSort(val label: String) {
    MOST_READING("Most Reading"),
    MOST_ACTIVE("Most Active"),
    DOCS_READ("Docs Read"),
    NEWEST("Newest"),
}

private data class AnalyticsKpiCardData(
    val title: String,
    val value: String,
    val subtitle: String,
    val icon: ImageVector,
    val gradient: List<Color>,
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AdminAnalyticsScreen(
    snapshot: AdminAnalyticsSnapshot,
    branches: List<BranchEntity>,
    colleges: List<CollegeEntity>,
    onDownloadStudentsCsv: () -> Unit,
    onDownloadSummaryCsv: () -> Unit,
    onDownloadMaterialsCsv: () -> Unit,
    onSaveStudentsCsvAs: () -> Unit,
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var sortMode by rememberSaveable { mutableStateOf(StudentAnalyticsSort.MOST_READING) }

    val branchMap = remember(branches) { branches.associateBy { it.id } }
    val collegeMap = remember(colleges) { colleges.associateBy { it.id } }

    val filteredStudents = remember(snapshot.students, searchQuery, sortMode, branchMap) {
        val q = searchQuery.trim().lowercase()
        val matched = if (q.isBlank()) {
            snapshot.students
        } else {
            snapshot.students.filter { student ->
                val branchCode = branchMap[student.branchId]?.shortCode.orEmpty()
                val branchName = branchMap[student.branchId]?.name.orEmpty()
                student.displayName.lowercase().contains(q) ||
                    student.email.lowercase().contains(q) ||
                    student.mobileNumber.lowercase().contains(q) ||
                    student.collegeName.lowercase().contains(q) ||
                    branchCode.lowercase().contains(q) ||
                    branchName.lowercase().contains(q)
            }
        }
        when (sortMode) {
            StudentAnalyticsSort.MOST_READING -> matched.sortedByDescending { it.totalReadingMinutes }
            StudentAnalyticsSort.MOST_ACTIVE -> matched.sortedByDescending { it.totalActiveMinutes }
            StudentAnalyticsSort.DOCS_READ -> matched.sortedByDescending { it.documentsReadCount }
            StudentAnalyticsSort.NEWEST -> matched.sortedByDescending { it.createdAt?.seconds ?: 0L }
        }
    }

    val kpiCards = remember(snapshot) {
        listOf(
            AnalyticsKpiCardData(
                title = "Enrolled Students",
                value = snapshot.totalStudents.toString(),
                subtitle = "Active: ${snapshot.activeStudents} • Profiles: ${snapshot.onboardedStudents}",
                icon = Icons.Filled.Groups,
                gradient = listOf(IndigoScale.S600, CyanScale.S500),
            ),
            AnalyticsKpiCardData(
                title = "Active Learners",
                value = snapshot.activeTodayStudents.toString(),
                subtitle = "Today • Last 7d: ${snapshot.activeLast7DaysStudents}",
                icon = Icons.AutoMirrored.Filled.TrendingUp,
                gradient = listOf(EmeraldScale.S600, CyanScale.S500),
            ),
            AnalyticsKpiCardData(
                title = "Reading Time",
                value = AdminReportExporter.formatDurationMinutes(snapshot.totalReadingMinutes),
                subtitle = "App Active: ${AdminReportExporter.formatDurationMinutes(snapshot.totalActiveMinutes)}",
                icon = Icons.Filled.AutoStories,
                gradient = listOf(VioletScale.S600, RoseScale.S500),
            ),
            AnalyticsKpiCardData(
                title = "Documents Read",
                value = snapshot.totalDocumentsRead.toString(),
                subtitle = "Library Views: ${snapshot.totalMaterialViews}",
                icon = Icons.AutoMirrored.Filled.MenuBook,
                gradient = listOf(AmberScale.S600, RoseScale.S500),
            ),
        )
    }

    ResponsiveScreenContainer(maxContentWidth = 940.dp) { metrics ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .testTag("admin_analytics_list"),
            contentPadding = PaddingValues(
                start = metrics.horizontalPadding,
                end = metrics.horizontalPadding,
                top = 10.dp,
                bottom = 28.dp,
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Admin Analytics",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = "Live enrollment, active session time, reading activity & CSV exports",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    ScopePill("LIVE")
                }
            }

            item {
                ResponsiveCardGrid(
                    items = kpiCards,
                    columns = metrics.kpiColumns,
                ) { item, cardModifier ->
                    AnalyticsGradientKpiCard(item, cardModifier)
                }
            }

            // Downloadable Admin Reports Card
            item {
                GlassSurfaceCard(
                    contentPadding = 16.dp,
                    modifier = Modifier.testTag("admin_analytics_reports_card"),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Download,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                text = "Download Admin Reports (CSV)",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                        }
                        Text(
                            text = "Export Excel-ready CSV reports directly to Downloads/DiplomaStudyHub or pick a custom folder.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            GradientButton(
                                text = "Students CSV",
                                icon = Icons.Filled.Download,
                                onClick = onDownloadStudentsCsv,
                                modifier = Modifier.testTag("admin_download_students_csv"),
                            )
                            OutlinedButton(
                                onClick = onDownloadSummaryCsv,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_download_summary_csv"),
                            ) {
                                Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Analytics CSV")
                            }
                            OutlinedButton(
                                onClick = onDownloadMaterialsCsv,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_download_materials_csv"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Materials CSV")
                            }
                            OutlinedButton(
                                onClick = onSaveStudentsCsvAs,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier
                                    .heightIn(min = 48.dp)
                                    .testTag("admin_save_as_students_csv"),
                            ) {
                                Icon(Icons.Filled.FolderOpen, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Save As...")
                            }
                        }
                    }
                }
            }

            // Students by Branch Distribution
            if (snapshot.studentsByBranch.isNotEmpty()) {
                item {
                    DistributionBarCard(
                        title = "Student Enrollment by Branch",
                        items = snapshot.studentsByBranch,
                        accentColor = IndigoScale.S500,
                    )
                }
            }

            // Students by Semester Distribution
            if (snapshot.studentsBySemester.isNotEmpty()) {
                item {
                    DistributionBarCard(
                        title = "Student Enrollment by Semester",
                        items = snapshot.studentsBySemester,
                        accentColor = EmeraldScale.S500,
                    )
                }
            }

            // Materials by Format & Status
            if (snapshot.materialsByFormat.isNotEmpty()) {
                item {
                    DistributionBarCard(
                        title = "Materials by Document Format (${snapshot.totalMaterials} Total • ${snapshot.publishedMaterials} Live)",
                        items = snapshot.materialsByFormat,
                        accentColor = VioletScale.S500,
                    )
                }
            }

            // Top Read Materials
            if (snapshot.topReadMaterials.isNotEmpty()) {
                item {
                    GlassSurfaceCard(contentPadding = 16.dp) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Text(
                                text = "Most Viewed Study Materials",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                            )
                            val maxViews = snapshot.topReadMaterials.maxOf { it.viewCount }.coerceAtLeast(1L)
                            snapshot.topReadMaterials.forEach { mat ->
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = "${mat.title} (${mat.branchName} S${mat.semester})",
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f),
                                        )
                                        Spacer(Modifier.width(8.dp))
                                        Text(
                                            text = "${mat.viewCount} views",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (mat.viewCount.toFloat() / maxViews.toFloat()).coerceIn(0f, 1f) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(6.dp)
                                            .clip(RoundedCornerShape(999.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Student Activity & Reading Directory Header
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Student Activity & Reading Details (${filteredStudents.size})",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Search student by name, email, mobile, or branch") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_analytics_student_search"),
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        StudentAnalyticsSort.entries.forEach { option ->
                            FilterChip(
                                selected = sortMode == option,
                                onClick = { sortMode = option },
                                label = { Text(option.label) },
                            )
                        }
                    }
                }
            }

            if (filteredStudents.isEmpty()) {
                item {
                    EmptyStateCard(
                        title = "No Matching Students",
                        subtitle = "Enrolled students and their real active & reading stats appear here.",
                    )
                }
            } else {
                items(filteredStudents, key = { "analytics_stu_${it.uid}" }) { student ->
                    StudentEngagementDetailCard(
                        student = student,
                        branchLabel = branchMap[student.branchId]?.shortCode
                            ?: student.courseName.ifBlank { "Unassigned" },
                        collegeLabel = student.collegeName.ifBlank {
                            collegeMap[student.collegeId]?.name.orEmpty()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AnalyticsGradientKpiCard(
    item: AnalyticsKpiCardData,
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
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = item.value,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                )
                Icon(
                    imageVector = item.icon,
                    contentDescription = null,
                    tint = Color.White.copy(alpha = 0.88f),
                    modifier = Modifier.size(22.dp),
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
            )
            Text(
                text = item.subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = Color.White.copy(alpha = 0.86f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
private fun DistributionBarCard(
    title: String,
    items: List<DistributionCount>,
    accentColor: Color,
) {
    val total = items.sumOf { it.count }.coerceAtLeast(1)
    val maxVal = items.maxOf { it.count }.coerceAtLeast(1)
    GlassSurfaceCard(contentPadding = 16.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
            )
            items.forEach { entry ->
                val pct = ((entry.count * 100f) / total).toInt()
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = entry.label,
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f),
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = "${entry.count} ($pct%)",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    LinearProgressIndicator(
                        progress = { (entry.count.toFloat() / maxVal.toFloat()).coerceIn(0f, 1f) },
                        color = accentColor,
                        trackColor = accentColor.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(7.dp)
                            .clip(RoundedCornerShape(999.dp)),
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun StudentEngagementDetailCard(
    student: UserProfile,
    branchLabel: String,
    collegeLabel: String,
) {
    GlassSurfaceCard(contentPadding = 14.dp) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top,
            ) {
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = student.displayName.ifBlank { "Student" },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = student.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val meta = buildList {
                        if (student.mobileNumber.isNotBlank()) add("Mob: ${student.mobileNumber}")
                        if (collegeLabel.isNotBlank()) add(collegeLabel)
                        add(branchLabel)
                        add("Sem ${student.semester}")
                    }.joinToString(" • ")
                    Text(
                        text = meta,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                Spacer(Modifier.width(8.dp))
                ScopePill(if (student.active) "ACTIVE" else "DISABLED")
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                MetricMiniChip(
                    icon = Icons.Filled.AccessTime,
                    label = "Active: ${AdminReportExporter.formatDurationMinutes(student.totalActiveMinutes)}",
                )
                MetricMiniChip(
                    icon = Icons.Filled.AutoStories,
                    label = "Reading: ${AdminReportExporter.formatDurationMinutes(student.totalReadingMinutes)}",
                )
                MetricMiniChip(
                    icon = Icons.AutoMirrored.Filled.MenuBook,
                    label = "Docs Read: ${student.documentsReadCount}",
                )
            }

            val timeline = buildString {
                append("Enrolled: ${FormatUtils.formatDate(student.createdAt)}")
                student.lastActiveAt?.let {
                    append(" • Last Active: ${FormatUtils.formatDateTime(it)}")
                }
            }
            Text(
                text = timeline,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (student.lastReadTitle.isNotBlank()) {
                Text(
                    text = "Last Read: ${student.lastReadTitle}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.secondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun MetricMiniChip(
    icon: ImageVector,
    label: String,
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shape = RoundedCornerShape(10.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(14.dp),
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.SemiBold,
            )
        }
    }
}
