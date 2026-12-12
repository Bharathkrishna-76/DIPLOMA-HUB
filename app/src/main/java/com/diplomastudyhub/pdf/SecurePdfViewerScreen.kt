package com.diplomastudyhub.pdf

import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudDownload
import androidx.compose.material.icons.filled.Contrast
import androidx.compose.material.icons.filled.EditNote
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.diplomastudyhub.core.model.DocumentFormat
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.core.ui.GradientButton
import com.diplomastudyhub.data.local.ReaderThemeMode
import com.diplomastudyhub.data.local.StudyCompanionStore
import com.diplomastudyhub.data.remote.BackendNetworkClient
import com.diplomastudyhub.data.repository.ReadingProgressRepository
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import kotlin.math.roundToInt

private sealed interface DocumentLoadState {
    data object Loading : DocumentLoadState
    data class PdfReady(val pageCount: Int, val file: File) : DocumentLoadState
    data class WordReady(val document: ParsedWordDocument) : DocumentLoadState
    data class PowerPointReady(val presentation: ParsedPresentation) : DocumentLoadState
    data class NotebookReady(val notebook: ParsedNotebook) : DocumentLoadState
    data class Error(val message: String) : DocumentLoadState
}

/**
 * Unified secure in-app multi-format document reader supporting PDF (.pdf), Word (.docx),
 * PowerPoint (.pptx), and Jupyter Notebook (.ipynb).
 *
 * Security guarantees:
 * - Strictly view/read-only inside the app (no public Downloads export, no external share intent).
 * - Optional "Save Offline (In-App)" copies the document strictly into app-private filesDir/secure_offline_vault/
 *   so it stays invisible to other apps and can only be read inside this viewer.
 * - Uniform Zoom Out / Zoom % / Fit Reset / Zoom In across all 4 formats, Reader Comfort Themes
 *   (Day / Sepia / Night), auto-resume page progress, and personal in-app study notes.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurePdfViewerScreen(
    materialId: String,
    documentTitle: String,
    backendClient: BackendNetworkClient,
    onBack: () -> Unit,
    fileNameHint: String = "",
    mimeTypeHint: String = "",
    studyCompanionStore: StudyCompanionStore? = null,
    studentUserId: String? = null,
    readingProgressRepository: ReadingProgressRepository? = null,
    subjectName: String = "",
    branchName: String = "",
    semester: Int = 1,
    category: String = "",
    onDocumentOpened: ((String) -> Unit)? = null,
    onReadingMinuteElapsed: ((Long) -> Unit)? = null,
) {
    BackHandler(onBack = onBack)

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }
    val activeStudentUid = studentUserId?.trim()?.takeIf { it.isNotBlank() }

    val persistedTheme by (studyCompanionStore?.readerThemeFlow
        ?: kotlinx.coroutines.flow.flowOf(ReaderThemeMode.DAY))
        .collectAsStateWithLifecycle(initialValue = ReaderThemeMode.DAY)
    var localReaderTheme by remember { mutableStateOf(ReaderThemeMode.DAY) }
    val activeReaderTheme = if (studyCompanionStore != null) persistedTheme else localReaderTheme

    val offlineEntries by remember(activeStudentUid, studyCompanionStore) {
        if (activeStudentUid != null && studyCompanionStore != null) {
            studyCompanionStore.offlineEntriesFlow(activeStudentUid)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val isSavedOffline = remember(offlineEntries, materialId) {
        offlineEntries.any { it.materialId == materialId }
    }

    val allNotes by remember(activeStudentUid, studyCompanionStore) {
        if (activeStudentUid != null && studyCompanionStore != null) {
            studyCompanionStore.documentNotesFlow(activeStudentUid)
        } else {
            kotlinx.coroutines.flow.flowOf(emptyList())
        }
    }.collectAsStateWithLifecycle(initialValue = emptyList())
    val existingNote = remember(allNotes, materialId) {
        allNotes.firstOrNull { it.materialId == materialId }
    }

    var loadState by remember { mutableStateOf<DocumentLoadState>(DocumentLoadState.Loading) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var currentPageIndex by remember { mutableIntStateOf(0) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var activeFileRef by remember { mutableStateOf<File?>(null) }
    var activeFileIsTempCache by remember { mutableStateOf(false) }
    var activeResolvedFileName by remember { mutableStateOf(fileNameHint) }
    var activeResolvedMimeType by remember { mutableStateOf(mimeTypeHint) }
    var searchVisible by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }
    var showNotesDialog by remember { mutableStateOf(false) }

    // Uniform zoom bounds across ALL 4 document formats (75% .. 300%)
    val minZoom = 0.75f
    val maxZoom = 3.0f
    val zoomStep = 0.25f

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(minZoom, maxZoom)
        scale = nextScale
        offset = if (nextScale > 1f) offset + panChange else Offset.Zero
    }

    LaunchedEffect(materialId, retryNonce, activeStudentUid) {
        loadState = DocumentLoadState.Loading
        renderedBitmap = null
        scale = 1f
        offset = Offset.Zero
        searchQuery = ""
        searchVisible = false

        // Strictly Student-only auto-resume (isolated per student UID).
        // Staff and Super Admin ALWAYS open at Page 1 (index 0) and never read or sync progress.
        val savedPage = if (activeStudentUid != null) {
            val localEntry = runCatching {
                studyCompanionStore?.readingProgressListFlow(activeStudentUid)?.first()
                    ?.firstOrNull { it.materialId == materialId }
            }.getOrNull()
            val remoteEntry = runCatching {
                readingProgressRepository?.getStudentReadingProgress(activeStudentUid, materialId)?.getOrNull()
            }.getOrNull()
            val bestEntry = when {
                remoteEntry != null && localEntry != null ->
                    if (remoteEntry.updatedAtMs >= localEntry.updatedAtMs) remoteEntry else localEntry
                remoteEntry != null -> remoteEntry
                else -> localEntry
            }
            bestEntry?.currentPage ?: 0
        } else {
            0
        }
        currentPageIndex = savedPage.coerceAtLeast(0)

        // Offline-first strictly for the active Student's own private offline vault
        val offlineFile = activeStudentUid?.let { uid -> studyCompanionStore?.getOfflineFile(uid, materialId) }
        val offlineMeta = if (activeStudentUid != null) {
            runCatching {
                studyCompanionStore?.offlineEntriesFlow(activeStudentUid)?.first()
                    ?.firstOrNull { it.materialId == materialId }
            }.getOrNull()
        } else {
            null
        }

        val sourceFile: File?
        val format: DocumentFormat
        if (offlineFile != null) {
            sourceFile = offlineFile
            activeFileRef = offlineFile
            activeFileIsTempCache = false
            activeResolvedFileName = offlineMeta?.fileName?.ifBlank { fileNameHint } ?: fileNameHint
            activeResolvedMimeType = offlineMeta?.mimeType?.ifBlank { mimeTypeHint } ?: mimeTypeHint
            format = DocumentFormat.detectOrDefault(activeResolvedFileName, activeResolvedMimeType)
        } else {
            val result = backendClient.streamDocumentToPrivateCache(
                materialId = materialId,
                fileNameHint = fileNameHint,
                mimeTypeHint = mimeTypeHint,
            )
            val streamed = result.getOrElse { err ->
                loadState = DocumentLoadState.Error(
                    err.message
                        ?: "Unable to open document right now. Please check your internet connection and tap Retry."
                )
                return@LaunchedEffect
            }
            sourceFile = streamed.file
            activeFileRef = streamed.file
            activeFileIsTempCache = true
            activeResolvedFileName = streamed.fileName.ifBlank { fileNameHint }
            activeResolvedMimeType = streamed.mimeType.ifBlank { mimeTypeHint }
            format = streamed.format
        }

        if (sourceFile == null) {
            loadState = DocumentLoadState.Error("Document could not be loaded.")
            return@LaunchedEffect
        }

        val parsedState = withContext(Dispatchers.IO) {
            when (format) {
                DocumentFormat.PDF -> {
                    val pageCount = runCatching {
                        ParcelFileDescriptor.open(sourceFile, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                            PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                        }
                    }.getOrDefault(0)
                    if (pageCount > 0) {
                        DocumentLoadState.PdfReady(pageCount = pageCount, file = sourceFile)
                    } else {
                        DocumentLoadState.Error("The document could not be rendered as a valid PDF.")
                    }
                }

                DocumentFormat.WORD -> {
                    runCatching { DocumentContentParsers.parseDocxFile(sourceFile) }
                        .fold(
                            onSuccess = { DocumentLoadState.WordReady(it) },
                            onFailure = { err ->
                                DocumentLoadState.Error("Unable to open Word (.docx) document: ${err.message ?: "invalid format"}")
                            },
                        )
                }

                DocumentFormat.POWERPOINT -> {
                    runCatching { DocumentContentParsers.parsePptxFile(sourceFile) }
                        .fold(
                            onSuccess = { DocumentLoadState.PowerPointReady(it) },
                            onFailure = { err ->
                                DocumentLoadState.Error("Unable to open PowerPoint (.pptx) deck: ${err.message ?: "invalid format"}")
                            },
                        )
                }

                DocumentFormat.NOTEBOOK -> {
                    runCatching { DocumentContentParsers.parseNotebookFile(sourceFile) }
                        .fold(
                            onSuccess = { DocumentLoadState.NotebookReady(it) },
                            onFailure = { err ->
                                DocumentLoadState.Error("Unable to open Jupyter Notebook (.ipynb): ${err.message ?: "invalid JSON"}")
                            },
                        )
                }
            }
        }
        loadState = parsedState

        // Clamp resumed page index within actual document bounds & record study streak
        val total = when (parsedState) {
            is DocumentLoadState.PdfReady -> parsedState.pageCount
            is DocumentLoadState.PowerPointReady -> parsedState.presentation.slides.size
            else -> 1
        }
        if (currentPageIndex >= total) {
            currentPageIndex = 0
        }
        if (activeStudentUid != null && parsedState !is DocumentLoadState.Error && parsedState !is DocumentLoadState.Loading) {
            studyCompanionStore?.recordDocumentOpened(activeStudentUid)
            onDocumentOpened?.invoke(documentTitle)
            val safePage = currentPageIndex.coerceIn(0, (total - 1).coerceAtLeast(0))
            studyCompanionStore?.saveReadingProgress(
                userId = activeStudentUid,
                materialId = materialId,
                title = documentTitle,
                fileName = activeResolvedFileName,
                mimeType = activeResolvedMimeType,
                currentPage = safePage,
                totalPages = total,
            )
            readingProgressRepository?.saveStudentReadingProgress(
                userId = activeStudentUid,
                materialId = materialId,
                title = documentTitle,
                fileName = activeResolvedFileName,
                mimeType = activeResolvedMimeType,
                currentPage = safePage,
                totalPages = total,
            )
        }
    }

    // Persist & cloud-sync reading progress strictly for Students whenever page/slide changes
    LaunchedEffect(loadState, currentPageIndex, activeStudentUid) {
        val studentUid = activeStudentUid ?: return@LaunchedEffect
        val total = when (val s = loadState) {
            is DocumentLoadState.PdfReady -> s.pageCount
            is DocumentLoadState.PowerPointReady -> s.presentation.slides.size
            else -> 0
        }
        if (total > 0) {
            val safePage = currentPageIndex.coerceIn(0, total - 1)
            studyCompanionStore?.saveReadingProgress(
                userId = studentUid,
                materialId = materialId,
                title = documentTitle,
                fileName = activeResolvedFileName,
                mimeType = activeResolvedMimeType,
                currentPage = safePage,
                totalPages = total,
            )
            kotlinx.coroutines.delay(250L)
            readingProgressRepository?.saveStudentReadingProgress(
                userId = studentUid,
                materialId = materialId,
                title = documentTitle,
                fileName = activeResolvedFileName,
                mimeType = activeResolvedMimeType,
                currentPage = safePage,
                totalPages = total,
            )
        }
    }

    // Render active PDF page cleanly on Dispatchers.IO
    LaunchedEffect(loadState, currentPageIndex) {
        val ready = loadState as? DocumentLoadState.PdfReady ?: return@LaunchedEffect
        val bitmap = withContext(Dispatchers.IO) {
            runCatching {
                ParcelFileDescriptor.open(ready.file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                    PdfRenderer(pfd).use { renderer ->
                        renderer.openPage(currentPageIndex.coerceIn(0, renderer.pageCount - 1)).use { page ->
                            val targetWidth = 1440
                            val targetHeight = ((page.height.toFloat() / page.width.coerceAtLeast(1)) * targetWidth).toInt().coerceAtLeast(1)
                            val bmp = Bitmap.createBitmap(targetWidth, targetHeight, Bitmap.Config.ARGB_8888)
                            bmp.eraseColor(AndroidColor.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            bmp
                        }
                    }
                }
            }.getOrNull()
        }
        renderedBitmap = bitmap
    }

    val supportsTextSearch = loadState is DocumentLoadState.WordReady || loadState is DocumentLoadState.NotebookReady
    val isDocumentLoaded = loadState !is DocumentLoadState.Loading && loadState !is DocumentLoadState.Error

    // Track real reading duration while a document is actively open in the reader
    var reportedReadingMinutes by remember(materialId) { mutableIntStateOf(0) }
    var readerLoadedAtMs by remember(materialId) { mutableStateOf(0L) }
    LaunchedEffect(materialId, isDocumentLoaded) {
        if (!isDocumentLoaded || onReadingMinuteElapsed == null) return@LaunchedEffect
        if (readerLoadedAtMs == 0L) {
            readerLoadedAtMs = System.currentTimeMillis()
        }
        while (true) {
            kotlinx.coroutines.delay(60_000L)
            reportedReadingMinutes += 1
            onReadingMinuteElapsed(1L)
        }
    }

    // Wipe temporary streamed cache file immediately on exit (never delete app-private offline vault file)
    DisposableEffect(materialId) {
        onDispose {
            if (activeFileIsTempCache) {
                activeFileRef?.delete()
            }
            if (onReadingMinuteElapsed != null && readerLoadedAtMs > 0L && reportedReadingMinutes == 0) {
                val elapsedSec = (System.currentTimeMillis() - readerLoadedAtMs) / 1000L
                if (elapsedSec >= 15L) {
                    onReadingMinuteElapsed(1L)
                }
            }
        }
    }
    val totalPagesOrSlides = when (val s = loadState) {
        is DocumentLoadState.PdfReady -> s.pageCount
        is DocumentLoadState.PowerPointReady -> s.presentation.slides.size
        else -> 0
    }
    val pagerLabel = when (loadState) {
        is DocumentLoadState.PowerPointReady -> "Slide"
        else -> "Page"
    }
    val currentPageLabel = when (val s = loadState) {
        is DocumentLoadState.PdfReady -> "Page ${currentPageIndex + 1} of ${s.pageCount}"
        is DocumentLoadState.PowerPointReady -> "Slide ${currentPageIndex + 1} of ${s.presentation.slides.size}"
        is DocumentLoadState.WordReady -> "Word Document"
        is DocumentLoadState.NotebookReady -> "Jupyter Notebook"
        else -> ""
    }

    val topSubtitle = when (val s = loadState) {
        is DocumentLoadState.PdfReady -> "PDF • Page ${currentPageIndex + 1}/${s.pageCount}" + if (isSavedOffline) " • Offline" else ""
        is DocumentLoadState.WordReady -> "WORD • ${s.document.wordCount} words" + if (isSavedOffline) " • Offline" else ""
        is DocumentLoadState.PowerPointReady -> "PPTX • Slide ${currentPageIndex + 1}/${s.presentation.slides.size}" + if (isSavedOffline) " • Offline" else ""
        is DocumentLoadState.NotebookReady -> "IPYNB • ${s.notebook.cells.size} cells" + if (isSavedOffline) " • Offline" else ""
        else -> null
    }

    val canvasBackground = when (activeReaderTheme) {
        ReaderThemeMode.DAY -> MaterialTheme.colorScheme.surfaceContainer
        ReaderThemeMode.SEPIA -> Color(0xFFEDE0C8)
        ReaderThemeMode.NIGHT -> Color(0xFF0D111A)
    }

    val zoomPercent = (scale * 100f).roundToInt()

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
        snackbarHost = { SnackbarHost(snackbarHostState) },
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = documentTitle,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            style = MaterialTheme.typography.titleMedium,
                        )
                        if (topSubtitle != null) {
                            Text(
                                text = topSubtitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("pdf_back_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.cd_back),
                        )
                    }
                },
                actions = {
                    if (supportsTextSearch) {
                        IconButton(
                            onClick = {
                                searchVisible = !searchVisible
                                if (!searchVisible) searchQuery = ""
                            },
                            modifier = Modifier.testTag("doc_search_toggle"),
                        ) {
                            Icon(
                                imageVector = if (searchVisible) Icons.Filled.Close else Icons.Filled.Search,
                                contentDescription = stringResource(R.string.cd_search),
                            )
                        }
                    }
                    // Reader Comfort Theme Cycle: Day -> Sepia -> Night
                    IconButton(
                        onClick = {
                            val next = when (activeReaderTheme) {
                                ReaderThemeMode.DAY -> ReaderThemeMode.SEPIA
                                ReaderThemeMode.SEPIA -> ReaderThemeMode.NIGHT
                                ReaderThemeMode.NIGHT -> ReaderThemeMode.DAY
                            }
                            localReaderTheme = next
                            scope.launch {
                                studyCompanionStore?.setReaderTheme(next)
                                snackbarHostState.showSnackbar("Reader theme: ${next.label}")
                            }
                        },
                        modifier = Modifier.testTag("reader_theme_toggle"),
                    ) {
                        Icon(Icons.Filled.Contrast, contentDescription = "Switch reader theme (${activeReaderTheme.label})")
                    }
                    // In-App Personal Study Notes (Strictly Student-only & per-student isolated)
                    if (activeStudentUid != null && studyCompanionStore != null && isDocumentLoaded) {
                        IconButton(
                            onClick = { showNotesDialog = true },
                            modifier = Modifier.testTag("reader_notes_button"),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.EditNote,
                                contentDescription = "Study notes",
                                tint = if (existingNote != null) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                    // Strictly App-Private Offline Reading Locker Toggle (Student-only, per-student isolated)
                    if (activeStudentUid != null && studyCompanionStore != null && isDocumentLoaded) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    if (isSavedOffline) {
                                        studyCompanionStore.removeFromOfflineLocker(activeStudentUid, materialId)
                                        snackbarHostState.showSnackbar("Removed from in-app Offline Locker")
                                    } else {
                                        val src = activeFileRef
                                        if (src != null) {
                                            studyCompanionStore.saveToOfflineLocker(
                                                userId = activeStudentUid,
                                                materialId = materialId,
                                                title = documentTitle,
                                                fileName = activeResolvedFileName,
                                                mimeType = activeResolvedMimeType,
                                                sourceFile = src,
                                                subjectName = subjectName,
                                                branchName = branchName,
                                                semester = semester,
                                                category = category,
                                            ).onSuccess {
                                                snackbarHostState.showSnackbar("Saved to in-app Offline Locker (read-only)")
                                            }.onFailure { err ->
                                                snackbarHostState.showSnackbar(err.message ?: "Unable to save offline.")
                                            }
                                        }
                                    }
                                }
                            },
                            modifier = Modifier.testTag("reader_offline_locker_toggle"),
                        ) {
                            Icon(
                                imageVector = if (isSavedOffline) Icons.Filled.CloudDone else Icons.Filled.CloudDownload,
                                contentDescription = if (isSavedOffline) "Saved in Offline Locker" else "Save for in-app offline reading",
                                tint = if (isSavedOffline) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                        }
                    }
                },
            )
        },
        bottomBar = {
            if (isDocumentLoaded) {
                Surface(
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .windowInsetsPadding(
                            WindowInsets.navigationBars.union(
                                WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                            )
                        ),
                ) {
                    Box(
                        modifier = Modifier.fillMaxWidth(),
                        contentAlignment = Alignment.Center,
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .widthIn(max = 640.dp)
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            // Uniform Zoom Controls for ALL 4 Formats (PDF, Word, PPTX, Notebook)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp),
                            ) {
                                IconButton(
                                    onClick = {
                                        scale = (scale - zoomStep).coerceAtLeast(minZoom)
                                        if (scale <= 1f) offset = Offset.Zero
                                    },
                                    enabled = scale > minZoom + 0.01f,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("pdf_zoom_out"),
                                ) {
                                    Icon(Icons.Filled.ZoomOut, contentDescription = stringResource(R.string.cd_zoom_out))
                                }
                                Surface(
                                    onClick = { scale = 1f; offset = Offset.Zero },
                                    color = MaterialTheme.colorScheme.surfaceContainerHighest,
                                    shape = RoundedCornerShape(50),
                                    modifier = Modifier.testTag("pdf_fit_width"),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        Icon(
                                            Icons.Filled.FitScreen,
                                            contentDescription = stringResource(R.string.cd_fit_width),
                                            modifier = Modifier.size(14.dp),
                                        )
                                        Text(
                                            text = "$zoomPercent%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { scale = (scale + zoomStep).coerceAtMost(maxZoom) },
                                    enabled = scale < maxZoom - 0.01f,
                                    modifier = Modifier
                                        .size(48.dp)
                                        .testTag("pdf_zoom_in"),
                                ) {
                                    Icon(Icons.Filled.ZoomIn, contentDescription = stringResource(R.string.cd_zoom_in))
                                }
                            }

                            // Page / Slide Navigation when applicable
                            if (totalPagesOrSlides > 0) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                                ) {
                                    IconButton(
                                        onClick = {
                                            if (currentPageIndex > 0) {
                                                currentPageIndex--
                                                offset = Offset.Zero
                                            }
                                        },
                                        enabled = currentPageIndex > 0,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("pdf_prev_page"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.NavigateBefore, contentDescription = stringResource(R.string.cd_prev_page))
                                    }
                                    Surface(
                                        color = MaterialTheme.colorScheme.secondaryContainer,
                                        shape = RoundedCornerShape(50),
                                    ) {
                                        Text(
                                            text = "${currentPageIndex + 1}/$totalPagesOrSlides",
                                            style = MaterialTheme.typography.labelMedium,
                                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                                            maxLines = 1,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                        )
                                    }
                                    IconButton(
                                        onClick = {
                                            if (currentPageIndex < totalPagesOrSlides - 1) {
                                                currentPageIndex++
                                                offset = Offset.Zero
                                            }
                                        },
                                        enabled = currentPageIndex < totalPagesOrSlides - 1,
                                        modifier = Modifier
                                            .size(48.dp)
                                            .testTag("pdf_next_page"),
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = stringResource(R.string.cd_next_page))
                                    }
                                }
                            } else {
                                Surface(
                                    color = MaterialTheme.colorScheme.secondaryContainer,
                                    shape = RoundedCornerShape(50),
                                ) {
                                    Text(
                                        text = "${activeReaderTheme.label} • View Only",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(canvasBackground),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 7.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(15.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                    Text(
                        text = "Protected In-App Reader • View & Read Only (Sharing & external export disabled)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }

            if (supportsTextSearch && searchVisible) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    placeholder = { Text("Find inside document...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 8.dp)
                        .testTag("doc_search_input"),
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when (val state = loadState) {
                    is DocumentLoadState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Opening secure in-app reader...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is DocumentLoadState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ErrorRetryCard(
                                message = state.message,
                                onRetry = { retryNonce++ },
                                modifier = Modifier.widthIn(max = 520.dp),
                            )
                        }
                    }

                    is DocumentLoadState.PdfReady -> {
                        val bmp = renderedBitmap
                        if (bmp == null) {
                            CircularProgressIndicator()
                        } else {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center,
                            ) {
                                Image(
                                    bitmap = bmp.asImageBitmap(),
                                    contentDescription = "$documentTitle $pagerLabel ${currentPageIndex + 1}",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(12.dp)
                                        .graphicsLayer(
                                            scaleX = scale,
                                            scaleY = scale,
                                            translationX = offset.x,
                                            translationY = offset.y,
                                        )
                                        .transformable(state = transformState),
                                )
                                // Subtle warm sepia or night comfort overlay tint for PDF pages
                                if (activeReaderTheme == ReaderThemeMode.SEPIA) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x28D4A359)),
                                    )
                                } else if (activeReaderTheme == ReaderThemeMode.NIGHT) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .background(Color(0x330B1020)),
                                    )
                                }
                            }
                        }
                    }

                    is DocumentLoadState.WordReady -> {
                        WordDocumentReader(
                            document = state.document,
                            fontScale = scale.coerceIn(0.75f, 2.2f),
                            searchQuery = searchQuery,
                            readerTheme = activeReaderTheme,
                        )
                    }

                    is DocumentLoadState.PowerPointReady -> {
                        PowerPointSlideReader(
                            presentation = state.presentation,
                            currentSlideIndex = currentPageIndex,
                            onSlideSelect = { next ->
                                currentPageIndex = next
                                offset = Offset.Zero
                            },
                            fontScale = scale.coerceIn(0.75f, 2.2f),
                            readerTheme = activeReaderTheme,
                        )
                    }

                    is DocumentLoadState.NotebookReady -> {
                        NotebookDocumentReader(
                            notebook = state.notebook,
                            fontScale = scale.coerceIn(0.75f, 2.2f),
                            searchQuery = searchQuery,
                            readerTheme = activeReaderTheme,
                        )
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }

    if (showNotesDialog && activeStudentUid != null && studyCompanionStore != null) {
        var noteDraft by remember(materialId, existingNote?.noteText) {
            mutableStateOf(existingNote?.noteText.orEmpty())
        }
        AlertDialog(
            onDismissRequest = { showNotesDialog = false },
            title = { Text("My Study Notes") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "$documentTitle • $currentPageLabel",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it.take(4000) },
                        label = { Text("Personal Revision Notes (Private In-App)") },
                        placeholder = { Text("Key formulas, definitions, exam tips...") },
                        minLines = 4,
                        maxLines = 8,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("reader_note_input"),
                    )
                }
            },
            confirmButton = {
                GradientButton(
                    text = "Save Note",
                    onClick = {
                        scope.launch {
                            studyCompanionStore.saveDocumentNote(
                                userId = activeStudentUid,
                                materialId = materialId,
                                materialTitle = documentTitle,
                                pageLabel = currentPageLabel,
                                noteText = noteDraft,
                            )
                            showNotesDialog = false
                            snackbarHostState.showSnackbar(
                                if (noteDraft.isBlank()) "Note cleared" else "Study note saved privately"
                            )
                        }
                    },
                )
            },
            dismissButton = {
                Row {
                    if (existingNote != null) {
                        TextButton(
                            onClick = {
                                scope.launch {
                                    studyCompanionStore.deleteDocumentNote(activeStudentUid, materialId)
                                    showNotesDialog = false
                                    snackbarHostState.showSnackbar("Study note deleted")
                                }
                            },
                            modifier = Modifier.heightIn(min = 48.dp),
                        ) { Text("Delete", color = MaterialTheme.colorScheme.error) }
                    }
                    TextButton(
                        onClick = { showNotesDialog = false },
                        modifier = Modifier.heightIn(min = 48.dp),
                    ) { Text("Close") }
                }
            },
        )
    }
}
