package com.diplomastudyhub.staff

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.theme.CyanScale
import com.diplomastudyhub.core.theme.EmeraldScale
import com.diplomastudyhub.core.theme.IndigoScale
import com.diplomastudyhub.core.theme.VioletScale
import com.diplomastudyhub.core.util.FormatUtils
import kotlin.math.roundToInt

/**
 * Animated upload progress card with spring-interpolated progress fill, moving glossy shimmer
 * sweep, pulsing cloud-upload badge, live percentage readout, and byte/part transfer telemetry.
 */
@Composable
fun AnimatedUploadProgressCard(
    progressState: UploadProgressState,
    modifier: Modifier = Modifier,
) {
    AnimatedVisibility(
        visible = progressState.active,
        enter = expandVertically(
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioMediumBouncy,
                stiffness = Spring.StiffnessMediumLow,
            ),
        ) + fadeIn(animationSpec = tween(220)),
        exit = shrinkVertically(animationSpec = tween(220)) + fadeOut(animationSpec = tween(180)),
        modifier = modifier,
    ) {
        val animatedProgress by animateFloatAsState(
            targetValue = progressState.progress.coerceIn(0f, 1f),
            animationSpec = spring(
                dampingRatio = Spring.DampingRatioNoBouncy,
                stiffness = Spring.StiffnessLow,
            ),
            label = "upload_progress_fill",
        )
        val percent = (animatedProgress * 100f).roundToInt().coerceIn(0, 100)

        val infiniteTransition = rememberInfiniteTransition(label = "upload_progress_motion")
        val shimmerOffset by infiniteTransition.animateFloat(
            initialValue = -0.35f,
            targetValue = 1.35f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1250, easing = LinearEasing),
                repeatMode = RepeatMode.Restart,
            ),
            label = "upload_shimmer_sweep",
        )
        val pulseScale by infiniteTransition.animateFloat(
            initialValue = 0.94f,
            targetValue = 1.24f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 1050, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "upload_pulse_scale",
        )
        val iconBobDp by infiniteTransition.animateFloat(
            initialValue = 2.2f,
            targetValue = -2.2f,
            animationSpec = infiniteRepeatable(
                animation = tween(durationMillis = 780, easing = FastOutSlowInEasing),
                repeatMode = RepeatMode.Reverse,
            ),
            label = "upload_icon_bob",
        )

        val primaryColor = MaterialTheme.colorScheme.primary
        val secondaryColor = MaterialTheme.colorScheme.secondary
        val accentStart = if (progressState.completed) EmeraldScale.S600 else IndigoScale.S600
        val accentMid = if (progressState.completed) EmeraldScale.S500 else primaryColor
        val accentEnd = if (progressState.completed) CyanScale.S500 else VioletScale.S500
        val trackColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.85f)

        Surface(
            shape = RoundedCornerShape(20.dp),
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 6.dp,
            shadowElevation = 6.dp,
            border = BorderStroke(
                width = 1.2.dp,
                brush = Brush.linearGradient(
                    listOf(
                        accentStart.copy(alpha = 0.45f),
                        accentEnd.copy(alpha = 0.45f),
                    ),
                ),
            ),
            modifier = Modifier
                .fillMaxWidth()
                .testTag("upload_progress_card"),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        Brush.linearGradient(
                            listOf(
                                accentStart.copy(alpha = 0.08f),
                                secondaryColor.copy(alpha = 0.04f),
                                accentEnd.copy(alpha = 0.08f),
                            ),
                        ),
                    )
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    Box(
                        modifier = Modifier.size(46.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (!progressState.completed) {
                            Box(
                                modifier = Modifier
                                    .size(40.dp)
                                    .scale(pulseScale)
                                    .clip(CircleShape)
                                    .background(accentMid.copy(alpha = 0.22f)),
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(40.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(Brush.linearGradient(listOf(accentStart, accentEnd))),
                            contentAlignment = Alignment.Center,
                        ) {
                            AnimatedContent(
                                targetState = progressState.completed,
                                transitionSpec = {
                                    (scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn())
                                        .togetherWith(scaleOut() + fadeOut())
                                },
                                label = "upload_status_icon",
                            ) { isDone ->
                                if (isDone) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = "Upload complete",
                                        tint = Color.White,
                                        modifier = Modifier.size(22.dp),
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.CloudUpload,
                                        contentDescription = "Uploading document",
                                        tint = Color.White,
                                        modifier = Modifier
                                            .size(22.dp)
                                            .offset(y = iconBobDp.dp),
                                    )
                                }
                            }
                        }
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp),
                    ) {
                        Text(
                            text = progressState.fileName.ifBlank { "Uploading document" },
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            color = MaterialTheme.colorScheme.onSurface,
                        )
                        Text(
                            text = progressState.stageLabel.ifBlank { "Uploading..." },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }

                    Surface(
                        color = if (progressState.completed) {
                            EmeraldScale.S500.copy(alpha = 0.16f)
                        } else {
                            primaryColor.copy(alpha = 0.14f)
                        },
                        shape = RoundedCornerShape(999.dp),
                    ) {
                        Text(
                            text = "$percent%",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold,
                            color = if (progressState.completed) EmeraldScale.S600 else primaryColor,
                            modifier = Modifier
                                .padding(horizontal = 10.dp, vertical = 5.dp)
                                .testTag("upload_progress_percent"),
                        )
                    }
                }

                // Animated gradient progress bar with continuous glossy shimmer sweep
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(12.dp)
                        .clip(RoundedCornerShape(999.dp))
                        .semantics {
                            progressBarRangeInfo = ProgressBarRangeInfo(animatedProgress, 0f..1f)
                        }
                        .testTag("upload_progress_bar"),
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val radius = CornerRadius(size.height / 2f, size.height / 2f)
                        drawRoundRect(
                            color = trackColor,
                            cornerRadius = radius,
                        )

                        val fillWidth = (size.width * animatedProgress).coerceAtLeast(
                            if (animatedProgress > 0f) size.height else 0f,
                        )
                        if (fillWidth > 0f) {
                            drawRoundRect(
                                brush = Brush.horizontalGradient(
                                    colors = listOf(accentStart, accentMid, accentEnd),
                                    startX = 0f,
                                    endX = fillWidth.coerceAtLeast(1f),
                                ),
                                size = Size(fillWidth, size.height),
                                cornerRadius = radius,
                            )

                            if (!progressState.completed) {
                                val bandWidth = (size.width * 0.28f).coerceAtLeast(48f)
                                val shimmerX = shimmerOffset * fillWidth
                                drawRoundRect(
                                    brush = Brush.horizontalGradient(
                                        colors = listOf(
                                            Color.Transparent,
                                            Color.White.copy(alpha = 0.45f),
                                            Color.Transparent,
                                        ),
                                        startX = shimmerX - bandWidth / 2f,
                                        endX = shimmerX + bandWidth / 2f,
                                    ),
                                    size = Size(fillWidth, size.height),
                                    cornerRadius = radius,
                                )

                                // Bright leading glow dot at the progress head
                                val tipX = (fillWidth - size.height / 2f).coerceAtLeast(size.height / 2f)
                                drawCircle(
                                    color = Color.White.copy(alpha = 0.55f),
                                    radius = size.height * 0.34f,
                                    center = Offset(tipX, size.height / 2f),
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    val bytesText = if (progressState.totalBytes > 0L) {
                        val transferred = progressState.bytesTransferred.coerceIn(0L, progressState.totalBytes)
                        "${FormatUtils.formatFileSize(transferred)} / ${FormatUtils.formatFileSize(progressState.totalBytes)}"
                    } else {
                        "Transferring securely..."
                    }
                    Text(
                        text = bytesText,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    val detailText = when {
                        progressState.completed -> "Saved"
                        progressState.totalChunks > 1 -> "Part ${progressState.currentChunk.coerceAtMost(progressState.totalChunks)} / ${progressState.totalChunks}"
                        else -> "Encrypting & uploading"
                    }
                    Text(
                        text = detailText,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = if (progressState.completed) EmeraldScale.S600 else primaryColor,
                    )
                }
            }
        }
    }
}
