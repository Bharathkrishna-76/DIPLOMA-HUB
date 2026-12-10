package com.diplomastudyhub.pdf

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.Base64
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Notes
import androidx.compose.material.icons.filled.Code
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.diplomastudyhub.data.local.ReaderThemeMode

private fun decodeSampledBitmap(bytes: ByteArray, maxDimension: Int = 1280): Bitmap? {
    return runCatching {
        val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
        var sample = 1
        val maxSide = maxOf(bounds.outWidth, bounds.outHeight)
        while (maxSide > 0 && maxSide / sample > maxDimension) {
            sample *= 2
        }
        val opts = BitmapFactory.Options().apply { inSampleSize = sample }
        BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
    }.getOrNull()
}

private data class ReaderColors(
    val paperBg: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val accentBg: Color,
)

@Composable
private fun resolveReaderColors(mode: ReaderThemeMode): ReaderColors = when (mode) {
    ReaderThemeMode.DAY -> ReaderColors(
        paperBg = MaterialTheme.colorScheme.surface,
        textPrimary = MaterialTheme.colorScheme.onSurface,
        textSecondary = MaterialTheme.colorScheme.onSurfaceVariant,
        accentBg = MaterialTheme.colorScheme.primaryContainer,
    )
    ReaderThemeMode.SEPIA -> ReaderColors(
        paperBg = Color(0xFFF6ECD8),
        textPrimary = Color(0xFF3A2B1C),
        textSecondary = Color(0xFF6B5642),
        accentBg = Color(0xFFEAD7B7),
    )
    ReaderThemeMode.NIGHT -> ReaderColors(
        paperBg = Color(0xFF151924),
        textPrimary = Color(0xFFE6ECF5),
        textSecondary = Color(0xFF9AA8BD),
        accentBg = Color(0xFF232B3E),
    )
}

// ==================== WORD (.docx) IN-APP READER ====================

@Composable
fun WordDocumentReader(
    document: ParsedWordDocument,
    fontScale: Float,
    searchQuery: String,
    modifier: Modifier = Modifier,
    readerTheme: ReaderThemeMode = ReaderThemeMode.DAY,
) {
    val palette = resolveReaderColors(readerTheme)
    val cleanQuery = searchQuery.trim()
    val filteredBlocks = remember(document, cleanQuery) {
        if (cleanQuery.isBlank()) {
            document.blocks
        } else {
            document.blocks.filter { block ->
                when (block) {
                    is WordBlock.Paragraph -> block.plainText.contains(cleanQuery, ignoreCase = true)
                    is WordBlock.Table -> block.rows.flatten().any { it.contains(cleanQuery, ignoreCase = true) }
                    is WordBlock.EmbeddedImage -> false
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Surface(
            color = palette.paperBg,
            contentColor = palette.textPrimary,
            tonalElevation = 1.dp,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .padding(horizontal = 12.dp, vertical = 10.dp)
                .testTag("word_reader_surface"),
        ) {
            if (filteredBlocks.isEmpty()) {
                Box(modifier = Modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
                    Text(
                        text = if (cleanQuery.isNotBlank()) "No matches for \"$cleanQuery\"." else "This Word document has no readable text.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    itemsIndexed(filteredBlocks) { idx, block ->
                        when (block) {
                            is WordBlock.Paragraph -> WordParagraphView(
                                block = block,
                                fontScale = fontScale,
                                highlightQuery = cleanQuery,
                                textColor = palette.textPrimary,
                            )
                            is WordBlock.Table -> DocumentTableView(
                                rows = block.rows,
                                fontScale = fontScale,
                                textColor = palette.textPrimary,
                                headerBgColor = palette.accentBg,
                            )
                            is WordBlock.EmbeddedImage -> {
                                val bmp = remember(idx, block.name) { decodeSampledBitmap(block.bytes) }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = block.name,
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 320.dp)
                                            .clip(RoundedCornerShape(10.dp)),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun WordParagraphView(
    block: WordBlock.Paragraph,
    fontScale: Float,
    highlightQuery: String,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
) {
    val baseSp = when (block.headingLevel) {
        1 -> 22f
        2 -> 19f
        3 -> 16.5f
        4 -> 15.5f
        else -> 14.5f
    } * fontScale

    val lineHeightSp = (baseSp * 1.42f).sp
    val highlightColor = MaterialTheme.colorScheme.tertiaryContainer
    val isHeading = block.headingLevel in 1..4

    val annotated = buildAnnotatedString {
        if (block.isBullet && !isHeading) {
            withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append("•  ") }
        }
        block.runs.forEach { run ->
            val style = SpanStyle(
                fontWeight = if (run.bold || isHeading) FontWeight.Bold else FontWeight.Normal,
                fontStyle = if (run.italic) FontStyle.Italic else FontStyle.Normal,
                textDecoration = if (run.underline) TextDecoration.Underline else TextDecoration.None,
            )
            if (highlightQuery.isBlank()) {
                withStyle(style) { append(run.text) }
            } else {
                var start = 0
                val lowerText = run.text.lowercase()
                val lowerQuery = highlightQuery.lowercase()
                while (start < run.text.length) {
                    val found = lowerText.indexOf(lowerQuery, start)
                    if (found < 0) {
                        withStyle(style) { append(run.text.substring(start)) }
                        break
                    }
                    if (found > start) {
                        withStyle(style) { append(run.text.substring(start, found)) }
                    }
                    withStyle(style.copy(background = highlightColor)) {
                        append(run.text.substring(found, found + highlightQuery.length))
                    }
                    start = found + highlightQuery.length
                }
            }
        }
    }

    Text(
        text = annotated,
        fontSize = baseSp.sp,
        lineHeight = lineHeightSp,
        color = if (isHeading) MaterialTheme.colorScheme.primary else textColor,
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = if (block.isBullet && !isHeading) 10.dp else 0.dp,
                top = if (isHeading) 6.dp else 0.dp,
            ),
    )
}

@Composable
private fun DocumentTableView(
    rows: List<List<String>>,
    fontScale: Float,
    textColor: Color = MaterialTheme.colorScheme.onSurface,
    headerBgColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val borderColor = MaterialTheme.colorScheme.outlineVariant
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .horizontalScroll(rememberScrollState())
            .clip(RoundedCornerShape(10.dp))
            .border(1.dp, borderColor, RoundedCornerShape(10.dp)),
    ) {
        rows.forEachIndexed { rowIndex, row ->
            Row(
                modifier = Modifier
                    .background(if (rowIndex == 0) headerBgColor else Color.Transparent)
                    .padding(vertical = 8.dp, horizontal = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                row.forEach { cell ->
                    Text(
                        text = cell.ifBlank { "—" },
                        fontSize = (13f * fontScale).sp,
                        fontWeight = if (rowIndex == 0) FontWeight.SemiBold else FontWeight.Normal,
                        color = textColor,
                        modifier = Modifier.widthIn(min = 96.dp, max = 220.dp),
                    )
                }
            }
            if (rowIndex < rows.lastIndex) {
                HorizontalDivider(color = borderColor)
            }
        }
    }
}

// ==================== POWERPOINT (.pptx) IN-APP SLIDE READER ====================

@Composable
fun PowerPointSlideReader(
    presentation: ParsedPresentation,
    currentSlideIndex: Int,
    onSlideSelect: (Int) -> Unit,
    fontScale: Float,
    modifier: Modifier = Modifier,
    readerTheme: ReaderThemeMode = ReaderThemeMode.DAY,
) {
    val palette = resolveReaderColors(readerTheme)
    val slides = presentation.slides
    if (slides.isEmpty()) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("No slides available in this presentation.")
        }
        return
    }
    val safeIndex = currentSlideIndex.coerceIn(0, slides.lastIndex)
    val slide = slides[safeIndex]
    var showNotes by remember(safeIndex) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("pptx_reader_surface"),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Slide canvas card
        Surface(
            color = palette.paperBg,
            contentColor = palette.textPrimary,
            tonalElevation = 3.dp,
            shadowElevation = 4.dp,
            shape = RoundedCornerShape(18.dp),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp)
                .heightIn(min = 280.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                // Slide header bar
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.primaryContainer)
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                ) {
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "SLIDE ${slide.slideNumber} OF ${slides.size}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(
                            text = slide.title,
                            fontSize = (20f * fontScale).sp,
                            lineHeight = (26f * fontScale).sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimaryContainer,
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    slide.bullets.forEach { bullet ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(start = (bullet.level * 14).dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Text(
                                text = if (bullet.level == 0) "•" else "◦",
                                fontSize = (15f * fontScale).sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = bullet.text,
                                fontSize = (15f * fontScale).sp,
                                lineHeight = (21f * fontScale).sp,
                                color = palette.textPrimary,
                                modifier = Modifier.weight(1f),
                            )
                        }
                    }

                    slide.tables.forEach { table ->
                        DocumentTableView(
                            rows = table,
                            fontScale = fontScale,
                            textColor = palette.textPrimary,
                            headerBgColor = palette.accentBg,
                        )
                    }

                    slide.images.forEachIndexed { imgIdx, imgBytes ->
                        val bmp = remember(safeIndex, imgIdx) { decodeSampledBitmap(imgBytes) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "Slide ${slide.slideNumber} visual ${imgIdx + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 280.dp)
                                    .clip(RoundedCornerShape(12.dp)),
                            )
                        }
                    }

                    if (slide.bullets.isEmpty() && slide.tables.isEmpty() && slide.images.isEmpty()) {
                        Text(
                            text = "No additional slide body content.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }

        // Expandable speaker notes if present
        if (slide.speakerNotes.isNotBlank()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 760.dp)
                    .clickable { showNotes = !showNotes },
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.AutoMirrored.Filled.Notes, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "Speaker Notes",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Icon(
                            imageVector = if (showNotes) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = "Toggle speaker notes",
                        )
                    }
                    if (showNotes) {
                        Text(
                            text = slide.speakerNotes,
                            fontSize = (13.5f * fontScale).sp,
                            lineHeight = (19f * fontScale).sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // Slide quick-jump strip
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 760.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(vertical = 4.dp),
        ) {
            itemsIndexed(slides) { idx, item ->
                val selected = idx == safeIndex
                Surface(
                    color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHighest,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clickable { onSlideSelect(idx) },
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = "Slide ${item.slideNumber}",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

// ==================== JUPYTER NOTEBOOK (.ipynb) IN-APP READER ====================

@Composable
fun NotebookDocumentReader(
    notebook: ParsedNotebook,
    fontScale: Float,
    searchQuery: String,
    modifier: Modifier = Modifier,
    readerTheme: ReaderThemeMode = ReaderThemeMode.DAY,
) {
    val palette = resolveReaderColors(readerTheme)
    val cleanQuery = searchQuery.trim()
    val visibleCells = remember(notebook, cleanQuery) {
        if (cleanQuery.isBlank()) {
            notebook.cells
        } else {
            notebook.cells.filter { cell ->
                when (cell) {
                    is NotebookCell.Markdown -> cell.source.contains(cleanQuery, ignoreCase = true)
                    is NotebookCell.Code -> cell.source.contains(cleanQuery, ignoreCase = true) ||
                        cell.outputs.any { out ->
                            when (out) {
                                is NotebookOutput.Text -> out.content.contains(cleanQuery, ignoreCase = true)
                                is NotebookOutput.ErrorTrace -> out.evalue.contains(cleanQuery, ignoreCase = true) ||
                                    out.traceback.contains(cleanQuery, ignoreCase = true)
                                is NotebookOutput.ImageBase64 -> false
                            }
                        }
                }
            }
        }
    }

    Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 800.dp)
                .testTag("notebook_reader_surface"),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondaryContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(Icons.Filled.Code, contentDescription = null, modifier = Modifier.size(18.dp))
                            Text(
                                text = "${notebook.kernelName} (${notebook.language})",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                            )
                        }
                        Text(
                            text = "${notebook.cells.size} cells",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                        )
                    }
                }
            }

            if (visibleCells.isEmpty()) {
                item {
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = if (cleanQuery.isNotBlank()) "No cells match \"$cleanQuery\"." else "Notebook has no cells.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp),
                        )
                    }
                }
            } else {
                items(visibleCells, key = { "cell_${it.index}" }) { cell ->
                    when (cell) {
                        is NotebookCell.Markdown -> NotebookMarkdownCellCard(cell, fontScale, palette)
                        is NotebookCell.Code -> NotebookCodeCellCard(cell, notebook.language, fontScale, palette)
                    }
                }
            }
        }
    }
}

@Composable
private fun NotebookMarkdownCellCard(
    cell: NotebookCell.Markdown,
    fontScale: Float,
    palette: ReaderColors,
) {
    Surface(
        color = palette.paperBg,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(14.dp),
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            val lines = remember(cell.source) { cell.source.lines() }
            var inFence = false
            val fenceLines = mutableListOf<String>()

            // Simple readable Markdown block rendering
            val renderedBlocks = remember(lines) {
                val out = mutableListOf<Pair<String, String>>() // kind to text
                lines.forEach { rawLine ->
                    val trimmed = rawLine.trim()
                    if (trimmed.startsWith("```")) {
                        if (inFence) {
                            out.add("code" to fenceLines.joinToString("\n"))
                            fenceLines.clear()
                            inFence = false
                        } else {
                            inFence = true
                        }
                    } else if (inFence) {
                        fenceLines.add(rawLine)
                    } else if (trimmed.startsWith("### ")) {
                        out.add("h3" to trimmed.removePrefix("### ").trim())
                    } else if (trimmed.startsWith("## ")) {
                        out.add("h2" to trimmed.removePrefix("## ").trim())
                    } else if (trimmed.startsWith("# ")) {
                        out.add("h1" to trimmed.removePrefix("# ").trim())
                    } else if (trimmed.startsWith("- ") || trimmed.startsWith("* ")) {
                        out.add("bullet" to trimmed.drop(2).trim())
                    } else if (trimmed.isNotBlank()) {
                        out.add("p" to rawLine)
                    }
                }
                if (fenceLines.isNotEmpty()) {
                    out.add("code" to fenceLines.joinToString("\n"))
                }
                out
            }

            renderedBlocks.forEach { (kind, text) ->
                when (kind) {
                    "h1" -> Text(
                        text = text,
                        fontSize = (20f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    "h2" -> Text(
                        text = text,
                        fontSize = (17.5f * fontScale).sp,
                        fontWeight = FontWeight.Bold,
                        color = palette.textPrimary,
                    )
                    "h3" -> Text(
                        text = text,
                        fontSize = (15.5f * fontScale).sp,
                        fontWeight = FontWeight.SemiBold,
                        color = palette.textPrimary,
                    )
                    "bullet" -> Text(
                        text = "•  $text",
                        fontSize = (14f * fontScale).sp,
                        lineHeight = (20f * fontScale).sp,
                        color = palette.textPrimary,
                        modifier = Modifier.padding(start = 8.dp),
                    )
                    "code" -> Surface(
                        color = Color(0xFF141824),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = text,
                            fontFamily = FontFamily.Monospace,
                            fontSize = (12.5f * fontScale).sp,
                            color = Color(0xFFE2E8F0),
                            modifier = Modifier
                                .horizontalScroll(rememberScrollState())
                                .padding(12.dp),
                        )
                    }
                    else -> Text(
                        text = text,
                        fontSize = (14f * fontScale).sp,
                        lineHeight = (20f * fontScale).sp,
                        color = palette.textPrimary,
                    )
                }
            }
        }
    }
}

@Composable
private fun NotebookCodeCellCard(
    cell: NotebookCell.Code,
    language: String,
    fontScale: Float,
    palette: ReaderColors,
) {
    Surface(
        color = palette.paperBg,
        contentColor = palette.textPrimary,
        shape = RoundedCornerShape(14.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Code header
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh)
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = "In [${cell.executionCount?.toString() ?: " "}]:",
                    fontFamily = FontFamily.Monospace,
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary,
                )
                Text(
                    text = language.uppercase(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            // Code body (dark terminal surface for crisp syntax contrast in both light & dark themes)
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF111622))
                    .horizontalScroll(rememberScrollState())
                    .padding(14.dp),
            ) {
                Text(
                    text = cell.source.ifBlank { "# empty code cell" },
                    fontFamily = FontFamily.Monospace,
                    fontSize = (13f * fontScale).sp,
                    lineHeight = (19f * fontScale).sp,
                    color = Color(0xFFF1F5F9),
                )
            }

            // Cell outputs (text, plots, errors)
            if (cell.outputs.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Text(
                        text = "Out [${cell.executionCount?.toString() ?: " "}]:",
                        fontFamily = FontFamily.Monospace,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    cell.outputs.forEachIndexed { outIdx, out ->
                        when (out) {
                            is NotebookOutput.Text -> {
                                Surface(
                                    color = if (out.isStderr) {
                                        MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f)
                                    } else {
                                        MaterialTheme.colorScheme.surfaceContainerLowest
                                    },
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Text(
                                        text = out.content,
                                        fontFamily = FontFamily.Monospace,
                                        fontSize = (12.5f * fontScale).sp,
                                        lineHeight = (18f * fontScale).sp,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(10.dp),
                                    )
                                }
                            }
                            is NotebookOutput.ErrorTrace -> {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(8.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(
                                        modifier = Modifier
                                            .horizontalScroll(rememberScrollState())
                                            .padding(10.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Text(
                                            text = "${out.ename}: ${out.evalue}",
                                            fontFamily = FontFamily.Monospace,
                                            fontWeight = FontWeight.Bold,
                                            fontSize = (12.5f * fontScale).sp,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                        )
                                        if (out.traceback.isNotBlank()) {
                                            Text(
                                                text = out.traceback,
                                                fontFamily = FontFamily.Monospace,
                                                fontSize = (11.5f * fontScale).sp,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                            )
                                        }
                                    }
                                }
                            }
                            is NotebookOutput.ImageBase64 -> {
                                val bmp = remember(cell.index, outIdx) {
                                    runCatching {
                                        val bytes = Base64.decode(out.base64Data, Base64.DEFAULT)
                                        decodeSampledBitmap(bytes)
                                    }.getOrNull()
                                }
                                if (bmp != null) {
                                    Image(
                                        bitmap = bmp.asImageBitmap(),
                                        contentDescription = "Notebook output chart ${outIdx + 1}",
                                        contentScale = ContentScale.Fit,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(max = 320.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(Color.White),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
