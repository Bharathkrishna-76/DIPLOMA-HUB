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
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.NavigateBefore
import androidx.compose.material.icons.automirrored.filled.NavigateNext
import androidx.compose.material.icons.filled.FitScreen
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.ZoomIn
import androidx.compose.material.icons.filled.ZoomOut
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.diplomastudyhub.core.ui.ErrorRetryCard
import com.diplomastudyhub.data.remote.BackendNetworkClient
import com.example.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private sealed interface PdfLoadState {
    data object Loading : PdfLoadState
    data class Ready(val pageCount: Int, val file: File) : PdfLoadState
    data class Error(val message: String) : PdfLoadState
}

/**
 * Secure in-app PDF reader using Android's native PdfRenderer.
 * - Streams PDF bytes exclusively from the authenticated Cloud Run backend into app-private cacheDir.
 * - Exposes NO download button in the Student UI and never copies documents to shared storage.
 * - Cleans up private session files immediately on exit.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SecurePdfViewerScreen(
    materialId: String,
    documentTitle: String,
    backendClient: BackendNetworkClient,
    onBack: () -> Unit,
) {
    BackHandler(onBack = onBack)

    var loadState by remember { mutableStateOf<PdfLoadState>(PdfLoadState.Loading) }
    var retryNonce by remember { mutableIntStateOf(0) }
    var currentPageIndex by remember { mutableIntStateOf(0) }
    var renderedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }
    var cachedFileRef by remember { mutableStateOf<File?>(null) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 3.5f)
        scale = nextScale
        offset = if (nextScale > 1f) offset + panChange else Offset.Zero
    }

    LaunchedEffect(materialId, retryNonce) {
        loadState = PdfLoadState.Loading
        renderedBitmap = null
        currentPageIndex = 0
        scale = 1f
        offset = Offset.Zero

        val result = backendClient.streamPdfToPrivateCache(materialId)
        result.onSuccess { file ->
            cachedFileRef = file
            val pageCount = withContext(Dispatchers.IO) {
                runCatching {
                    ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY).use { pfd ->
                        PdfRenderer(pfd).use { renderer -> renderer.pageCount }
                    }
                }.getOrDefault(0)
            }
            if (pageCount > 0) {
                loadState = PdfLoadState.Ready(pageCount = pageCount, file = file)
            } else {
                loadState = PdfLoadState.Error("The streamed file could not be rendered as a valid PDF.")
            }
        }.onFailure { err ->
            loadState = PdfLoadState.Error(
                err.message
                    ?: "Unable to stream PDF from the secure backend. Verify your backend Cloud Run URL in Admin Settings."
            )
        }
    }

    // Render active page cleanly on Dispatchers.IO
    LaunchedEffect(loadState, currentPageIndex) {
        val ready = loadState as? PdfLoadState.Ready ?: return@LaunchedEffect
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

    // Wipe temporary private cache PDF on exit (no persistent local copies)
    DisposableEffect(materialId) {
        onDispose {
            cachedFileRef?.delete()
        }
    }

    Scaffold(
        contentWindowInsets = WindowInsets.safeDrawing,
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
                        val ready = loadState as? PdfLoadState.Ready
                        if (ready != null) {
                            Text(
                                text = "Page ${currentPageIndex + 1} of ${ready.pageCount} • Online Reader",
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
                    IconButton(
                        onClick = { scale = (scale - 0.35f).coerceAtLeast(1f); if (scale == 1f) offset = Offset.Zero },
                        modifier = Modifier.testTag("pdf_zoom_out"),
                    ) {
                        Icon(Icons.Filled.ZoomOut, contentDescription = stringResource(R.string.cd_zoom_out))
                    }
                    IconButton(
                        onClick = { scale = 1f; offset = Offset.Zero },
                        modifier = Modifier.testTag("pdf_fit_width"),
                    ) {
                        Icon(Icons.Filled.FitScreen, contentDescription = stringResource(R.string.cd_fit_width))
                    }
                    IconButton(
                        onClick = { scale = (scale + 0.35f).coerceAtMost(3.5f) },
                        modifier = Modifier.testTag("pdf_zoom_in"),
                    ) {
                        Icon(Icons.Filled.ZoomIn, contentDescription = stringResource(R.string.cd_zoom_in))
                    }
                },
            )
        },
        bottomBar = {
            val ready = loadState as? PdfLoadState.Ready
            if (ready != null) {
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
                                .widthIn(max = 600.dp)
                                .padding(horizontal = 16.dp, vertical = 8.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            IconButton(
                                onClick = {
                                    if (currentPageIndex > 0) {
                                        currentPageIndex--
                                        scale = 1f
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
                                    text = "Page ${currentPageIndex + 1} / ${ready.pageCount}",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                                )
                            }

                            IconButton(
                                onClick = {
                                    if (currentPageIndex < ready.pageCount - 1) {
                                        currentPageIndex++
                                        scale = 1f
                                        offset = Offset.Zero
                                    }
                                },
                                enabled = currentPageIndex < ready.pageCount - 1,
                                modifier = Modifier
                                    .size(48.dp)
                                    .testTag("pdf_next_page"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.NavigateNext, contentDescription = stringResource(R.string.cd_next_page))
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
                .background(MaterialTheme.colorScheme.surfaceContainer),
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(R.string.notice_screen_capture),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth(),
                contentAlignment = Alignment.Center,
            ) {
                when (loadState) {
                    is PdfLoadState.Loading -> {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(12.dp),
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Streaming verified PDF session...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }

                    is PdfLoadState.Error -> {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .verticalScroll(rememberScrollState())
                                .padding(20.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            ErrorRetryCard(
                                message = (loadState as PdfLoadState.Error).message,
                                onRetry = { retryNonce++ },
                                modifier = Modifier.widthIn(max = 520.dp),
                            )
                        }
                    }

                    is PdfLoadState.Ready -> {
                        val bmp = renderedBitmap
                        if (bmp == null) {
                            CircularProgressIndicator()
                        } else {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "$documentTitle page ${currentPageIndex + 1}",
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
                        }
                    }
                }
            }
            Spacer(Modifier.height(4.dp))
        }
    }
}
