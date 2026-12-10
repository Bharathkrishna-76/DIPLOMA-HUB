package com.diplomastudyhub.student

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.theme.LocalDesignGradients
import com.diplomastudyhub.core.ui.GlassSurfaceCard
import com.diplomastudyhub.core.ui.GradientButton
import kotlinx.coroutines.delay
import java.util.Locale

@Composable
fun StudyFocusTimerCard(
    focusSessionsCompleted: Int,
    totalFocusMinutes: Int,
    onFocusSessionCompleted: (minutes: Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val gradients = LocalDesignGradients.current
    var expanded by rememberSaveable { mutableStateOf(false) }
    var isFocusMode by rememberSaveable { mutableStateOf(true) } // true = 25m focus, false = 5m break
    val totalSeconds = if (isFocusMode) 25 * 60 else 5 * 60
    var remainingSeconds by rememberSaveable { mutableIntStateOf(25 * 60) }
    var isRunning by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(isRunning, remainingSeconds) {
        if (isRunning && remainingSeconds > 0) {
            delay(1000L)
            remainingSeconds -= 1
            if (remainingSeconds == 0) {
                isRunning = false
                if (isFocusMode) {
                    onFocusSessionCompleted(25)
                    isFocusMode = false
                    remainingSeconds = 5 * 60
                } else {
                    isFocusMode = true
                    remainingSeconds = 25 * 60
                }
            }
        }
    }

    val minutes = remainingSeconds / 60
    val seconds = remainingSeconds % 60
    val timeText = String.format(Locale.US, "%02d:%02d", minutes, seconds)
    val progress = remember(remainingSeconds, totalSeconds) {
        1f - (remainingSeconds.toFloat() / totalSeconds.toFloat()).coerceIn(0f, 1f)
    }

    GlassSurfaceCard(
        shape = RoundedCornerShape(18.dp),
        contentPadding = 14.dp,
        modifier = modifier.testTag("study_focus_timer_card"),
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f),
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(gradients.primaryButton),
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Timer,
                            contentDescription = "Study focus timer",
                            tint = Color.White,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                    Column {
                        Text(
                            text = if (isRunning) "Focus • $timeText" else "Study Focus Timer",
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                        )
                        Text(
                            text = if (focusSessionsCompleted > 0) {
                                "$focusSessionsCompleted sessions • ${totalFocusMinutes}m studied"
                            } else {
                                "25m focus / 5m break"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
                IconButton(
                    onClick = { expanded = !expanded },
                    modifier = Modifier.testTag("focus_timer_expand_button"),
                ) {
                    Icon(
                        imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                        contentDescription = if (expanded) "Collapse timer" else "Expand timer",
                    )
                }
            }

            AnimatedVisibility(visible = expanded || isRunning) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = isFocusMode,
                            onClick = {
                                isRunning = false
                                isFocusMode = true
                                remainingSeconds = 25 * 60
                            },
                            label = { Text("Focus 25m") },
                            modifier = Modifier.testTag("focus_mode_25m"),
                        )
                        FilterChip(
                            selected = !isFocusMode,
                            onClick = {
                                isRunning = false
                                isFocusMode = false
                                remainingSeconds = 5 * 60
                            },
                            label = { Text("Break 5m") },
                            modifier = Modifier.testTag("focus_mode_5m"),
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            Text(
                                text = timeText,
                                style = MaterialTheme.typography.headlineMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            LinearProgressIndicator(
                                progress = { progress },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        GradientButton(
                            text = if (isRunning) "Pause" else "Start",
                            icon = if (isRunning) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            onClick = { isRunning = !isRunning },
                            modifier = Modifier
                                .weight(1f)
                                .testTag("focus_timer_play_pause"),
                        )
                        OutlinedButton(
                            onClick = {
                                isRunning = false
                                remainingSeconds = totalSeconds
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .testTag("focus_timer_reset"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Reset timer", modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(4.dp))
                            Text("Reset")
                        }
                    }
                }
            }
        }
    }
}
