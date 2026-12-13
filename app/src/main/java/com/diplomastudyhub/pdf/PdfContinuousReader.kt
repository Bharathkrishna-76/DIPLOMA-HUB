package com.diplomastudyhub.pdf

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.data.local.DocumentHighlightEntry
import com.diplomastudyhub.data.local.HighlightColor
import com.diplomastudyhub.data.local.ReaderThemeMode
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

/**
 * Thread-safe, LRU-cached wrapper around Android's [PdfRenderer] so continuous vertical scrolling
 * across multi-page PDFs renders pages smoothly without reopening file descriptors on every scroll.
 */
class PdfBitmapSession private constructor(
    private val pfd: ParcelFileDescriptor,
    private val renderer: PdfRenderer,
    val pageCount: Int,
    val pageAspectRatios: List<Float>,
) {
    private val renderMutex = Mutex()
    private val bitmapCache = object : LruCache<Int, Bitmap>(MAX_CACHED_PAGES) {}

    suspend fun renderPage(pageIndex: Int, targetWidthPx: Int = 1240): Bitmap? {
        if (pageIndex < 0 || pageIndex >= pageCount) return null
        bitmapCache.get(pageIndex)?.takeIf { !it.isRecycled }?.let { return it }

        return withContext(Dispatchers.IO) {
            renderMutex.withLock {
                bitmapCache.get(pageIndex)?.takeIf { !it.isRecycled }?.let { return@withLock it }
                runCatching {
                    renderer.openPage(pageIndex).use { page ->
                        val width = targetWidthPx.coerceIn(720, 1520)
                        val height = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * width)
                            .toInt()
                            .coerceAtLeast(1)
                        val bmp = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
                        bmp.eraseColor(AndroidColor.WHITE)
                        page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                        bitmapCache.put(pageIndex, bmp)
                        bmp
                    }
                }.getOrNull()
            }
        }
    }

    fun close() {
        runCatching { bitmapCache.evictAll() }
        runCatching { renderer.close() }
        runCatching { pfd.close() }
    }

    companion object {
        private const val MAX_CACHED_PAGES = 6

        fun open(file: File): PdfBitmapSession? = runCatching {
            val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
            val renderer = PdfRenderer(pfd)
            val count = renderer.pageCount
            val ratios = List(count) { idx ->
                runCatching {
                    renderer.openPage(idx).use { page ->
                        (page.width.toFloat() / page.height.coerceAtLeast(1).toFloat())
                            .coerceIn(0.45f, 1.85f)
                    }
                }.getOrDefault(0.707f)
            }
            PdfBitmapSession(
                pfd = pfd,
                renderer = renderer,
                pageCount = count,
                pageAspectRatios = ratios,
            )
        }.getOrNull()
    }
}

/**
 * Continuous vertical PDF reader with smooth multi-page scrolling, horizontal pan when zoomed,
 * double-tap zoom toggle, and interactive student highlighter overlays.
 */
@Composable
fun ContinuousPdfDocumentView(
    pdfFile: File,
    pageCount: Int,
    documentTitle: String,
    listState: LazyListState,
    scale: Float,
    onScaleChange: (Float) -> Unit,
    readerTheme: ReaderThemeMode,
    highlights: List<DocumentHighlightEntry>,
    highlightMode: Boolean,
    selectedHighlightColor: HighlightColor,
    canHighlight: Boolean,
    onVisiblePageChanged: (Int) -> Unit,
    onCreateHighlight: (pageIndex: Int, left: Float, top: Float, right: Float, bottom: Float) -> Unit,
    onTapHighlight: (DocumentHighlightEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    var session by remember(pdfFile) { mutableStateOf<PdfBitmapSession?>(null) }

    LaunchedEffect(pdfFile) {
        session = withContext(Dispatchers.IO) { PdfBitmapSession.open(pdfFile) }
    }

    DisposableEffect(pdfFile) {
        onDispose {
            session?.close()
            session = null
        }
    }

    // Track the most prominent visible page as the user scrolls continuously up or down
    LaunchedEffect(listState, pageCount) {
        snapshotFlow {
            val info = listState.layoutInfo
            val visible = info.visibleItemsInfo
            if (visible.isEmpty()) {
                listState.firstVisibleItemIndex
            } else {
                val viewportCenter = (info.viewportStartOffset + info.viewportEndOffset) / 2
                visible.minByOrNull { item ->
                    abs((item.offset + item.size / 2) - viewportCenter)
                }?.index ?: listState.firstVisibleItemIndex
            }
        }
            .distinctUntilChanged()
            .collect { activeIdx ->
                if (activeIdx in 0 until pageCount) {
                    onVisiblePageChanged(activeIdx)
                }
            }
    }

    val highlightsByPage = remember(highlights) { highlights.groupBy { it.pageIndex } }
    val horizontalScrollState = rememberScrollState()
    val activeSession = session

    if (activeSession == null) {
        Box(modifier = modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            CircularProgressIndicator()
        }
        return
    }

    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .testTag("pdf_continuous_viewer"),
    ) {
        val viewportWidth = maxWidth.coerceAtLeast(240.dp)
        val zoomedWidth = if (scale > 1.01f) viewportWidth * scale else viewportWidth

        Box(
            modifier = Modifier
                .fillMaxSize()
                .horizontalScroll(
                    state = horizontalScrollState,
                    enabled = scale > 1.01f && !highlightMode,
                ),
            contentAlignment = Alignment.TopCenter,
        ) {
            LazyColumn(
                state = listState,
                userScrollEnabled = !highlightMode,
                contentPadding = PaddingValues(
                    horizontal = if (scale <= 1.01f) 10.dp else 8.dp,
                    vertical = 10.dp,
                ),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier
                    .width(zoomedWidth)
                    .fillMaxHeight()
                    .testTag("pdf_continuous_lazy_column"),
            ) {
                items(
                    count = activeSession.pageCount,
                    key = { idx -> "pdf_page_$idx" },
                ) { pageIndex ->
                    val pageWidthFraction = if (scale < 0.99f) scale.coerceIn(0.72f, 1f) else 1f
                    val aspectRatio = activeSession.pageAspectRatios.getOrElse(pageIndex) { 0.707f }
                    val pageHighlights = highlightsByPage[pageIndex].orEmpty()

                    ContinuousPdfPageItem(
                        session = activeSession,
                        pageIndex = pageIndex,
                        totalPages = activeSession.pageCount,
                        aspectRatio = aspectRatio,
                        documentTitle = documentTitle,
                        readerTheme = readerTheme,
                        highlights = pageHighlights,
                        highlightMode = highlightMode && canHighlight,
                        selectedHighlightColor = selectedHighlightColor,
                        onDoubleTapZoom = {
                            if (!highlightMode) {
                                onScaleChange(if (scale > 1.25f) 1f else 1.75f)
                            }
                        },
                        onCreateHighlight = { l, t, r, b ->
                            onCreateHighlight(pageIndex, l, t, r, b)
                        },
                        onTapHighlight = onTapHighlight,
                        modifier = Modifier.fillMaxWidth(pageWidthFraction),
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinuousPdfPageItem(
    session: PdfBitmapSession,
    pageIndex: Int,
    totalPages: Int,
    aspectRatio: Float,
    documentTitle: String,
    readerTheme: ReaderThemeMode,
    highlights: List<DocumentHighlightEntry>,
    highlightMode: Boolean,
    selectedHighlightColor: HighlightColor,
    onDoubleTapZoom: () -> Unit,
    onCreateHighlight: (left: Float, top: Float, right: Float, bottom: Float) -> Unit,
    onTapHighlight: (DocumentHighlightEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    val bitmap by produceState<Bitmap?>(initialValue = null, key1 = session, key2 = pageIndex) {
        value = session.renderPage(pageIndex)
    }

    var dragStart by remember(pageIndex, highlightMode) { mutableStateOf<Offset?>(null) }
    var dragEnd by remember(pageIndex, highlightMode) { mutableStateOf<Offset?>(null) }

    Box(
        modifier = modifier
            .aspectRatio(aspectRatio)
            .shadow(4.dp, RoundedCornerShape(10.dp))
            .clip(RoundedCornerShape(10.dp))
            .background(Color.White)
            .pointerInput(highlightMode, highlights) {
                detectTapGestures(
                    onDoubleTap = { onDoubleTapZoom() },
                    onTap = { tapOffset ->
                        if (size.width <= 0 || size.height <= 0) return@detectTapGestures
                        val normX = (tapOffset.x / size.width.toFloat()).coerceIn(0f, 1f)
                        val normY = (tapOffset.y / size.height.toFloat()).coerceIn(0f, 1f)
                        val hit = highlights.lastOrNull { hl ->
                            normX in (hl.leftFraction - 0.02f)..(hl.rightFraction + 0.02f) &&
                                normY in (hl.topFraction - 0.02f)..(hl.bottomFraction + 0.02f)
                        }
                        if (hit != null) {
                            onTapHighlight(hit)
                        }
                    },
                )
            }
            .then(
                if (highlightMode) {
                    Modifier.pointerInput(pageIndex, selectedHighlightColor) {
                        detectDragGestures(
                            onDragStart = { start ->
                                dragStart = start
                                dragEnd = start
                            },
                            onDrag = { change, _ ->
                                change.consume()
                                dragEnd = change.position
                            },
                            onDragCancel = {
                                dragStart = null
                                dragEnd = null
                            },
                            onDragEnd = {
                                val start = dragStart
                                val end = dragEnd
                                dragStart = null
                                dragEnd = null
                                if (start != null && end != null && size.width > 0 && size.height > 0) {
                                    val w = size.width.toFloat()
                                    val h = size.height.toFloat()
                                    val rawLeft = (min(start.x, end.x) / w).coerceIn(0f, 1f)
                                    val rawRight = (max(start.x, end.x) / w).coerceIn(0f, 1f)
                                    val rawTop = (min(start.y, end.y) / h).coerceIn(0f, 1f)
                                    val rawBottom = (max(start.y, end.y) / h).coerceIn(0f, 1f)
                                    // Ensure horizontal line drags automatically have readable highlighter height
                                    val minHeight = 0.026f
                                    val finalTop: Float
                                    val finalBottom: Float
                                    if (rawBottom - rawTop < minHeight) {
                                        val centerY = (rawTop + rawBottom) / 2f
                                        finalTop = (centerY - minHeight / 2f).coerceIn(0f, 1f - minHeight)
                                        finalBottom = (finalTop + minHeight).coerceIn(0f, 1f)
                                    } else {
                                        finalTop = rawTop
                                        finalBottom = rawBottom
                                    }
                                    if (rawRight - rawLeft >= 0.03f) {
                                        onCreateHighlight(rawLeft, finalTop, rawRight, finalBottom)
                                    }
                                }
                            },
                        )
                    }
                } else {
                    Modifier
                }
            )
            .testTag("pdf_page_item_$pageIndex"),
        contentAlignment = Alignment.Center,
    ) {
        val currentBmp = bitmap
        if (currentBmp == null) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CircularProgressIndicator(modifier = Modifier.size(28.dp), strokeWidth = 2.5.dp)
                Text(
                    text = "Rendering page ${pageIndex + 1}...",
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.Gray,
                )
            }
        } else {
            Image(
                bitmap = currentBmp.asImageBitmap(),
                contentDescription = "$documentTitle Page ${pageIndex + 1} of $totalPages",
                contentScale = ContentScale.FillBounds,
                modifier = Modifier.fillMaxSize(),
            )
        }

        // Subtle warm sepia or night comfort tint overlay
        if (readerTheme == ReaderThemeMode.SEPIA) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x28D4A359)),
            )
        } else if (readerTheme == ReaderThemeMode.NIGHT) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0x330B1020)),
            )
        }

        // Saved student highlights + live drag highlight preview
        if (highlights.isNotEmpty() || (dragStart != null && dragEnd != null)) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val canvasW = size.width
                val canvasH = size.height

                highlights.forEach { hl ->
                    val left = hl.leftFraction * canvasW
                    val top = hl.topFraction * canvasH
                    val rectW = ((hl.rightFraction - hl.leftFraction) * canvasW).coerceAtLeast(8f)
                    val rectH = ((hl.bottomFraction - hl.topFraction) * canvasH).coerceAtLeast(10f)
                    val fillColor = Color(hl.parsedColor.argbHex)
                    val borderColor = Color(hl.parsedColor.dotArgbHex)

                    drawRoundRect(
                        color = fillColor,
                        topLeft = Offset(left, top),
                        size = Size(rectW, rectH),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    if (hl.note.isNotBlank()) {
                        drawRoundRect(
                            color = borderColor.copy(alpha = 0.85f),
                            topLeft = Offset(left, top),
                            size = Size(rectW, rectH),
                            cornerRadius = CornerRadius(6f, 6f),
                            style = Stroke(width = 2.2f),
                        )
                        drawCircle(
                            color = borderColor,
                            radius = 7f,
                            center = Offset(left + rectW - 5f, top + 5f),
                        )
                    }
                }

                val start = dragStart
                val end = dragEnd
                if (start != null && end != null) {
                    val left = min(start.x, end.x).coerceIn(0f, canvasW)
                    val right = max(start.x, end.x).coerceIn(0f, canvasW)
                    val rawTop = min(start.y, end.y).coerceIn(0f, canvasH)
                    val rawBottom = max(start.y, end.y).coerceIn(0f, canvasH)
                    val minH = canvasH * 0.026f
                    val top = if (rawBottom - rawTop < minH) {
                        ((rawTop + rawBottom) / 2f - minH / 2f).coerceIn(0f, (canvasH - minH).coerceAtLeast(0f))
                    } else {
                        rawTop
                    }
                    val height = max(rawBottom - rawTop, minH)

                    drawRoundRect(
                        color = Color(selectedHighlightColor.argbHex),
                        topLeft = Offset(left, top),
                        size = Size((right - left).coerceAtLeast(6f), height),
                        cornerRadius = CornerRadius(6f, 6f),
                    )
                    drawRoundRect(
                        color = Color(selectedHighlightColor.dotArgbHex),
                        topLeft = Offset(left, top),
                        size = Size((right - left).coerceAtLeast(6f), height),
                        cornerRadius = CornerRadius(6f, 6f),
                        style = Stroke(width = 2.5f),
                    )
                }
            }
        }

        // Crisp page number pill in bottom-end corner
        Surface(
            color = Color.Black.copy(alpha = 0.56f),
            shape = CircleShape,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(8.dp),
        ) {
            Text(
                text = "${pageIndex + 1} / $totalPages",
                style = MaterialTheme.typography.labelSmall,
                color = Color.White,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
            )
        }
    }
}

/**
 * Compact student highlighter toolbar strip shown directly under the reader top bar while Highlight Mode is active.
 */
@Composable
fun StudentHighlightToolbarStrip(
    selectedColor: HighlightColor,
    highlightCount: Int,
    onSelectColor: (HighlightColor) -> Unit,
    onOpenAllHighlights: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        color = MaterialTheme.colorScheme.secondaryContainer,
        tonalElevation = 2.dp,
        modifier = modifier
            .fillMaxWidth()
            .testTag("reader_highlight_toolbar"),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    HighlightColor.entries.forEach { color ->
                        val isSelected = color == selectedColor
                        Box(
                            modifier = Modifier
                                .size(34.dp)
                                .clip(CircleShape)
                                .background(Color(color.dotArgbHex))
                                .border(
                                    width = if (isSelected) 3.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.onSecondaryContainer else Color.White.copy(alpha = 0.7f),
                                    shape = CircleShape,
                                )
                                .clickable { onSelectColor(color) }
                                .testTag("highlight_color_${color.name.lowercase()}"),
                            contentAlignment = Alignment.Center,
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = "${color.label} selected",
                                    tint = Color.Black,
                                    modifier = Modifier.size(16.dp),
                                )
                            }
                        }
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Surface(
                        onClick = onOpenAllHighlights,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface,
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("reader_all_highlights_button"),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmarks,
                                contentDescription = "View all highlights",
                                modifier = Modifier.size(15.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                            Text(
                                text = "$highlightCount",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                            )
                        }
                    }

                    Surface(
                        onClick = onDone,
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .heightIn(min = 36.dp)
                            .testTag("reader_highlight_done_button"),
                    ) {
                        Text(
                            text = "Done",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        )
                    }
                }
            }

            Text(
                text = "Drag across page text to highlight • Tap any highlight to add a note • Tap Done to scroll",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.85f),
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Composable
fun HighlightNoteEditorDialog(
    highlight: DocumentHighlightEntry,
    onSave: (note: String, color: HighlightColor) -> Unit,
    onAppendToStudyNotes: (note: String) -> Unit,
    onDelete: () -> Unit,
    onDismiss: () -> Unit,
) {
    var noteDraft by remember(highlight.id) { mutableStateOf(highlight.note) }
    var chosenColor by remember(highlight.id) { mutableStateOf(highlight.parsedColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Highlight • Page ${highlight.pageIndex + 1}") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                if (highlight.excerpt.isNotBlank()) {
                    Surface(
                        color = Color(chosenColor.argbHex),
                        shape = RoundedCornerShape(10.dp),
                    ) {
                        Text(
                            text = highlight.excerpt,
                            style = MaterialTheme.typography.bodySmall,
                            modifier = Modifier.padding(10.dp),
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Color:", style = MaterialTheme.typography.labelMedium)
                    HighlightColor.entries.forEach { color ->
                        val selected = color == chosenColor
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(color.dotArgbHex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { chosenColor = color },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(
                                    imageVector = Icons.Filled.Check,
                                    contentDescription = color.label,
                                    tint = Color.Black,
                                    modifier = Modifier.size(14.dp),
                                )
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = noteDraft,
                    onValueChange = { noteDraft = it.take(1000) },
                    label = { Text("Study Note for this Highlight") },
                    placeholder = { Text("Formula, definition, exam reminder...") },
                    minLines = 3,
                    maxLines = 6,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("highlight_note_input"),
                )
                TextButton(
                    onClick = { onAppendToStudyNotes(noteDraft) },
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.EditNote, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Copy into My Study Notes")
                }
            }
        },
        confirmButton = {
            GradientButton(
                text = "Save",
                onClick = { onSave(noteDraft, chosenColor) },
            )
        },
        dismissButton = {
            Row {
                TextButton(
                    onClick = onDelete,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Remove", color = MaterialTheme.colorScheme.error)
                }
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier.heightIn(min = 48.dp),
                ) {
                    Text("Close")
                }
            }
        },
    )
}

@Composable
fun AllHighlightsListDialog(
    highlights: List<DocumentHighlightEntry>,
    onJumpToPage: (Int) -> Unit,
    onEditHighlight: (DocumentHighlightEntry) -> Unit,
    onDeleteHighlight: (DocumentHighlightEntry) -> Unit,
    onCopyAllToStudyNotes: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("My Highlights (${highlights.size})") },
        text = {
            if (highlights.isEmpty()) {
                Text(
                    text = "No highlights yet. Drag across any page in Highlight Mode to mark key lines and formulas.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 360.dp)
                        .verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    highlights.forEach { hl ->
                        Surface(
                            onClick = { onJumpToPage(hl.pageIndex) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            border = BorderStroke(1.dp, Color(hl.parsedColor.dotArgbHex).copy(alpha = 0.55f)),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(CircleShape)
                                        .background(Color(hl.parsedColor.dotArgbHex)),
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Page ${hl.pageIndex + 1} • ${hl.parsedColor.label}",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                    )
                                    val detail = hl.note.ifBlank { hl.excerpt }.ifBlank { "Tap to jump to highlighted area" }
                                    Text(
                                        text = detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(
                                    onClick = { onEditHighlight(hl) },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.EditNote,
                                        contentDescription = "Edit highlight note",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteHighlight(hl) },
                                    modifier = Modifier.size(40.dp),
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove highlight",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            if (highlights.isNotEmpty()) {
                GradientButton(
                    text = "Copy to Notes",
                    onClick = onCopyAllToStudyNotes,
                )
            } else {
                TextButton(onClick = onDismiss) { Text("OK") }
            }
        },
        dismissButton = {
            if (highlights.isNotEmpty()) {
                TextButton(onClick = onDismiss) { Text("Close") }
            }
        },
    )
}

@Composable
fun QuickHighlightSnippetDialog(
    pageLabel: String,
    initialColor: HighlightColor,
    onSave: (excerpt: String, note: String, color: HighlightColor) -> Unit,
    onDismiss: () -> Unit,
) {
    var excerpt by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var color by remember { mutableStateOf(initialColor) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add Highlight • $pageLabel") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Text("Color:", style = MaterialTheme.typography.labelMedium)
                    HighlightColor.entries.forEach { option ->
                        val selected = option == color
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(Color(option.dotArgbHex))
                                .border(
                                    width = if (selected) 2.5.dp else 1.dp,
                                    color = if (selected) MaterialTheme.colorScheme.onSurface else Color.Transparent,
                                    shape = CircleShape,
                                )
                                .clickable { color = option },
                            contentAlignment = Alignment.Center,
                        ) {
                            if (selected) {
                                Icon(Icons.Filled.Check, contentDescription = option.label, tint = Color.Black, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }
                OutlinedTextField(
                    value = excerpt,
                    onValueChange = { excerpt = it.take(500) },
                    label = { Text("Highlighted Content / Key Point") },
                    placeholder = { Text("Key sentence, formula, or definition...") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
                OutlinedTextField(
                    value = note,
                    onValueChange = { note = it.take(1000) },
                    label = { Text("Your Study Note (Optional)") },
                    minLines = 2,
                    maxLines = 4,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
        confirmButton = {
            GradientButton(
                text = "Save Highlight",
                enabled = excerpt.isNotBlank() || note.isNotBlank(),
                onClick = { onSave(excerpt, note, color) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}

@Composable
fun JumpToPageDialog(
    currentPageOneBased: Int,
    totalPages: Int,
    label: String,
    onJump: (Int) -> Unit,
    onDismiss: () -> Unit,
) {
    var pageInput by remember(currentPageOneBased) { mutableStateOf(currentPageOneBased.toString()) }
    val parsed = pageInput.toIntOrNull()
    val isValid = parsed != null && parsed in 1..totalPages

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Jump to $label") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = "Enter a $label number between 1 and $totalPages.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = pageInput,
                    onValueChange = { raw -> pageInput = raw.filter(Char::isDigit).take(5) },
                    label = { Text("$label Number") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("reader_jump_page_input"),
                )
            }
        },
        confirmButton = {
            GradientButton(
                text = "Go",
                enabled = isValid,
                onClick = {
                    if (parsed != null) {
                        onJump((parsed - 1).coerceIn(0, totalPages - 1))
                    }
                },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        },
    )
}
