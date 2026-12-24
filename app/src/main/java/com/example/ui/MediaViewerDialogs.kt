package com.example.ui

import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.graphics.Bitmap
import android.graphics.SurfaceTexture
import android.graphics.pdf.PdfRenderer
import android.media.MediaPlayer
import android.os.ParcelFileDescriptor
import android.view.Surface
import android.view.TextureView
import android.view.WindowManager
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.compose.ui.window.DialogWindowProvider
import com.example.media.ChatgramMediaHelper
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

private tailrec fun Context.findHostActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findHostActivity()
    else -> null
}

@Composable
fun ProtectScreenCaptureEffect(enabled: Boolean = true) {
    val view = LocalView.current
    val context = LocalContext.current
    DisposableEffect(enabled, view, context) {
        if (!enabled) return@DisposableEffect onDispose {}
        val dialogWindow = (view.parent as? DialogWindowProvider)?.window
        val activityWindow = context.findHostActivity()?.window
        dialogWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        activityWindow?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose {
            dialogWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
            activityWindow?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        }
    }
}

@Composable
fun FullScreenImageDialog(
    base64: String = "",
    imageFile: File? = null,
    subtitle: String = "",
    protectScreenshot: Boolean = false,
    onSaveToDownloads: (() -> Unit)? = null,
    onOpenExternal: (() -> Unit)? = null,
    onDismiss: () -> Unit
) {
    val bitmap = remember(base64, imageFile?.absolutePath) {
        when {
            imageFile != null -> ChatgramMediaHelper.decodeFileToImageBitmap(imageFile)
            base64.isNotBlank() -> ChatgramMediaHelper.decodeBase64ToImageBitmap(base64)
            else -> null
        }
    }
    if (bitmap == null) {
        if (onOpenExternal != null) {
            onOpenExternal()
        }
        onDismiss()
        return
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        ProtectScreenCaptureEffect(enabled = protectScreenshot)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = onDismiss
                ),
            contentAlignment = Alignment.Center
        ) {
            Image(
                bitmap = bitmap,
                contentDescription = "Full screen image",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 12.dp, vertical = 72.dp)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.6f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = subtitle.ifBlank { imageFile?.name.orEmpty() },
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                )
                if (!protectScreenshot && onSaveToDownloads != null) {
                    IconButton(onClick = onSaveToDownloads) {
                        Icon(Icons.Filled.Download, contentDescription = "Save image", tint = Color.White)
                    }
                }
                if (!protectScreenshot && onOpenExternal != null) {
                    IconButton(onClick = onOpenExternal) {
                        Icon(
                            Icons.AutoMirrored.Filled.OpenInNew,
                            contentDescription = "Open in external viewer",
                            tint = Color.White
                        )
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Filled.Close, contentDescription = "Close photo", tint = Color.White)
                }
            }
            if (protectScreenshot) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = Color.White.copy(alpha = 0.14f),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .navigationBarsPadding()
                        .padding(bottom = 22.dp)
                        .testTag("screenshot_protected_badge")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = Color.White,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Screenshots blocked to protect privacy",
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun FullScreenVideoDialog(
    videoFile: File,
    title: String = "Video",
    onSaveToDownloads: (() -> Unit)? = null,
    onOpenExternal: () -> Unit,
    onDismiss: () -> Unit
) {
    var mediaPlayer by remember(videoFile.absolutePath) { mutableStateOf<MediaPlayer?>(null) }
    var isPrepared by remember(videoFile.absolutePath) { mutableStateOf(false) }
    var isPlaying by remember(videoFile.absolutePath) { mutableStateOf(false) }
    var hasError by remember(videoFile.absolutePath) { mutableStateOf(false) }
    var videoWidth by remember(videoFile.absolutePath) { mutableIntStateOf(16) }
    var videoHeight by remember(videoFile.absolutePath) { mutableIntStateOf(9) }
    var durationMs by remember(videoFile.absolutePath) { mutableLongStateOf(0L) }
    var positionMs by remember(videoFile.absolutePath) { mutableLongStateOf(0L) }
    var isSeeking by remember { mutableStateOf(false) }
    var seekFraction by remember { mutableFloatStateOf(0f) }

    DisposableEffect(videoFile.absolutePath) {
        onDispose {
            runCatching {
                mediaPlayer?.apply {
                    if (isPlaying) stop()
                    release()
                }
            }
            mediaPlayer = null
        }
    }

    LaunchedEffect(isPlaying, isPrepared, isSeeking) {
        while (isPlaying && isPrepared) {
            val mp = mediaPlayer
            if (mp != null && !isSeeking) {
                runCatching {
                    positionMs = mp.currentPosition.toLong().coerceAtLeast(0L)
                }
            }
            delay(250L)
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black),
            contentAlignment = Alignment.Center
        ) {
            if (!videoFile.exists() || videoFile.length() <= 0L || hasError) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 4.dp,
                    modifier = Modifier
                        .padding(24.dp)
                        .widthIn(max = 420.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Text(
                            text = "Cannot play inline",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "This video format may need your phone's external player or saving to Downloads.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            if (onSaveToDownloads != null) {
                                OutlinedButton(
                                    onClick = onSaveToDownloads,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Save")
                                }
                            }
                            Button(
                                onClick = onOpenExternal,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Open With")
                            }
                        }
                    }
                }
            } else {
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp, bottom = 92.dp)
                        .clickable(
                            interactionSource = remember { MutableInteractionSource() },
                            indication = null
                        ) {
                            val mp = mediaPlayer ?: return@clickable
                            if (!isPrepared) return@clickable
                            runCatching {
                                if (mp.isPlaying) {
                                    mp.pause()
                                    isPlaying = false
                                } else {
                                    mp.start()
                                    isPlaying = true
                                }
                            }
                        },
                    contentAlignment = Alignment.Center
                ) {
                    val density = LocalDensity.current
                    val availW = with(density) { maxWidth.toPx() }.coerceAtLeast(1f)
                    val availH = with(density) { maxHeight.toPx() }.coerceAtLeast(1f)
                    val ratio = (videoWidth.toFloat() / videoHeight.toFloat().coerceAtLeast(1f)).coerceIn(0.25f, 4f)
                    val (fitW, fitH) = if (availW / availH > ratio) {
                        val h = availH
                        val w = h * ratio
                        w to h
                    } else {
                        val w = availW
                        val h = w / ratio
                        w to h
                    }
                    val fitWDp = with(density) { fitW.toDp() }
                    val fitHDp = with(density) { fitH.toDp() }

                    AndroidView(
                        factory = { ctx ->
                            TextureView(ctx).apply {
                                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                                    private var surface: Surface? = null

                                    override fun onSurfaceTextureAvailable(st: SurfaceTexture, w: Int, h: Int) {
                                        val s = Surface(st)
                                        surface = s
                                        runCatching {
                                            mediaPlayer?.release()
                                            val mp = MediaPlayer().apply {
                                                setDataSource(videoFile.absolutePath)
                                                setSurface(s)
                                                setOnVideoSizeChangedListener { _, vw, vh ->
                                                    if (vw > 0 && vh > 0) {
                                                        videoWidth = vw
                                                        videoHeight = vh
                                                    }
                                                }
                                                setOnPreparedListener { readyMp ->
                                                    durationMs = readyMp.duration.toLong().coerceAtLeast(0L)
                                                    if (readyMp.videoWidth > 0 && readyMp.videoHeight > 0) {
                                                        videoWidth = readyMp.videoWidth
                                                        videoHeight = readyMp.videoHeight
                                                    }
                                                    isPrepared = true
                                                    readyMp.start()
                                                    isPlaying = true
                                                }
                                                setOnCompletionListener {
                                                    isPlaying = false
                                                    positionMs = durationMs
                                                }
                                                setOnErrorListener { _, _, _ ->
                                                    hasError = true
                                                    isPlaying = false
                                                    true
                                                }
                                                prepareAsync()
                                            }
                                            mediaPlayer = mp
                                        }.onFailure {
                                            hasError = true
                                        }
                                    }

                                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}

                                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean {
                                        runCatching {
                                            mediaPlayer?.apply {
                                                setSurface(null)
                                                if (isPlaying) stop()
                                                release()
                                            }
                                        }
                                        mediaPlayer = null
                                        surface?.release()
                                        surface = null
                                        return true
                                    }

                                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                                }
                            }
                        },
                        modifier = Modifier.size(width = fitWDp, height = fitHDp)
                    )

                    if (!isPrepared && !hasError) {
                        CircularProgressIndicator(color = Color.White)
                    } else if (isPrepared && !isPlaying) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier.size(64.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.PlayArrow,
                                    contentDescription = "Play",
                                    tint = Color.White,
                                    modifier = Modifier.size(36.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Top bar
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(Color.Black.copy(alpha = 0.65f))
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 8.dp)
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .padding(start = 4.dp)
                )
                if (onSaveToDownloads != null) {
                    IconButton(onClick = onSaveToDownloads) {
                        Icon(
                            imageVector = Icons.Filled.Download,
                            contentDescription = "Save video to Downloads",
                            tint = Color.White
                        )
                    }
                }
                IconButton(onClick = onOpenExternal) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.OpenInNew,
                        contentDescription = "Open in external player",
                        tint = Color.White
                    )
                }
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier.testTag("close_video_button")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = "Close video", tint = Color.White)
                }
            }

            // Bottom playback scrubber bar
            if (isPrepared && !hasError) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomCenter)
                        .background(Color.Black.copy(alpha = 0.72f))
                        .navigationBarsPadding()
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = {
                            val mp = mediaPlayer ?: return@IconButton
                            runCatching {
                                if (mp.isPlaying) {
                                    mp.pause()
                                    isPlaying = false
                                } else {
                                    mp.start()
                                    isPlaying = true
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                            contentDescription = if (isPlaying) "Pause" else "Play",
                            tint = Color.White
                        )
                    }
                    Text(
                        text = formatVideoMillis(if (isSeeking) (seekFraction * durationMs).toLong() else positionMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White
                    )
                    val sliderVal = if (isSeeking) {
                        seekFraction
                    } else if (durationMs > 0L) {
                        (positionMs.toFloat() / durationMs.toFloat()).coerceIn(0f, 1f)
                    } else 0f
                    Slider(
                        value = sliderVal,
                        onValueChange = { next ->
                            isSeeking = true
                            seekFraction = next
                        },
                        onValueChangeFinished = {
                            val targetMs = (seekFraction * durationMs).toInt().coerceAtLeast(0)
                            runCatching { mediaPlayer?.seekTo(targetMs) }
                            positionMs = targetMs.toLong()
                            isSeeking = false
                        },
                        colors = SliderDefaults.colors(
                            thumbColor = MaterialTheme.colorScheme.primary,
                            activeTrackColor = MaterialTheme.colorScheme.primary
                        ),
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = formatVideoMillis(durationMs),
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
        }
    }
}

private fun formatVideoMillis(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return "%d:%02d".format(totalSec / 60L, totalSec % 60L)
}

@Composable
fun InAppFileViewerDialog(
    file: File,
    displayName: String,
    mimeType: String,
    onCopyText: (String) -> Unit,
    onSaveToDownloads: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val resolvedMime = remember(file.name, displayName, mimeType) {
        ChatgramMediaHelper.resolveMimeType(displayName.ifBlank { file.name }, mimeType)
    }

    when {
        resolvedMime.startsWith("image/") -> {
            FullScreenImageDialog(
                imageFile = file,
                subtitle = displayName.ifBlank { file.name },
                onSaveToDownloads = onSaveToDownloads,
                onOpenExternal = onOpenExternal,
                onDismiss = onDismiss
            )
            return
        }
        resolvedMime.startsWith("video/") -> {
            FullScreenVideoDialog(
                videoFile = file,
                title = displayName.ifBlank { file.name },
                onSaveToDownloads = onSaveToDownloads,
                onOpenExternal = onOpenExternal,
                onDismiss = onDismiss
            )
            return
        }
        resolvedMime == "application/pdf" || file.name.endsWith(".pdf", ignoreCase = true) -> {
            InAppPdfViewerDialog(
                file = file,
                title = displayName.ifBlank { file.name },
                onSaveToDownloads = onSaveToDownloads,
                onOpenExternal = onOpenExternal,
                onShare = onShare,
                onDismiss = onDismiss
            )
            return
        }
    }

    val isTextLike = resolvedMime.startsWith("text/") ||
        resolvedMime == "application/json" ||
        resolvedMime == "application/xml" ||
        file.extension.lowercase() in setOf("txt", "json", "csv", "log", "md", "xml", "yml", "yaml")

    var textPreview by remember(file.absolutePath, isTextLike) { mutableStateOf<String?>(null) }
    LaunchedEffect(file.absolutePath, isTextLike) {
        if (isTextLike && file.exists()) {
            textPreview = withContext(Dispatchers.IO) {
                runCatching {
                    val maxBytes = 64 * 1024
                    val bytes = file.inputStream().use { input ->
                        val buf = ByteArray(maxBytes)
                        val read = input.read(buf)
                        if (read > 0) buf.copyOf(read) else ByteArray(0)
                    }
                    String(bytes, Charsets.UTF_8)
                }.getOrNull()
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.background,
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(MaterialTheme.colorScheme.surface)
                        .padding(horizontal = 12.dp, vertical = 10.dp)
                ) {
                    Text(
                        text = displayName.ifBlank { file.name },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier
                            .weight(1f)
                            .padding(start = 4.dp)
                    )
                    IconButton(onClick = onSaveToDownloads) {
                        Icon(Icons.Filled.Download, contentDescription = "Save to Downloads")
                    }
                    IconButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, contentDescription = "Share file")
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close viewer")
                    }
                }

                val loadedText = textPreview
                if (isTextLike && loadedText != null) {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .verticalScroll(rememberScrollState())
                            .padding(16.dp)
                    ) {
                        Text(
                            text = loadedText,
                            style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 12.dp)
                    ) {
                        OutlinedButton(
                            onClick = { onCopyText(loadedText) },
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Copy")
                        }
                        Button(
                            onClick = onOpenExternal,
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Open With")
                        }
                    }
                } else {
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                            .padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            tonalElevation = 3.dp,
                            modifier = Modifier.widthIn(max = 420.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Surface(
                                    shape = CircleShape,
                                    color = MaterialTheme.colorScheme.primaryContainer,
                                    modifier = Modifier.size(68.dp)
                                ) {
                                    Box(contentAlignment = Alignment.Center) {
                                        Icon(
                                            imageVector = if (isTextLike) Icons.Filled.Description else Icons.Filled.AttachFile,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                            modifier = Modifier.size(32.dp)
                                        )
                                    }
                                }
                                Text(
                                    text = displayName.ifBlank { file.name },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val sizeStr = ChatgramMediaHelper.formatFileSize(file.length())
                                Text(
                                    text = listOf(sizeStr, resolvedMime)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Button(
                                    onClick = onOpenExternal,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Open With App")
                                }
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    OutlinedButton(
                                        onClick = onSaveToDownloads,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Save")
                                    }
                                    OutlinedButton(
                                        onClick = onShare,
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(Icons.Filled.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Share")
                                    }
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
private fun InAppPdfViewerDialog(
    file: File,
    title: String,
    onSaveToDownloads: () -> Unit,
    onOpenExternal: () -> Unit,
    onShare: () -> Unit,
    onDismiss: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var pageCount by remember(file.absolutePath) { mutableIntStateOf(0) }
    var currentPage by remember(file.absolutePath) { mutableIntStateOf(0) }
    var pageBitmap by remember(file.absolutePath) { mutableStateOf<Bitmap?>(null) }
    var pdfFailed by remember(file.absolutePath) { mutableStateOf(false) }

    var rendererHolder by remember(file.absolutePath) {
        mutableStateOf<Pair<ParcelFileDescriptor, PdfRenderer>?>(null)
    }

    LaunchedEffect(file.absolutePath) {
        val opened = withContext(Dispatchers.IO) {
            runCatching {
                val pfd = ParcelFileDescriptor.open(file, ParcelFileDescriptor.MODE_READ_ONLY)
                val renderer = PdfRenderer(pfd)
                pfd to renderer
            }.getOrNull()
        }
        if (opened == null || opened.second.pageCount <= 0) {
            opened?.second?.close()
            opened?.first?.close()
            pdfFailed = true
        } else {
            rendererHolder = opened
            pageCount = opened.second.pageCount
        }
    }

    LaunchedEffect(rendererHolder, currentPage) {
        val (_, renderer) = rendererHolder ?: return@LaunchedEffect
        if (currentPage !in 0 until renderer.pageCount) return@LaunchedEffect
        val rendered = withContext(Dispatchers.IO) {
            runCatching {
                renderer.openPage(currentPage).use { page ->
                    val targetW = 1080
                    val targetH = ((targetW.toFloat() / page.width.coerceAtLeast(1)) * page.height)
                        .toInt()
                        .coerceIn(200, 2600)
                    val bmp = Bitmap.createBitmap(targetW, targetH, Bitmap.Config.ARGB_8888)
                    bmp.eraseColor(android.graphics.Color.WHITE)
                    page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                    bmp
                }
            }.getOrNull()
        }
        if (rendered != null) {
            pageBitmap = rendered
        } else {
            pdfFailed = true
        }
    }

    DisposableEffect(file.absolutePath) {
        onDispose {
            scope.launch(Dispatchers.IO) {
                runCatching { rendererHolder?.second?.close() }
                runCatching { rendererHolder?.first?.close() }
            }
        }
    }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Surface(
            color = Color(0xFF0D0F14),
            modifier = Modifier.fillMaxSize()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(Color.Black.copy(alpha = 0.65f))
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = null,
                            tint = Color(0xFFFB7185),
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleSmall,
                            color = Color.White,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(onClick = onSaveToDownloads) {
                        Icon(Icons.Filled.Download, contentDescription = "Save PDF", tint = Color.White)
                    }
                    IconButton(onClick = onOpenExternal) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open external", tint = Color.White)
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(Icons.Filled.Close, contentDescription = "Close PDF", tint = Color.White)
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .padding(12.dp),
                    contentAlignment = Alignment.Center
                ) {
                    val bmp = pageBitmap
                    when {
                        pdfFailed -> {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Text(
                                    text = "Unable to preview this PDF inline.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                    OutlinedButton(
                                        onClick = onSaveToDownloads,
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Save") }
                                    Button(
                                        onClick = onOpenExternal,
                                        modifier = Modifier.height(48.dp)
                                    ) { Text("Open With App") }
                                }
                            }
                        }
                        bmp == null -> CircularProgressIndicator(color = Color.White)
                        else -> {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = "PDF page ${currentPage + 1}",
                                contentScale = ContentScale.Fit,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }

                if (!pdfFailed && pageCount > 0) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(Color.Black.copy(alpha = 0.65f))
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                    ) {
                        IconButton(
                            onClick = { if (currentPage > 0) currentPage -= 1 },
                            enabled = currentPage > 0
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                contentDescription = "Previous page",
                                tint = if (currentPage > 0) Color.White else Color.Gray
                            )
                        }
                        Text(
                            text = "Page ${currentPage + 1} / $pageCount",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White
                        )
                        IconButton(
                            onClick = { if (currentPage < pageCount - 1) currentPage += 1 },
                            enabled = currentPage < pageCount - 1
                        ) {
                            Icon(
                                Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                contentDescription = "Next page",
                                tint = if (currentPage < pageCount - 1) Color.White else Color.Gray
                            )
                        }
                    }
                }
            }
        }
    }
}
