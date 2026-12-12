package com.diplomastudyhub.notifications

import androidx.activity.compose.BackHandler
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.NewReleases
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.model.AppNotification
import com.diplomastudyhub.core.model.NotificationType
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.theme.RoseScale
import com.diplomastudyhub.core.ui.CategoryPill
import com.diplomastudyhub.core.ui.ColorfulPillTabs
import com.diplomastudyhub.core.ui.EmptyStateCard
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.ResponsiveScreenContainer
import com.diplomastudyhub.core.util.FormatUtils
import com.example.R
import com.google.firebase.Timestamp

/**
 * Returns the latest update timestamp for a study material (updatedAt > approvedAt > uploadedAt)
 * so both brand-new uploads and freshly edited documents rise to the top of Newly Updated Docs.
 */
fun StudyMaterial.latestUpdateTimestamp(): Timestamp? {
    val candidates = listOfNotNull(updatedAt, approvedAt, uploadedAt)
    return candidates.maxByOrNull { it.seconds }
}

/**
 * Stable marker key tying read-state to both document ID and its latest update timestamp.
 * If a document is later updated/republished, its marker key changes so users are alerted again.
 */
fun StudyMaterial.updateMarkerKey(): String {
    val stamp = latestUpdateTimestamp()?.seconds ?: 0L
    return if (stamp > 0L) "$id@$stamp" else id
}

fun List<StudyMaterial>.sortByNewlyUpdated(limit: Int = 25): List<StudyMaterial> =
    sortedByDescending { it.latestUpdateTimestamp()?.seconds ?: 0L }.take(limit)

/**
 * Compact, prominent card placed in the main list of Student, Staff, and Super Admin home screens
 * showing newly updated documents, unread NEW badges, per-item Mark Read, and Mark All Read.
 */
@Composable
fun NewlyUpdatedDocumentsCard(
    materials: List<StudyMaterial>,
    readDocKeys: Set<String>,
    onOpenDocument: (StudyMaterial) -> Unit,
    onMarkDocumentRead: (StudyMaterial) -> Unit,
    onMarkAllRead: () -> Unit,
    onViewAllUpdates: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val recentDocs = remember(materials) { materials.sortByNewlyUpdated(limit = 25) }
    val unreadDocs = remember(recentDocs, readDocKeys) {
        recentDocs.filter { it.updateMarkerKey() !in readDocKeys }
    }
    val previewDocs = remember(recentDocs, unreadDocs) {
        if (unreadDocs.isNotEmpty()) unreadDocs.take(3) else recentDocs.take(3)
    }

    if (recentDocs.isEmpty()) return

    val gradients = LocalDesignGradients.current

    GlassSurfaceCard(
        shape = RoundedCornerShape(20.dp),
        contentPadding = 16.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("newly_updated_docs_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(gradients.primaryButton),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.NewReleases,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(20.dp),
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Text(
                                text = stringResource(R.string.newly_updated_docs_title),
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Surface(
                                color = if (unreadDocs.isNotEmpty()) {
                                    RoseScale.S500.copy(alpha = 0.16f)
                                } else {
                                    EmeraldScale.S500.copy(alpha = 0.15f)
                                },
                                shape = RoundedCornerShape(999.dp),
                            ) {
                                Text(
                                    text = if (unreadDocs.isNotEmpty()) {
                                        "${unreadDocs.size} New"
                                    } else {
                                        stringResource(R.string.all_read_label)
                                    },
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = if (unreadDocs.isNotEmpty()) RoseScale.S600 else EmeraldScale.S600,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp),
                                )
                            }
                        }
                        Text(
                            text = if (unreadDocs.isNotEmpty()) {
                                "${unreadDocs.size} unread document updates ready to view"
                            } else {
                                "Latest ${recentDocs.size} published updates — all marked read"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                previewDocs.forEachIndexed { index, doc ->
                    val isUnread = doc.updateMarkerKey() !in readDocKeys
                    val subtitle = buildString {
                        if (doc.subjectName.isNotBlank()) append(doc.subjectName)
                        if (doc.branchName.isNotBlank()) {
                            if (isNotEmpty()) append(" • ")
                            append(doc.branchName)
                        }
                        if (doc.semester in 1..8) {
                            if (isNotEmpty()) append(" • ")
                            append("Sem ${doc.semester}")
                        }
                        val whenText = FormatUtils.formatDate(doc.latestUpdateTimestamp())
                        if (whenText.isNotBlank() && whenText != "—") {
                            if (isNotEmpty()) append(" • ")
                            append(whenText)
                        }
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .background(
                                if (isUnread) {
                                    MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.34f)
                                } else {
                                    MaterialTheme.colorScheme.surfaceContainerLow
                                }
                            )
                            .clickable {
                                onMarkDocumentRead(doc)
                                onOpenDocument(doc)
                            }
                            .padding(start = 12.dp, top = 8.dp, bottom = 8.dp, end = 4.dp)
                            .testTag("newly_updated_preview_item_${doc.id}"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(
                                    if (isUnread) RoseScale.S500
                                    else EmeraldScale.S500.copy(alpha = 0.45f)
                                )
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Text(
                                    text = doc.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f, fill = false),
                                )
                                if (isUnread) {
                                    Surface(
                                        color = RoseScale.S500,
                                        shape = RoundedCornerShape(6.dp),
                                    ) {
                                        Text(
                                            text = "NEW",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                        )
                                    }
                                }
                            }
                            if (subtitle.isNotBlank()) {
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                        }
                        if (isUnread) {
                            IconButton(
                                onClick = { onMarkDocumentRead(doc) },
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("newly_updated_mark_read_${doc.id}"),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Done,
                                    contentDescription = stringResource(R.string.cd_mark_as_read),
                                    tint = MaterialTheme.colorScheme.primary,
                                )
                            }
                        } else {
                            Box(
                                modifier = Modifier.size(40.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = stringResource(R.string.read_label),
                                    tint = EmeraldScale.S600,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }
                    }

                    if (index < previewDocs.lastIndex) {
                        HorizontalDivider(
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                        )
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (unreadDocs.isNotEmpty()) {
                    TextButton(
                        onClick = onMarkAllRead,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("newly_updated_card_mark_all_read"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DoneAll,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.mark_all_read))
                    }
                } else {
                    Spacer(Modifier.width(1.dp))
                }
                TextButton(
                    onClick = onViewAllUpdates,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("newly_updated_card_view_all"),
                ) {
                    Text("View All Updates (${recentDocs.size})")
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NotificationCenterScreen(
    notifications: List<AppNotification>,
    newlyUpdatedMaterials: List<StudyMaterial> = emptyList(),
    readDocKeys: Set<String> = emptySet(),
    readNotificationIds: Set<String> = emptySet(),
    onOpenMaterial: (materialId: String, title: String) -> Unit,
    onOpenMaterialDocument: (StudyMaterial) -> Unit = { mat -> onOpenMaterial(mat.id, mat.title) },
    onMarkDocumentRead: (StudyMaterial) -> Unit = {},
    onMarkNotificationRead: (AppNotification) -> Unit = {},
    onMarkAllRead: () -> Unit = {},
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    val sortedDocs = remember(newlyUpdatedMaterials) {
        newlyUpdatedMaterials.sortByNewlyUpdated(limit = 30)
    }
    val unreadDocsCount = remember(sortedDocs, readDocKeys) {
        sortedDocs.count { it.updateMarkerKey() !in readDocKeys }
    }
    val unreadNotifCount = remember(notifications, readNotificationIds) {
        notifications.count { it.id !in readNotificationIds }
    }
    val totalUnread = unreadDocsCount + unreadNotifCount

    var selectedTab by rememberSaveable {
        mutableIntStateOf(if (sortedDocs.isEmpty() && notifications.isNotEmpty()) 1 else 0)
    }
    val tabItems = remember(unreadDocsCount, unreadNotifCount) {
        listOf(
            (if (unreadDocsCount > 0) "New Docs ($unreadDocsCount)" else "New Docs") to "updates_tab_docs",
            (if (unreadNotifCount > 0) "Alerts ($unreadNotifCount)" else "Alerts") to "updates_tab_alerts",
        )
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = stringResource(R.string.updates_center_title),
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (totalUnread > 0) "$totalUnread unread updates" else "All caught up",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (totalUnread > 0) RoseScale.S600 else EmeraldScale.S600,
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (totalUnread > 0) {
                        TextButton(
                            onClick = onMarkAllRead,
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("updates_mark_all_read_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text(stringResource(R.string.mark_all_read))
                        }
                    }
                },
            )
        },
    ) { innerPadding ->
        ResponsiveScreenContainer(
            maxContentWidth = 840.dp,
            modifier = Modifier.padding(innerPadding),
        ) { metrics ->
            Column(modifier = Modifier.fillMaxSize()) {
                ColorfulPillTabs(
                    items = tabItems,
                    selectedIndex = selectedTab,
                    onSelect = { selectedTab = it },
                    contentPadding = PaddingValues(
                        horizontal = metrics.horizontalPadding,
                        vertical = 8.dp,
                    ),
                )

                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(
                        start = metrics.horizontalPadding,
                        end = metrics.horizontalPadding,
                        top = 8.dp,
                        bottom = 24.dp,
                    ),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    if (selectedTab == 0) {
                        if (sortedDocs.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "Coming Soon ✨",
                                    subtitle = "Newly uploaded notes, question papers & lab manuals will appear here soon! 🚀📖",
                                    emojiBadge = "📚",
                                )
                            }
                        } else {
                            items(sortedDocs, key = { "doc_${it.id}" }) { doc ->
                                val isUnread = doc.updateMarkerKey() !in readDocKeys
                                NewlyUpdatedDocumentRowCard(
                                    doc = doc,
                                    isUnread = isUnread,
                                    onOpen = {
                                        onMarkDocumentRead(doc)
                                        onOpenMaterialDocument(doc)
                                    },
                                    onMarkRead = { onMarkDocumentRead(doc) },
                                )
                            }
                        }
                    } else {
                        if (notifications.isEmpty()) {
                            item {
                                EmptyStateCard(
                                    title = "All Caught Up",
                                    subtitle = "New study announcements and Super Admin notices will appear here.",
                                )
                            }
                        } else {
                            items(notifications, key = { "notif_${it.id}" }) { item ->
                                val isUnread = item.id !in readNotificationIds
                                NotificationItemCard(
                                    item = item,
                                    isUnread = isUnread,
                                    onOpenMaterial = {
                                        onMarkNotificationRead(item)
                                        onOpenMaterial(item.materialId, item.title)
                                    },
                                    onMarkRead = { onMarkNotificationRead(item) },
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
private fun NewlyUpdatedDocumentRowCard(
    doc: StudyMaterial,
    isUnread: Boolean,
    onOpen: () -> Unit,
    onMarkRead: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnread) {
                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.24f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        ),
        border = BorderStroke(
            width = if (isUnread) 1.5.dp else 1.dp,
            color = if (isUnread) IndigoScale.S500.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("updates_doc_card_${doc.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(RoseScale.S500)
                        )
                        Surface(
                            color = RoseScale.S500,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    } else {
                        Surface(
                            color = EmeraldScale.S500.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.CheckCircle,
                                    contentDescription = null,
                                    tint = EmeraldScale.S600,
                                    modifier = Modifier.size(12.dp),
                                )
                                Text(
                                    text = stringResource(R.string.read_label),
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = EmeraldScale.S600,
                                )
                            }
                        }
                    }
                    CategoryPill(doc.categoryDisplayLabel)
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = FormatUtils.formatDate(doc.latestUpdateTimestamp()),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.Description,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp),
                )
                Text(
                    text = doc.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                )
            }

            val metaLine = buildString {
                if (doc.subjectName.isNotBlank()) append(doc.subjectName)
                if (doc.branchName.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append(doc.branchName)
                }
                if (doc.semester in 1..8) {
                    if (isNotEmpty()) append(" • ")
                    append("Sem ${doc.semester}")
                }
                if (doc.publisherName.isNotBlank()) {
                    if (isNotEmpty()) append(" • ")
                    append("By ${doc.publisherName}")
                }
            }
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (doc.description.isNotBlank()) {
                Text(
                    text = doc.description,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                TextButton(
                    onClick = onOpen,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("updates_open_doc_${doc.id}"),
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.MenuBook,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Open Document")
                }

                if (isUnread) {
                    TextButton(
                        onClick = onMarkRead,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("updates_mark_doc_read_${doc.id}"),
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Done,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.mark_read))
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun NotificationItemCard(
    item: AppNotification,
    isUnread: Boolean,
    onOpenMaterial: () -> Unit,
    onMarkRead: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isUnread) {
                MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.28f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLowest
            }
        ),
        border = BorderStroke(
            width = if (isUnread) 1.5.dp else 1.dp,
            color = if (isUnread) MaterialTheme.colorScheme.secondary.copy(alpha = 0.55f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("updates_notif_card_${item.id}"),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (isUnread) {
                        Box(
                            modifier = Modifier
                                .size(9.dp)
                                .clip(CircleShape)
                                .background(RoseScale.S500)
                        )
                    }
                    Icon(
                        imageVector = if (item.parsedType == NotificationType.ANNOUNCEMENT) {
                            Icons.Filled.Campaign
                        } else {
                            Icons.Filled.NotificationsActive
                        },
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(20.dp),
                    )
                    CategoryPill(item.parsedType.displayLabel)
                    if (isUnread) {
                        Surface(
                            color = RoseScale.S500,
                            shape = RoundedCornerShape(6.dp),
                        ) {
                            Text(
                                text = "NEW",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                            )
                        }
                    }
                }
                Spacer(Modifier.width(8.dp))
                Text(
                    text = FormatUtils.formatDate(item.createdAt),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Medium,
            )
            Text(
                text = item.body,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (item.materialId.isNotBlank()) {
                    TextButton(
                        onClick = onOpenMaterial,
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.MenuBook, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Open Document")
                    }
                }
                if (isUnread) {
                    TextButton(
                        onClick = onMarkRead,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .testTag("updates_mark_notif_read_${item.id}"),
                    ) {
                        Icon(Icons.Filled.Done, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(stringResource(R.string.mark_read))
                    }
                }
            }
        }
    }
}
