package com.diplomastudyhub.core.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Container-driven responsive layout tiers derived from BoxWithConstraints available width
 * rather than fixed device assumptions.
 */
enum class ResponsiveWidthTier {
    /** Very small or heavily zoomed phones (< 360.dp) */
    NARROW,
    /** Standard handheld portrait phones (360.dp..599.dp) */
    COMPACT,
    /** Foldables, landscape phones, and small tablets (600.dp..839.dp) */
    MEDIUM,
    /** Large tablets and desktop/ChromeOS windows (>= 840.dp) */
    EXPANDED,
}

data class ResponsiveMetrics(
    val widthTier: ResponsiveWidthTier,
    val availableWidth: Dp,
    val availableHeight: Dp,
    val horizontalPadding: Dp,
    val contentMaxWidth: Dp,
    val isCompactHeight: Boolean,
    val isLargeFontScale: Boolean,
) {
    val isNarrowOrLargeFont: Boolean
        get() = widthTier == ResponsiveWidthTier.NARROW || isLargeFontScale

    val kpiColumns: Int
        get() = when {
            widthTier == ResponsiveWidthTier.NARROW && isLargeFontScale -> 1
            widthTier == ResponsiveWidthTier.EXPANDED -> 4
            widthTier == ResponsiveWidthTier.MEDIUM -> 3
            else -> 2
        }
}

@Composable
fun rememberResponsiveMetrics(
    maxWidth: Dp,
    maxHeight: Dp,
): ResponsiveMetrics {
    val fontScale = LocalDensity.current.fontScale
    val tier = when {
        maxWidth < 360.dp -> ResponsiveWidthTier.NARROW
        maxWidth < 600.dp -> ResponsiveWidthTier.COMPACT
        maxWidth < 840.dp -> ResponsiveWidthTier.MEDIUM
        else -> ResponsiveWidthTier.EXPANDED
    }
    val horizontalPadding = when (tier) {
        ResponsiveWidthTier.NARROW -> 12.dp
        ResponsiveWidthTier.COMPACT -> 16.dp
        ResponsiveWidthTier.MEDIUM -> 20.dp
        ResponsiveWidthTier.EXPANDED -> 24.dp
    }
    val contentMaxWidth = when (tier) {
        ResponsiveWidthTier.NARROW, ResponsiveWidthTier.COMPACT -> Dp.Unspecified
        ResponsiveWidthTier.MEDIUM -> 760.dp
        ResponsiveWidthTier.EXPANDED -> 960.dp
    }
    return ResponsiveMetrics(
        widthTier = tier,
        availableWidth = maxWidth,
        availableHeight = maxHeight,
        horizontalPadding = horizontalPadding,
        contentMaxWidth = contentMaxWidth,
        isCompactHeight = maxHeight < 500.dp,
        isLargeFontScale = fontScale >= 1.25f,
    )
}

/**
 * Centers content on medium/expanded screens while letting compact phones use the full width.
 * Never overrides existing theme, colors, or card designs.
 */
@Composable
fun ResponsiveScreenContainer(
    maxContentWidth: Dp = 840.dp,
    modifier: Modifier = Modifier,
    content: @Composable (ResponsiveMetrics) -> Unit,
) {
    BoxWithConstraints(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter,
    ) {
        val metrics = rememberResponsiveMetrics(maxWidth = maxWidth, maxHeight = maxHeight)
        val constrainedModifier = if (maxWidth >= 600.dp) {
            Modifier
                .fillMaxSize()
                .widthIn(max = maxContentWidth)
        } else {
            Modifier.fillMaxSize()
        }
        Box(
            modifier = constrainedModifier,
            contentAlignment = Alignment.TopCenter,
        ) {
            content(metrics)
        }
    }
}

/**
 * Equal-width multi-column grid built with Row + weight(1f) so KPI/stat cards never leave
 * uneven half-width gaps or overflow horizontally across 320dp..tablet widths.
 */
@Composable
fun <T> ResponsiveCardGrid(
    items: List<T>,
    columns: Int,
    horizontalSpacing: Dp = 10.dp,
    verticalSpacing: Dp = 10.dp,
    modifier: Modifier = Modifier,
    itemContent: @Composable (item: T, modifier: Modifier) -> Unit,
) {
    val safeCols = columns.coerceAtLeast(1)
    val rows = items.chunked(safeCols)
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(verticalSpacing),
    ) {
        rows.forEach { rowItems ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(horizontalSpacing),
                verticalAlignment = Alignment.Top,
            ) {
                rowItems.forEach { item ->
                    itemContent(item, Modifier.weight(1f))
                }
                repeat(safeCols - rowItems.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}
