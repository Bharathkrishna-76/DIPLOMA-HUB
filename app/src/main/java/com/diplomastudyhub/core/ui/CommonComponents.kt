package com.diplomastudyhub.core.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.MenuBook
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diplomastudyhub.core.model.MaterialCategory
import com.diplomastudyhub.core.model.MaterialStatus
import com.diplomastudyhub.core.model.StudyMaterial
import com.diplomastudyhub.core.theme.AmberScale
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.theme.RoseScale
import com.diplomastudyhub.core.theme.StatusApproved
import com.diplomastudyhub.core.theme.StatusArchived
import com.diplomastudyhub.core.theme.StatusPending
import com.diplomastudyhub.core.theme.StatusRejected
import com.diplomastudyhub.core.theme.VioletScale
import com.diplomastudyhub.core.util.FormatUtils
import com.example.R

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StudyMaterialCard(
    material: StudyMaterial,
    isBookmarked: Boolean,
    onReadClick: () -> Unit,
    onBookmarkToggle: () -> Unit,
    modifier: Modifier = Modifier,
    showStatusBadge: Boolean = false,
) {
    val gradients = LocalDesignGradients.current
    val categoryColors = categoryGradientColors(material.parsedCategory)

    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(MaterialTheme.colorScheme.surfaceContainerLowest)
            .border(1.dp, gradients.cardBorder, RoundedCornerShape(18.dp))
            .testTag("material_card_${material.id}"),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Subtle colorful accent bar across the top edge
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.5.dp)
                    .background(Brush.horizontalGradient(categoryColors)),
            )

            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top,
                ) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f),
                    ) {
                        CategoryPill(
                            label = material.categoryDisplayLabel,
                            gradientColors = categoryColors,
                        )
                        ScopePill(label = material.documentFormat.badge)
                        ScopePill(label = "SEM ${material.semester}")
                        if (material.subjectCode.isNotBlank()) {
                            ScopePill(label = material.subjectCode)
                        }
                        if (showStatusBadge) {
                            StatusBadge(status = material.parsedStatus)
                        }
                    }
                    IconButton(
                        onClick = onBookmarkToggle,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("bookmark_button_${material.id}"),
                    ) {
                        Icon(
                            imageVector = if (isBookmarked) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                            contentDescription = if (isBookmarked) stringResource(R.string.action_remove_bookmark) else stringResource(R.string.action_bookmark),
                            tint = if (isBookmarked) AmberScale.S500 else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }

                Text(
                    text = material.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )

                Text(
                    text = "${material.subjectName} • ${material.branchName}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )

                BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                    val stackAction = maxWidth < 310.dp || LocalDensity.current.fontScale >= 1.25f
                    if (stackAction) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            MaterialMetaLine(material = material, modifier = Modifier.fillMaxWidth())
                            ReadMaterialButton(
                                materialId = material.id,
                                onReadClick = onReadClick,
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    } else {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            MaterialMetaLine(
                                material = material,
                                modifier = Modifier.weight(1f),
                            )
                            Spacer(Modifier.width(8.dp))
                            ReadMaterialButton(
                                materialId = material.id,
                                onReadClick = onReadClick,
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun categoryGradientColors(category: MaterialCategory): List<Color> = when (category) {
    MaterialCategory.NOTES -> listOf(IndigoScale.S500, VioletScale.S500)
    MaterialCategory.PREVIOUS_PAPER -> listOf(RoseScale.S500, AmberScale.S500)
    MaterialCategory.MODEL_PAPER -> listOf(AmberScale.S500, RoseScale.S500)
    MaterialCategory.IMPORTANT_QUESTIONS -> listOf(VioletScale.S500, RoseScale.S500)
    MaterialCategory.LAB_MANUAL -> listOf(CyanScale.S500, IndigoScale.S500)
    MaterialCategory.ASSIGNMENT -> listOf(EmeraldScale.S500, CyanScale.S500)
    MaterialCategory.OTHER -> listOf(IndigoScale.S500, CyanScale.S500)
}

@Composable
private fun MaterialMetaLine(
    material: StudyMaterial,
    modifier: Modifier = Modifier,
) {
    Text(
        text = "${FormatUtils.formatDate(material.uploadedAt)} • ${FormatUtils.formatFileSize(material.fileSizeBytes)}",
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
        modifier = modifier,
    )
}

@Composable
private fun ReadMaterialButton(
    materialId: String,
    onReadClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    GradientButton(
        text = stringResource(R.string.action_read),
        icon = Icons.AutoMirrored.Filled.MenuBook,
        onClick = onReadClick,
        shape = RoundedCornerShape(12.dp),
        modifier = modifier.testTag("read_button_$materialId"),
    )
}

@Composable
fun CategoryPill(
    label: String,
    gradientColors: List<Color> = listOf(IndigoScale.S500, VioletScale.S500),
) {
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(8.dp))
            .background(Brush.horizontalGradient(gradientColors))
            .padding(horizontal = 8.dp, vertical = 4.dp),
    ) {
        Text(
            text = label.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Bold,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun ScopePill(label: String) {
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun StatusBadge(status: MaterialStatus) {
    val bgColor = when (status) {
        MaterialStatus.PUBLISHED -> StatusApproved
        MaterialStatus.PENDING -> StatusPending
        MaterialStatus.REJECTED -> StatusRejected
        MaterialStatus.ARCHIVED -> StatusArchived
    }
    Surface(
        color = bgColor.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, bgColor.copy(alpha = 0.5f)),
        shape = RoundedCornerShape(8.dp),
    ) {
        Text(
            text = status.displayLabel.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = bgColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
        )
    }
}

@Composable
fun SkeletonMaterialList(count: Int = 3) {
    val shimmer = AnimatedShimmerBrush()
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        repeat(count) {
            GlassSurfaceCard(
                shape = RoundedCornerShape(18.dp),
                contentPadding = 14.dp,
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Box(
                            Modifier
                                .size(width = 72.dp, height = 22.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmer)
                        )
                        Box(
                            Modifier
                                .size(width = 56.dp, height = 22.dp)
                                .clip(RoundedCornerShape(8.dp))
                                .background(shimmer)
                        )
                    }
                    Box(
                        Modifier
                            .fillMaxWidth(0.84f)
                            .height(18.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmer)
                    )
                    Box(
                        Modifier
                            .fillMaxWidth(0.55f)
                            .height(14.dp)
                            .clip(RoundedCornerShape(6.dp))
                            .background(shimmer)
                    )
                }
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    emojiBadge: String? = null,
) {
    val gradients = LocalDesignGradients.current
    GlassSurfaceCard(
        modifier = modifier,
        shape = RoundedCornerShape(20.dp),
        contentPadding = 22.dp,
    ) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(gradients.primaryButton),
                contentAlignment = Alignment.Center,
            ) {
                if (!emojiBadge.isNullOrBlank()) {
                    Text(
                        text = emojiBadge,
                        fontSize = 26.sp,
                        textAlign = TextAlign.Center,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Filled.FolderOpen,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(26.dp),
                    )
                }
            }
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
            )
            if (subtitle.isNotBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
            if (actionLabel != null && onAction != null) {
                GradientButton(
                    text = actionLabel,
                    onClick = onAction,
                    shape = CircleShape,
                )
            }
        }
    }
}

@Composable
fun ErrorRetryCard(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Card(
        shape = RoundedCornerShape(18.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer),
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(
                    imageVector = Icons.Filled.ErrorOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onErrorContainer,
                )
                Text(
                    text = "Error",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onErrorContainer,
                )
            }
            Text(
                text = message,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onErrorContainer,
            )
            OutlinedButton(
                onClick = onRetry,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onErrorContainer.copy(alpha = 0.5f)),
                modifier = Modifier.heightIn(min = 48.dp),
            ) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(stringResource(R.string.retry), color = MaterialTheme.colorScheme.onErrorContainer)
            }
        }
    }
}
