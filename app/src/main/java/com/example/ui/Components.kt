package com.example.ui

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.Base64
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Brightness6
import androidx.compose.material.icons.filled.BrightnessMedium
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.GroupAdd
import androidx.compose.material.icons.filled.Key
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.data.ActiveChatWallpaperState
import com.example.data.BroadcastAnnouncement
import com.example.data.ChatMessage
import com.example.data.ChatRoom
import com.example.data.ChatWallpaper
import com.example.data.MomentPost
import com.example.data.PublicProfile
import com.example.media.ChatgramMediaHelper
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.ChatgramSurfaceStyle
import com.example.ui.theme.LocalChatoAppearance
import com.example.ui.theme.OnlineGreen
import com.example.ui.theme.adaptiveReadTickColor
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

data class PresenceDisplay(
    val label: String,
    val isLiveOnline: Boolean
)

fun formatInstagramPresence(profile: PublicProfile?): PresenceDisplay {
    if (profile == null) return PresenceDisplay("Chato", false)
    val last = profile.lastActiveAt?.toDate()
    val diffMs = if (last != null) (Date().time - last.time).coerceAtLeast(0L) else Long.MAX_VALUE
    val mins = diffMs / 60_000L
    if (profile.presenceStatus == "online" && mins < 3L) {
        return PresenceDisplay("Active now", true)
    }
    if (last == null) return PresenceDisplay("Offline", false)
    val label = when {
        mins < 1L -> "Active just now"
        mins < 60L -> "Active ${mins}m ago"
        mins < 60L * 24L -> "Last seen today at ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(last)}"
        mins < 60L * 48L -> "Last seen yesterday at ${SimpleDateFormat("h:mm a", Locale.getDefault()).format(last)}"
        else -> "Last seen ${SimpleDateFormat("MMM d, h:mm a", Locale.getDefault()).format(last)}"
    }
    return PresenceDisplay(label, false)
}

@Composable
fun ChatgramAuroraBackdrop(modifier: Modifier = Modifier) {
    val surfaceStyle = LocalChatoAppearance.current.surfaceStyle
    val primaryGlow = MaterialTheme.colorScheme.primary
    val secondaryGlow = MaterialTheme.colorScheme.secondary
    val tertiaryGlow = MaterialTheme.colorScheme.tertiary
    val bgColor = MaterialTheme.colorScheme.background
    Canvas(
        modifier = modifier
            .fillMaxSize()
            .background(bgColor)
    ) {
        when (surfaceStyle) {
            ChatgramSurfaceStyle.MINIMAL_CLEAN -> Unit
            ChatgramSurfaceStyle.SOFT_MATTE -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.08f), Color.Transparent),
                        center = Offset(size.width * 0.2f, size.height * 0.12f),
                        radius = size.maxDimension * 0.65f
                    )
                )
            }
            ChatgramSurfaceStyle.VIBRANT_AURORA -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.28f), Color.Transparent),
                        center = Offset(size.width * 0.14f, size.height * 0.06f),
                        radius = size.maxDimension * 0.62f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiaryGlow.copy(alpha = 0.24f), Color.Transparent),
                        center = Offset(size.width * 0.9f, size.height * 0.72f),
                        radius = size.maxDimension * 0.58f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(secondaryGlow.copy(alpha = 0.14f), Color.Transparent),
                        center = Offset(size.width * 0.8f, size.height * 0.18f),
                        radius = size.maxDimension * 0.45f
                    )
                )
            }
            ChatgramSurfaceStyle.NEON_GLASS -> {
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(primaryGlow.copy(alpha = 0.16f), Color.Transparent),
                        center = Offset(size.width * 0.15f, size.height * 0.08f),
                        radius = size.maxDimension * 0.55f
                    )
                )
                drawRect(
                    brush = Brush.radialGradient(
                        colors = listOf(tertiaryGlow.copy(alpha = 0.12f), Color.Transparent),
                        center = Offset(size.width * 0.92f, size.height * 0.78f),
                        radius = size.maxDimension * 0.5f
                    )
                )
            }
        }
    }
}

@Composable
fun NeonGlassCard(
    modifier: Modifier = Modifier,
    shape: RoundedCornerShape = RoundedCornerShape(22.dp),
    containerAlpha: Float = 0.88f,
    highlightBorder: Boolean = true,
    onClick: (() -> Unit)? = null,
    content: @Composable () -> Unit
) {
    val surfaceStyle = LocalChatoAppearance.current.surfaceStyle
    val containerColor = when (surfaceStyle) {
        ChatgramSurfaceStyle.NEON_GLASS -> MaterialTheme.colorScheme.surface.copy(alpha = containerAlpha)
        ChatgramSurfaceStyle.SOFT_MATTE -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.78f)
        ChatgramSurfaceStyle.MINIMAL_CLEAN -> MaterialTheme.colorScheme.surface
        ChatgramSurfaceStyle.VIBRANT_AURORA -> MaterialTheme.colorScheme.surface.copy(alpha = (containerAlpha - 0.06f).coerceIn(0.75f, 0.92f))
    }
    val borderStroke = when (surfaceStyle) {
        ChatgramSurfaceStyle.MINIMAL_CLEAN -> BorderStroke(
            width = if (highlightBorder) 1.dp else 0.75.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.85f)
        )
        ChatgramSurfaceStyle.SOFT_MATTE -> BorderStroke(
            width = 1.dp,
            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
        )
        ChatgramSurfaceStyle.VIBRANT_AURORA -> BorderStroke(
            width = if (highlightBorder) 1.5.dp else 1.dp,
            brush = Brush.linearGradient(
                listOf(
                    MaterialTheme.colorScheme.primary.copy(alpha = if (highlightBorder) 0.72f else 0.35f),
                    MaterialTheme.colorScheme.tertiary.copy(alpha = if (highlightBorder) 0.55f else 0.25f)
                )
            )
        )
        ChatgramSurfaceStyle.NEON_GLASS -> BorderStroke(
            width = 1.dp,
            brush = Brush.linearGradient(
                if (highlightBorder) {
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f),
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                    )
                } else {
                    listOf(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.18f)
                    )
                }
            )
        )
    }
    val elevation = when (surfaceStyle) {
        ChatgramSurfaceStyle.MINIMAL_CLEAN -> 0.dp
        ChatgramSurfaceStyle.SOFT_MATTE -> 1.dp
        ChatgramSurfaceStyle.NEON_GLASS -> 2.dp
        ChatgramSurfaceStyle.VIBRANT_AURORA -> 4.dp
    }
    if (onClick != null) {
        Surface(
            onClick = onClick,
            shape = shape,
            color = containerColor,
            border = borderStroke,
            tonalElevation = elevation,
            modifier = modifier,
            content = content
        )
    } else {
        Surface(
            shape = shape,
            color = containerColor,
            border = borderStroke,
            tonalElevation = elevation,
            modifier = modifier,
            content = content
        )
    }
}

@Composable
fun ChatgramAvatar(
    emoji: String,
    accentIndex: Long,
    size: Dp = 48.dp,
    hasRing: Boolean = false,
    showOnlineDot: Boolean = false,
    imageBase64: String = ""
) {
    val pair = AccentPalette[(accentIndex.toInt().coerceAtLeast(0)) % AccentPalette.size]
    val photoBitmap = remember(imageBase64) {
        if (imageBase64.isNotBlank()) ChatgramMediaHelper.decodeBase64ToImageBitmap(imageBase64) else null
    }
    Box(modifier = Modifier.size(size + if (hasRing) 6.dp else 0.dp)) {
        val innerMod = if (hasRing) {
            Modifier
                .fillMaxSize()
                .clip(CircleShape)
                .border(
                    width = 2.dp,
                    brush = Brush.linearGradient(
                        listOf(
                            MaterialTheme.colorScheme.primary,
                            MaterialTheme.colorScheme.tertiary,
                            pair.first
                        )
                    ),
                    shape = CircleShape
                )
                .padding(3.dp)
        } else {
            Modifier.fillMaxSize()
        }
        Box(
            modifier = innerMod
                .clip(CircleShape)
                .background(Brush.linearGradient(listOf(pair.first, pair.second))),
            contentAlignment = Alignment.Center
        ) {
            if (photoBitmap != null) {
                Image(
                    bitmap = photoBitmap,
                    contentDescription = "Profile photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Text(
                    text = emoji.ifBlank { "💬" },
                    fontSize = (size.value * 0.44f).sp
                )
            }
        }
        if (showOnlineDot) {
            Box(
                modifier = Modifier
                    .size(14.dp)
                    .align(Alignment.BottomEnd)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .padding(2.dp)
                    .clip(CircleShape)
                    .background(OnlineGreen)
            )
        }
    }
}

fun formatRelativeTimestamp(timestamp: Timestamp?): String {
    if (timestamp == null) return "Just now"
    val date = timestamp.toDate()
    val diffMs = Date().time - date.time
    val mins = diffMs / 60_000L
    return when {
        mins < 1 -> "Now"
        mins < 60 -> "${mins}m"
        mins < 60 * 24 -> SimpleDateFormat("h:mm a", Locale.getDefault()).format(date)
        mins < 60 * 48 -> "Yesterday"
        else -> SimpleDateFormat("MMM d", Locale.getDefault()).format(date)
    }
}

fun wallpaperColors(wallpaper: ChatWallpaper): Pair<Color, Color> = when (wallpaper) {
    ChatWallpaper.OBSIDIAN -> Color(0xFF07070F) to Color(0xFF121022)
    ChatWallpaper.VIOLET_AURORA -> Color(0xFF1D0B3B) to Color(0xFF4C1D95)
    ChatWallpaper.MIDNIGHT_TEAL -> Color(0xFF042F2E) to Color(0xFF0F766E)
    ChatWallpaper.SUNSET_CORAL -> Color(0xFF450A0A) to Color(0xFF9D174D)
    ChatWallpaper.EMERALD_MATRIX -> Color(0xFF022C22) to Color(0xFF065F46)
    ChatWallpaper.ROYAL_GOLD -> Color(0xFF271702) to Color(0xFF78350F)
    ChatWallpaper.STARRY_INDIGO -> Color(0xFF0F172A) to Color(0xFF1E3A8A)
    ChatWallpaper.ROSE_VELVET -> Color(0xFF3B0764) to Color(0xFF831843)
}

@Composable
fun ChatWallpaperBackdrop(wallpaperState: ActiveChatWallpaperState) {
    val customBitmap = remember(wallpaperState.customImageBase64) {
        if (wallpaperState.customImageBase64.isNotBlank()) {
            ChatgramMediaHelper.decodeBase64ToImageBitmap(wallpaperState.customImageBase64)
        } else {
            null
        }
    }
    val dimAlpha = (wallpaperState.dimPercent.toFloat() / 100f).coerceIn(0f, 0.85f)
    if (customBitmap != null) {
        Box(modifier = Modifier.fillMaxSize()) {
            Image(
                bitmap = customBitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
            if (dimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }
        }
    } else {
        val (c1, c2) = wallpaperColors(wallpaperState.preset)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Brush.verticalGradient(listOf(c1, c2, c1)))
        ) {
            Canvas(modifier = Modifier.fillMaxSize()) {
                val dotColor = Color.White.copy(alpha = 0.055f)
                val step = 56.dp.toPx()
                var y = step / 2f
                while (y < size.height) {
                    var x = step / 2f
                    while (x < size.width) {
                        drawCircle(
                            color = dotColor,
                            radius = if (((x + y).toInt() % 3) == 0) 3.dp.toPx() else 1.5.dp.toPx(),
                            center = Offset(x, y)
                        )
                        x += step
                    }
                    y += step
                }
            }
            if (dimAlpha > 0f) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = dimAlpha))
                )
            }
        }
    }
}

private sealed interface WallpaperPreviewTarget {
    data class Photo(val bitmap: Bitmap, val initialDim: Long) : WallpaperPreviewTarget
    data class Preset(val preset: ChatWallpaper, val initialDim: Long) : WallpaperPreviewTarget
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WallpaperPickerSheet(
    currentState: ActiveChatWallpaperState,
    onDismiss: () -> Unit,
    onSelectWallpaper: (ChatWallpaper, Long) -> Unit,
    onSetCustomPhoto: (String, Long) -> Unit,
    onUpdateDimPercent: (Long) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var draftPreset by remember(currentState.preset) { mutableStateOf(currentState.preset) }
    var draftCustomBase64 by remember(currentState.customImageBase64) {
        mutableStateOf(currentState.customImageBase64)
    }
    var dimSliderValue by remember(currentState.customImageBase64, currentState.preset, currentState.dimPercent) {
        mutableFloatStateOf(currentState.dimPercent.toFloat().coerceIn(0f, 85f))
    }
    var selectedCategory by remember { mutableStateOf("All") }
    var isProcessingPhoto by remember { mutableStateOf(false) }
    var previewTarget by remember { mutableStateOf<WallpaperPreviewTarget?>(null) }

    val customWallpaperPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            isProcessingPhoto = true
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ChatgramMediaHelper.decodeUriToOrientedBitmap(context, uri, maxDimension = 1600)
                }
                isProcessingPhoto = false
                res.onSuccess { bmp ->
                    val defaultDim = if (draftCustomBase64.isNotBlank()) {
                        dimSliderValue.toLong().coerceIn(0L, 85L)
                    } else {
                        20L
                    }
                    previewTarget = WallpaperPreviewTarget.Photo(bmp, defaultDim)
                }.onFailure {
                    onNotify(it.localizedMessage ?: "Could not load wallpaper photo")
                }
            }
        }
    }

    val darkPresets = remember {
        setOf(
            ChatWallpaper.OBSIDIAN,
            ChatWallpaper.MIDNIGHT_TEAL,
            ChatWallpaper.EMERALD_MATRIX,
            ChatWallpaper.STARRY_INDIGO
        )
    }
    val visiblePresets = remember(selectedCategory) {
        when (selectedCategory) {
            "Dark" -> ChatWallpaper.entries.filter { it in darkPresets }
            "Vibrant" -> ChatWallpaper.entries.filter { it !in darkPresets }
            else -> ChatWallpaper.entries.toList()
        }
    }
    val previewState = ActiveChatWallpaperState(
        preset = draftPreset,
        customImageBase64 = draftCustomBase64,
        dimPercent = dimSliderValue.roundToInt().toLong().coerceIn(0L, 85L)
    )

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
            Column(modifier = Modifier.fillMaxSize()) {
                // Top Bar
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                            .padding(horizontal = 6.dp, vertical = 8.dp)
                    ) {
                        IconButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("wallpaper_studio_back")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Close wallpaper studio"
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Custom Wallpaper",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = if (draftCustomBase64.isNotBlank()) "Custom Photo · Preview & Dim"
                                else "Theme · ${draftPreset.label}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        TextButton(
                            onClick = {
                                draftPreset = ChatWallpaper.OBSIDIAN
                                draftCustomBase64 = ""
                                dimSliderValue = 0f
                                onSetCustomPhoto("", 0L)
                            },
                            modifier = Modifier.testTag("remove_custom_wallpaper_button")
                        ) {
                            Text("Reset")
                        }
                    }
                }

                // Scrollable Body: Live Phone Mockup + Dimming + Gallery/Theme Pickers
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 18.dp, vertical = 14.dp)
                ) {
                    // WhatsApp-style Centered Phone Preview Frame
                    Surface(
                        shape = RoundedCornerShape(24.dp),
                        tonalElevation = 6.dp,
                        shadowElevation = 8.dp,
                        border = BorderStroke(
                            2.dp,
                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                        ),
                        modifier = Modifier
                            .widthIn(max = 264.dp)
                            .fillMaxWidth(0.74f)
                            .height(332.dp)
                            .clickable {
                                if (draftCustomBase64.isNotBlank()) {
                                    val bytes = runCatching {
                                        Base64.decode(draftCustomBase64, Base64.DEFAULT)
                                    }.getOrNull()
                                    val bmp = bytes?.let { BitmapFactory.decodeByteArray(it, 0, it.size) }
                                    if (bmp != null) {
                                        previewTarget = WallpaperPreviewTarget.Photo(
                                            bmp,
                                            dimSliderValue.roundToInt().toLong().coerceIn(0L, 85L)
                                        )
                                    }
                                } else {
                                    previewTarget = WallpaperPreviewTarget.Preset(
                                        draftPreset,
                                        dimSliderValue.roundToInt().toLong().coerceIn(0L, 85L)
                                    )
                                }
                            }
                    ) {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Mini Chat Header
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                tonalElevation = 2.dp,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(24.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            "C",
                                            color = MaterialTheme.colorScheme.onPrimary,
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Chato",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = "online",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontSize = 9.sp,
                                            color = OnlineGreen
                                        )
                                    }
                                }
                            }

                            // Wallpaper Message Viewport (strictly clipped between header & input bar)
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .fillMaxWidth()
                                    .clipToBounds()
                            ) {
                                ChatWallpaperBackdrop(wallpaperState = previewState)
                                Column(
                                    verticalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(horizontal = 10.dp, vertical = 10.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(50),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
                                        ) {
                                            Text(
                                                text = "Today",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 2.dp)
                                            )
                                        }
                                    }

                                    // Incoming bubble
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.CenterStart
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(
                                                topStart = 4.dp,
                                                topEnd = 14.dp,
                                                bottomStart = 14.dp,
                                                bottomEnd = 14.dp
                                            ),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                                            modifier = Modifier.widthIn(max = 175.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                                Text(
                                                    text = "Look at this chat theme!",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontSize = 11.sp
                                                )
                                                Text(
                                                    text = "10:24 AM",
                                                    fontSize = 8.sp,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                    modifier = Modifier.align(Alignment.End)
                                                )
                                            }
                                        }
                                    }

                                    // Outgoing bubble
                                    val bubbleStyle = LocalChatoAppearance.current.bubbleStyle
                                    val isGlassBubble = bubbleStyle == ChatBubbleStyle.GLASS_OUTLINE
                                    val outShape = when (bubbleStyle) {
                                        ChatBubbleStyle.SOFT_PILL -> RoundedCornerShape(16.dp)
                                        ChatBubbleStyle.CRISP_MODERN -> RoundedCornerShape(10.dp, 4.dp, 10.dp, 10.dp)
                                        else -> RoundedCornerShape(14.dp, 14.dp, 4.dp, 14.dp)
                                    }
                                    val outBg = if (isGlassBubble) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                    val outFg = if (isGlassBubble) {
                                        MaterialTheme.colorScheme.onPrimaryContainer
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    }
                                    val outTickColor = adaptiveReadTickColor(outBg, outFg, isGlassBubble)
                                    Box(
                                        modifier = Modifier.fillMaxWidth(),
                                        contentAlignment = Alignment.CenterEnd
                                    ) {
                                        Surface(
                                            shape = outShape,
                                            color = outBg,
                                            border = if (isGlassBubble) {
                                                BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.7f))
                                            } else null,
                                            modifier = Modifier.widthIn(max = 185.dp)
                                        ) {
                                            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                                                Text(
                                                    text = "Clean, crisp & easy to read ✨",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    fontSize = 11.sp,
                                                    color = outFg
                                                )
                                                Text(
                                                    text = "10:25 AM ✓✓",
                                                    fontSize = 8.sp,
                                                    color = outTickColor,
                                                    modifier = Modifier.align(Alignment.End)
                                                )
                                            }
                                        }
                                    }
                                }

                                if (draftCustomBase64.isNotBlank()) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = Color.Black.copy(alpha = 0.62f),
                                        modifier = Modifier
                                            .align(Alignment.BottomCenter)
                                            .padding(bottom = 8.dp)
                                            .testTag("adjust_custom_wallpaper_button")
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Tune,
                                                contentDescription = null,
                                                tint = Color.White,
                                                modifier = Modifier.size(12.dp)
                                            )
                                            Text(
                                                text = "Tap preview to crop & brighten",
                                                style = MaterialTheme.typography.labelSmall,
                                                fontSize = 9.sp,
                                                color = Color.White
                                            )
                                        }
                                    }
                                }
                            }

                            // Mini Bottom Composer Bar
                            Surface(
                                color = MaterialTheme.colorScheme.surface,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                                ) {
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(22.dp)
                                    ) {
                                        Box(
                                            contentAlignment = Alignment.CenterStart,
                                            modifier = Modifier.padding(horizontal = 10.dp)
                                        ) {
                                            Text(
                                                text = "Message…",
                                                fontSize = 9.sp,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .size(22.dp)
                                            .clip(CircleShape)
                                            .background(MaterialTheme.colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }

                    // WhatsApp-style Dimming Slider directly under phone preview
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.BrightnessMedium,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Text(
                                        text = "Wallpaper Dimming",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                }
                                Text(
                                    text = "${dimSliderValue.roundToInt()}%",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Slider(
                                value = dimSliderValue,
                                onValueChange = { dimSliderValue = it },
                                onValueChangeFinished = {
                                    val dim = dimSliderValue.roundToInt().toLong().coerceIn(0L, 85L)
                                    if (draftCustomBase64 == currentState.customImageBase64 && draftPreset == currentState.preset) {
                                        onUpdateDimPercent(dim)
                                    }
                                },
                                valueRange = 0f..85f
                            )
                        }
                    }

                    // Source & Category Actions ("My Photos" + Dark/Vibrant filter pills)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                    ) {
                        Button(
                            onClick = {
                                customWallpaperPicker.launch(
                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                )
                            },
                            enabled = !isProcessingPhoto,
                            shape = RoundedCornerShape(50),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("pick_custom_wallpaper_button")
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (isProcessingPhoto) "Loading…" else "My Photos")
                        }
                        listOf("All", "Dark", "Vibrant").forEach { cat ->
                            FilterChip(
                                selected = selectedCategory == cat,
                                onClick = { selectedCategory = cat },
                                shape = RoundedCornerShape(50),
                                label = { Text(cat) }
                            )
                        }
                    }

                    // WhatsApp-style Preset Swatch Grid (tap to live-preview inside the phone frame)
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        visiblePresets.forEach { wp ->
                            val (c1, c2) = wallpaperColors(wp)
                            val selected = draftCustomBase64.isBlank() && wp == draftPreset
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier
                                    .width(76.dp)
                                    .clip(RoundedCornerShape(16.dp))
                                    .clickable {
                                        draftCustomBase64 = ""
                                        draftPreset = wp
                                    }
                                    .padding(3.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(68.dp)
                                        .height(84.dp)
                                        .clip(RoundedCornerShape(16.dp))
                                        .background(Brush.verticalGradient(listOf(c1, c2)))
                                        .then(
                                            if (selected) Modifier.border(3.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                                            else Modifier.border(1.dp, Color.White.copy(alpha = 0.22f), RoundedCornerShape(16.dp))
                                        )
                                        .padding(7.dp)
                                ) {
                                    // Mini bubble silhouettes inside each swatch
                                    Column(
                                        verticalArrangement = Arrangement.spacedBy(6.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth(0.68f)
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(Color.White.copy(alpha = 0.25f))
                                        )
                                        Box(
                                            modifier = Modifier
                                                .align(Alignment.End)
                                                .fillMaxWidth(0.72f)
                                                .height(10.dp)
                                                .clip(RoundedCornerShape(6.dp))
                                                .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.72f))
                                        )
                                    }
                                    if (selected) {
                                        Box(
                                            modifier = Modifier
                                                .size(20.dp)
                                                .align(Alignment.BottomEnd)
                                                .clip(CircleShape)
                                                .background(MaterialTheme.colorScheme.primary),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Filled.Check,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.onPrimary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                        }
                                    }
                                }
                                Spacer(modifier = Modifier.height(5.dp))
                                Text(
                                    text = wp.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Normal,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Bottom Action Bar ("Cancel" / "Set Wallpaper")
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 6.dp,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .navigationBarsPadding()
                            .padding(horizontal = 18.dp, vertical = 12.dp)
                    ) {
                        OutlinedButton(
                            onClick = onDismiss,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                val finalDim = dimSliderValue.roundToInt().toLong().coerceIn(0L, 85L)
                                if (draftCustomBase64.isNotBlank()) {
                                    onSetCustomPhoto(draftCustomBase64, finalDim)
                                } else {
                                    onSelectWallpaper(draftPreset, finalDim)
                                }
                            },
                            modifier = Modifier
                                .weight(1.35f)
                                .height(48.dp)
                                .testTag("wallpaper_studio_set_button")
                        ) {
                            Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Set Wallpaper")
                        }
                    }
                }
            }
        }
    }

    previewTarget?.let { target ->
        WallpaperPreviewDialog(
            target = target,
            onDismiss = { previewTarget = null },
            onApplyPhoto = { b64, dim ->
                previewTarget = null
                draftCustomBase64 = b64
                dimSliderValue = dim.toFloat()
                onSetCustomPhoto(b64, dim)
            },
            onApplyPreset = { preset, dim ->
                previewTarget = null
                draftCustomBase64 = ""
                draftPreset = preset
                dimSliderValue = dim.toFloat()
                onSelectWallpaper(preset, dim)
            },
            onError = onNotify
        )
    }
}

@Composable
private fun WallpaperPreviewDialog(
    target: WallpaperPreviewTarget,
    onDismiss: () -> Unit,
    onApplyPhoto: (String, Long) -> Unit,
    onApplyPreset: (ChatWallpaper, Long) -> Unit,
    onError: (String) -> Unit
) {
    val scope = rememberCoroutineScope()
    var scale by remember(target) { mutableFloatStateOf(1f) }
    var offsetX by remember(target) { mutableFloatStateOf(0f) }
    var offsetY by remember(target) { mutableFloatStateOf(0f) }
    var brightnessAdjust by remember(target) { mutableFloatStateOf(0f) }
    var dimPercent by remember(target) {
        mutableFloatStateOf(
            when (target) {
                is WallpaperPreviewTarget.Photo -> target.initialDim.toFloat().coerceIn(0f, 85f)
                is WallpaperPreviewTarget.Preset -> target.initialDim.toFloat().coerceIn(0f, 85f)
            }
        )
    }
    var viewportSize by remember { mutableStateOf(IntSize.Zero) }
    var isSaving by remember { mutableStateOf(false) }

    Dialog(
        onDismissRequest = { if (!isSaving) onDismiss() },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            decorFitsSystemWindows = false
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xFF0B0C12))
        ) {
            // Simulated Chat Top Bar
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = 6.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = { if (!isSaving) onDismiss() },
                        modifier = Modifier.testTag("wallpaper_preview_cancel_icon")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Cancel preview"
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Wallpaper Preview",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = when (target) {
                                is WallpaperPreviewTarget.Photo -> "Pinch & drag photo · Adjust brightness"
                                is WallpaperPreviewTarget.Preset -> "Preset · ${target.preset.label}"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = {
                            scale = 1f
                            offsetX = 0f
                            offsetY = 0f
                            brightnessAdjust = 0f
                            dimPercent = when (target) {
                                is WallpaperPreviewTarget.Photo -> 20f
                                is WallpaperPreviewTarget.Preset -> 0f
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Reset adjustments"
                        )
                    }
                }
            }

            // WhatsApp-style Interactive Chat Viewport
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .clipToBounds()
                    .onSizeChanged { viewportSize = it }
            ) {
                when (target) {
                    is WallpaperPreviewTarget.Photo -> {
                        val imageBitmap = remember(target.bitmap) { target.bitmap.asImageBitmap() }
                        val bw = target.bitmap.width.coerceAtLeast(1).toFloat()
                        val bh = target.bitmap.height.coerceAtLeast(1).toFloat()
                        val vw = viewportSize.width.coerceAtLeast(1).toFloat()
                        val vh = viewportSize.height.coerceAtLeast(1).toFloat()
                        val baseScale = maxOf(vw / bw, vh / bh)
                        val totalScale = baseScale * scale
                        val maxPanX = ((bw * totalScale - vw) / 2f).coerceAtLeast(0f)
                        val maxPanY = ((bh * totalScale - vh) / 2f).coerceAtLeast(0f)
                        val shift = brightnessAdjust.coerceIn(-0.40f, 0.40f) * 255f
                        val brightnessFilter = remember(shift) {
                            ColorFilter.colorMatrix(
                                ColorMatrix(
                                    floatArrayOf(
                                        1f, 0f, 0f, 0f, shift,
                                        0f, 1f, 0f, 0f, shift,
                                        0f, 0f, 1f, 0f, shift,
                                        0f, 0f, 0f, 1f, 0f
                                    )
                                )
                            )
                        }

                        Image(
                            bitmap = imageBitmap,
                            contentDescription = "Wallpaper preview",
                            contentScale = ContentScale.Crop,
                            colorFilter = brightnessFilter,
                            modifier = Modifier
                                .fillMaxSize()
                                .pointerInput(target.bitmap, viewportSize) {
                                    detectTransformGestures { _, pan, zoom, _ ->
                                        val nextScale = (scale * zoom).coerceIn(1f, 4f)
                                        val nextTotal = baseScale * nextScale
                                        val nextMaxX = ((bw * nextTotal - vw) / 2f).coerceAtLeast(0f)
                                        val nextMaxY = ((bh * nextTotal - vh) / 2f).coerceAtLeast(0f)
                                        scale = nextScale
                                        offsetX = (offsetX + pan.x).coerceIn(-nextMaxX, nextMaxX)
                                        offsetY = (offsetY + pan.y).coerceIn(-nextMaxY, nextMaxY)
                                    }
                                }
                                .pointerInput(target.bitmap) {
                                    detectTapGestures(
                                        onDoubleTap = {
                                            scale = 1f
                                            offsetX = 0f
                                            offsetY = 0f
                                        }
                                    )
                                }
                                .graphicsLayer {
                                    transformOrigin = TransformOrigin.Center
                                    scaleX = scale
                                    scaleY = scale
                                    translationX = offsetX.coerceIn(-maxPanX, maxPanX)
                                    translationY = offsetY.coerceIn(-maxPanY, maxPanY)
                                }
                        )

                        val dimAlpha = (dimPercent / 100f).coerceIn(0f, 0.85f)
                        if (dimAlpha > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = dimAlpha))
                            )
                        }
                    }

                    is WallpaperPreviewTarget.Preset -> {
                        ChatWallpaperBackdrop(
                            wallpaperState = ActiveChatWallpaperState(
                                preset = target.preset,
                                customImageBase64 = "",
                                dimPercent = dimPercent.toLong().coerceIn(0L, 85L)
                            )
                        )
                    }
                }

                // Sample Chat Bubbles Overlay (matches real chat readability)
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = 16.dp, vertical = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.82f)
                        ) {
                            Text(
                                text = "Today",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                            )
                        }
                    }

                    // Incoming sample bubble
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 4.dp, topEnd = 18.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.94f),
                            tonalElevation = 2.dp,
                            modifier = Modifier.widthIn(max = 270.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(
                                    text = "Hey! How does this wallpaper look?",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "10:24 AM",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.7f),
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }

                    // Outgoing sample bubble
                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                        Surface(
                            shape = RoundedCornerShape(topStart = 18.dp, topEnd = 4.dp, bottomStart = 18.dp, bottomEnd = 18.dp),
                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.95f),
                            tonalElevation = 2.dp,
                            modifier = Modifier.widthIn(max = 270.dp)
                        ) {
                            Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
                                Text(
                                    text = "Set your wallpaper after previewing brightness & framing ✨",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer
                                )
                                Text(
                                    text = "10:25 AM ✓✓",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.75f),
                                    modifier = Modifier.align(Alignment.End)
                                )
                            }
                        }
                    }

                    Spacer(modifier = Modifier.weight(1f))

                    if (target is WallpaperPreviewTarget.Photo) {
                        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = Color.Black.copy(alpha = 0.56f)
                            ) {
                                Text(
                                    text = "Drag & pinch to frame · Double-tap to reset",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Bottom WhatsApp-style Brightness / Dimming & Set Wallpaper Bar (flush to bottom)
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 6.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 18.dp, vertical = 14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (target is WallpaperPreviewTarget.Photo) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Brightness6,
                                contentDescription = "Brightness",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Brightness",
                                style = MaterialTheme.typography.labelMedium,
                                modifier = Modifier.width(74.dp)
                            )
                            Slider(
                                value = brightnessAdjust,
                                onValueChange = { brightnessAdjust = it },
                                valueRange = -0.40f..0.40f,
                                colors = SliderDefaults.colors(
                                    thumbColor = MaterialTheme.colorScheme.primary,
                                    activeTrackColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.weight(1f)
                            )
                            val pct = (brightnessAdjust * 100f).roundToInt()
                            Text(
                                text = if (pct > 0) "+$pct%" else "$pct%",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.width(44.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(
                            imageVector = Icons.Filled.BrightnessMedium,
                            contentDescription = "Wallpaper dimming",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(20.dp)
                        )
                        Text(
                            text = "Dimming",
                            style = MaterialTheme.typography.labelMedium,
                            modifier = Modifier.width(74.dp)
                        )
                        Slider(
                            value = dimPercent,
                            onValueChange = { dimPercent = it },
                            valueRange = 0f..85f,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = "${dimPercent.roundToInt()}%",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.width(44.dp)
                        )
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedButton(
                            onClick = { if (!isSaving) onDismiss() },
                            enabled = !isSaving,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("wallpaper_preview_cancel_button")
                        ) {
                            Text("Cancel")
                        }
                        Button(
                            onClick = {
                                if (isSaving) return@Button
                                when (target) {
                                    is WallpaperPreviewTarget.Preset -> {
                                        onApplyPreset(target.preset, dimPercent.roundToInt().toLong().coerceIn(0L, 85L))
                                    }
                                    is WallpaperPreviewTarget.Photo -> {
                                        isSaving = true
                                        scope.launch {
                                            val encoded = withContext(Dispatchers.IO) {
                                                ChatgramMediaHelper.renderWallpaperCropToBase64(
                                                    source = target.bitmap,
                                                    viewportWidthPx = viewportSize.width.coerceAtLeast(720),
                                                    viewportHeightPx = viewportSize.height.coerceAtLeast(1200),
                                                    userScale = scale,
                                                    panOffsetX = offsetX,
                                                    panOffsetY = offsetY,
                                                    brightnessAdjust = brightnessAdjust
                                                )
                                            }
                                            isSaving = false
                                            encoded.onSuccess { b64 ->
                                                onApplyPhoto(b64, dimPercent.roundToInt().toLong().coerceIn(0L, 85L))
                                            }.onFailure {
                                                onError(it.localizedMessage ?: "Could not save wallpaper")
                                            }
                                        }
                                    }
                                }
                            },
                            enabled = !isSaving,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier
                                .weight(1.3f)
                                .height(48.dp)
                                .testTag("wallpaper_preview_set_button")
                        ) {
                            if (isSaving) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("Setting…")
                            } else {
                                Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Set Wallpaper")
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun NewChatBottomSheet(
    isBusy: Boolean,
    searchedProfile: PublicProfile?,
    searchError: String?,
    onLookupId: (String) -> Unit,
    onDismiss: () -> Unit,
    onStartDirectChat: (String) -> Unit,
    onCreateGroup: (String, String, Boolean) -> Unit,
    onJoinByCode: (String) -> Unit,
    onOpenSavedNotes: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var selectedMode by remember { mutableStateOf(0) }
    var handleInput by remember { mutableStateOf("") }
    var groupTitle by remember { mutableStateOf("") }
    var groupSubtitle by remember { mutableStateOf("") }
    var joinableByCode by remember { mutableStateOf(true) }
    var roomCodeInput by remember { mutableStateOf("") }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Start a conversation",
                style = MaterialTheme.typography.headlineSmall
            )

            SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                val labels = listOf("Find @ID", "New Group", "Join Code")
                labels.forEachIndexed { index, label ->
                    SegmentedButton(
                        selected = selectedMode == index,
                        onClick = { selectedMode = index },
                        shape = SegmentedButtonDefaults.itemShape(index = index, count = labels.size),
                        modifier = Modifier.testTag("new_chat_mode_$index")
                    ) {
                        Text(label, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                }
            }

            when (selectedMode) {
                0 -> {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = handleInput,
                            onValueChange = { handleInput = it },
                            label = { Text("Instagram-style @id") },
                            placeholder = { Text("Enter @id") },
                            leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("direct_handle_input")
                        )
                        Button(
                            onClick = { onLookupId(handleInput) },
                            enabled = !isBusy && handleInput.isNotBlank(),
                            modifier = Modifier
                                .height(54.dp)
                                .testTag("lookup_id_button")
                        ) {
                            Icon(Icons.Filled.Search, contentDescription = "Find ID")
                        }
                    }

                    if (!searchError.isNullOrBlank()) {
                        Text(
                            text = searchError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }

                    searchedProfile?.let { profile ->
                        val presence = formatInstagramPresence(profile)
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChatgramAvatar(
                                    emoji = profile.avatarEmoji,
                                    accentIndex = profile.accentIndex,
                                    size = 48.dp,
                                    showOnlineDot = presence.isLiveOnline,
                                    imageBase64 = profile.avatarImageBase64
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(profile.displayName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                    Text("@${profile.handle} · ${presence.label}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                                    if (profile.accountPrivacy == "private") {
                                        Row(verticalAlignment = Alignment.CenterVertically) {
                                            Icon(
                                                Icons.Filled.Lock,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.secondary,
                                                modifier = Modifier.size(13.dp)
                                            )
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text(
                                                "Private account · Request required",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.secondary
                                            )
                                        }
                                    }
                                }
                                Button(onClick = { onStartDirectChat(profile.handle) }) {
                                    Text(if (profile.accountPrivacy == "private") "Request" else "Message")
                                }
                            }
                        }
                    }

                    Button(
                        onClick = { onStartDirectChat(handleInput) },
                        enabled = !isBusy && handleInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("start_direct_chat_button")
                    ) {
                        Text("Message @${handleInput.trim().removePrefix("@").ifBlank { "id" }}")
                    }

                    OutlinedButton(
                        onClick = onOpenSavedNotes,
                        enabled = !isBusy,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("open_saved_notes_button")
                    ) {
                        Icon(Icons.Filled.Bookmark, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Open Saved Notes")
                    }
                }

                1 -> {
                    OutlinedTextField(
                        value = groupTitle,
                        onValueChange = { groupTitle = it.take(60) },
                        label = { Text("Group name") },
                        placeholder = { Text("Royal Squad") },
                        leadingIcon = { Icon(Icons.Filled.GroupAdd, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("group_title_input")
                    )
                    OutlinedTextField(
                        value = groupSubtitle,
                        onValueChange = { groupSubtitle = it.take(80) },
                        label = { Text("Topic (optional)") },
                        placeholder = { Text("Plans, memes & updates") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Allow joining by room code", style = MaterialTheme.typography.titleSmall)
                            Text(
                                "Anyone with the code can join",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Switch(checked = joinableByCode, onCheckedChange = { joinableByCode = it })
                    }
                    Button(
                        onClick = { onCreateGroup(groupTitle, groupSubtitle, joinableByCode) },
                        enabled = !isBusy && groupTitle.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("create_group_button")
                    ) {
                        Text("Create Group Room")
                    }
                }

                2 -> {
                    OutlinedTextField(
                        value = roomCodeInput,
                        onValueChange = { roomCodeInput = it },
                        label = { Text("Group Room Code") },
                        placeholder = { Text("e.g. cg-k7m2p4") },
                        leadingIcon = { Icon(Icons.Filled.Key, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("join_code_input")
                    )
                    Button(
                        onClick = { onJoinByCode(roomCodeInput) },
                        enabled = !isBusy && roomCodeInput.isNotBlank(),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("join_group_button")
                    ) {
                        Text("Join Room")
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun MomentComposerSheet(
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onPostMoment: (String, String, Long, String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var caption by remember { mutableStateOf("") }
    val moods = listOf("Building", "Chilling", "Coffee", "Music", "Travel", "Gaming")
    var selectedMood by remember { mutableStateOf(moods.first()) }
    var gradientIndex by remember { mutableLongStateOf(0L) }
    var photoBase64 by remember { mutableStateOf("") }
    var photoError by remember { mutableStateOf<String?>(null) }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ChatgramMediaHelper.compressImageUriToBase64(context, uri, maxDimension = 720)
                }
                res.onSuccess {
                    photoBase64 = it
                    photoError = null
                }.onFailure {
                    photoError = it.localizedMessage ?: "Could not load photo"
                }
            }
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Text(
                text = "Share a Moment",
                style = MaterialTheme.typography.headlineSmall
            )

            OutlinedTextField(
                value = caption,
                onValueChange = { caption = it.take(280) },
                label = { Text("What's your vibe right now?") },
                placeholder = { Text("Late night coding with filter coffee…") },
                minLines = 2,
                maxLines = 4,
                supportingText = { Text("${caption.length}/280") },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("moment_caption_input")
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedButton(
                    onClick = {
                        photoPicker.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(if (photoBase64.isBlank()) "Attach Photo" else "Change Photo")
                }
                if (photoBase64.isNotBlank()) {
                    IconButton(onClick = { photoBase64 = "" }) {
                        Icon(Icons.Filled.Close, contentDescription = "Remove photo")
                    }
                }
            }

            if (!photoError.isNullOrBlank()) {
                Text(photoError!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
            }

            val previewBitmap = remember(photoBase64) {
                if (photoBase64.isNotBlank()) ChatgramMediaHelper.decodeBase64ToImageBitmap(photoBase64) else null
            }
            if (previewBitmap != null) {
                Image(
                    bitmap = previewBitmap,
                    contentDescription = "Selected moment photo",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .clip(RoundedCornerShape(16.dp))
                )
            }

            Text("Mood", style = MaterialTheme.typography.titleSmall)
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                moods.forEach { mood ->
                    FilterChip(
                        selected = selectedMood == mood,
                        onClick = { selectedMood = mood },
                        label = { Text(mood) }
                    )
                }
            }

            Text("Card Backdrop", style = MaterialTheme.typography.titleSmall)
            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                AccentPalette.forEachIndexed { idx, pair ->
                    val isSelected = gradientIndex == idx.toLong()
                    Box(
                        modifier = Modifier
                            .size(48.dp)
                            .clip(CircleShape)
                            .clickable { gradientIndex = idx.toLong() }
                            .padding(if (isSelected) 2.dp else 6.dp)
                            .clip(CircleShape)
                            .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                            .then(
                                if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                else Modifier
                            )
                    )
                }
            }

            Button(
                onClick = { onPostMoment(caption, selectedMood, gradientIndex, photoBase64) },
                enabled = !isBusy && caption.isNotBlank(),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("post_moment_button")
            ) {
                Text("Post Moment")
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun MomentViewerDialog(
    moment: MomentPost,
    currentUserId: String,
    onDismiss: () -> Unit,
    onToggleLike: () -> Unit
) {
    val pair = AccentPalette[(moment.gradientIndex.toInt().coerceAtLeast(0)) % AccentPalette.size]
    val liked = currentUserId in moment.likedBy
    val photoBitmap = remember(moment.photoBase64) {
        if (moment.photoBase64.isNotBlank()) ChatgramMediaHelper.decodeBase64ToImageBitmap(moment.photoBase64) else null
    }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            shape = RoundedCornerShape(28.dp),
            tonalElevation = 8.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Box(
                modifier = Modifier
                    .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                    .padding(22.dp)
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(moment.authorEmoji, fontSize = 26.sp)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = moment.authorName,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = "@${moment.authorHandle} · ${formatRelativeTimestamp(moment.createdAt)}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White.copy(alpha = 0.85f)
                                )
                            }
                        }
                        IconButton(onClick = onDismiss) {
                            Icon(Icons.Filled.Close, contentDescription = "Close", tint = Color.White)
                        }
                    }

                    if (photoBitmap != null) {
                        Image(
                            bitmap = photoBitmap,
                            contentDescription = "Moment photo",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(220.dp)
                                .clip(RoundedCornerShape(18.dp))
                        )
                    }

                    Surface(
                        color = Color.White.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(20.dp)
                    ) {
                        Text(
                            text = moment.moodTag,
                            style = MaterialTheme.typography.labelMedium,
                            color = Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    Text(
                        text = moment.caption,
                        style = MaterialTheme.typography.headlineSmall,
                        color = Color.White
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            onClick = onToggleLike,
                            shape = CircleShape,
                            color = Color.White.copy(alpha = 0.22f)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = if (liked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                                    contentDescription = "Like moment",
                                    tint = if (liked) Color(0xFFFFD1DC) else Color.White,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "${moment.likedBy.size}",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = Color.White
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ForwardMessageSheet(
    currentUserId: String,
    chats: List<ChatRoom>,
    peerProfiles: Map<String, PublicProfile> = emptyMap(),
    onDismiss: () -> Unit,
    onForwardToChat: (ChatRoom) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text("Forward message to…", style = MaterialTheme.typography.headlineSmall)
            if (chats.isEmpty()) {
                Text("No conversations available.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 360.dp)
                ) {
                    items(chats, key = { it.id }) { target ->
                        val peerId = if (target.roomType == "direct" && target.participantIds.size == 2) {
                            target.participantIds.firstOrNull { it != currentUserId }
                        } else null
                        val peerHandle = peerId?.let { target.participantHandles[it] }.orEmpty()
                        val peerProfile = peerId?.let { peerProfiles[it] }
                            ?: peerHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
                        Surface(
                            onClick = { onForwardToChat(target) },
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = if (target.roomType == "group") "👥"
                                    else peerProfile?.avatarEmoji?.ifBlank { null } ?: "💬",
                                    fontSize = 20.sp
                                )
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = resolveChatTitle(target, currentUserId, peerProfile),
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    if (target.subtitle.isNotBlank()) {
                                        Text(
                                            text = target.subtitle,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun GroupMembersSheet(
    room: ChatRoom,
    currentUserId: String,
    peerProfiles: Map<String, PublicProfile> = emptyMap(),
    isBusy: Boolean,
    onDismiss: () -> Unit,
    onAddMember: (String) -> Unit,
    onRemoveMember: (String) -> Unit,
    onLeaveGroup: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val isCreator = room.createdBy == currentUserId
    var newHandle by remember { mutableStateOf("") }

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "${room.title} · ${room.participantIds.size} members",
                style = MaterialTheme.typography.headlineSmall
            )

            if (isCreator) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = newHandle,
                        onValueChange = {
                            newHandle = it.lowercase()
                                .filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' || ch == '@' }
                                .take(25)
                        },
                        label = { Text("Add member by @id") },
                        leadingIcon = { Icon(Icons.Filled.PersonAdd, contentDescription = null) },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            onAddMember(newHandle)
                            newHandle = ""
                        },
                        enabled = !isBusy && newHandle.removePrefix("@").length >= 3,
                        modifier = Modifier.height(52.dp)
                    ) {
                        Text("Add")
                    }
                }
            }

            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.heightIn(max = 300.dp)
            ) {
                items(room.participantIds, key = { it }) { uid ->
                    val fallbackHandle = room.participantHandles[uid].orEmpty()
                    val profile = peerProfiles[uid]
                        ?: fallbackHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
                    val name = profile?.displayName?.ifBlank { null }
                        ?: room.participantNames[uid]
                        ?: "Member"
                    val handle = profile?.handle?.ifBlank { null } ?: fallbackHandle
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (uid == room.createdBy) "👑 $name (Admin)" else name,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold
                                )
                                if (handle.isNotBlank()) {
                                    Text(
                                        text = "@$handle",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            if (isCreator && uid != currentUserId) {
                                IconButton(
                                    onClick = { onRemoveMember(uid) },
                                    enabled = !isBusy
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.DeleteOutline,
                                        contentDescription = "Remove member",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (!isCreator) {
                OutlinedButton(
                    onClick = onLeaveGroup,
                    enabled = !isBusy,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                ) {
                    Text("Leave Group", color = MaterialTheme.colorScheme.error)
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun PollComposerDialog(
    onDismiss: () -> Unit,
    onCreatePoll: (String, List<String>) -> Unit
) {
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    val validOptions = options.map { it.trim() }.filter { it.isNotBlank() }

    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Poll, contentDescription = null) },
        title = { Text("Create Poll") },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { question = it.take(160) },
                    label = { Text("Question") },
                    placeholder = { Text("Where should we meet tonight?") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_question_input")
                )
                options.forEachIndexed { index, value ->
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = value,
                            onValueChange = { options[index] = it.take(80) },
                            label = { Text("Option ${index + 1}") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("poll_option_input_$index")
                        )
                        if (options.size > 2) {
                            IconButton(onClick = { options.removeAt(index) }) {
                                Icon(Icons.Filled.Close, contentDescription = "Remove option")
                            }
                        }
                    }
                }
                if (options.size < 5) {
                    OutlinedButton(
                        onClick = { options.add("") },
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Add Option")
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreatePoll(question.trim(), validOptions) },
                enabled = question.isNotBlank() && validOptions.size >= 2,
                modifier = Modifier.testTag("submit_poll_button")
            ) {
                Text("Send Poll")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}

@Composable
fun DisappearingTimerDialog(
    currentHours: Long,
    onDismiss: () -> Unit,
    onSelectHours: (Long) -> Unit
) {
    val choices = listOf(
        0L to "Off (Keep forever)",
        24L to "24 Hours (Auto-expire)",
        168L to "7 Days (Auto-expire)"
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = { Icon(Icons.Filled.Timer, contentDescription = null) },
        title = { Text("Disappearing Messages") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = "New messages in this chat will disappear automatically after the selected time.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(6.dp))
                choices.forEach { (hours, label) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectHours(hours) }
                            .padding(horizontal = 6.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        RadioButton(
                            selected = currentHours == hours,
                            onClick = { onSelectHours(hours) }
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(label, style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StarredMessagesSheet(
    messages: List<ChatMessage>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onUnstar: (ChatMessage) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val starred = remember(messages, currentUserId) {
        messages.filter { currentUserId in it.starredBy }
    }
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Star, contentDescription = null, tint = Color(0xFFFACC15))
                Text("Starred Messages (${starred.size})", style = MaterialTheme.typography.headlineSmall)
            }
            if (starred.isEmpty()) {
                Text(
                    text = "Tap any message and select the Star icon to save important notes or quotes here.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.heightIn(max = 380.dp)
                ) {
                    items(starred, key = { it.id }) { msg ->
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "${msg.senderEmoji} ${msg.senderName} · ${formatRelativeTimestamp(msg.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = when (msg.messageType) {
                                            "image" -> "📷 ${msg.text}"
                                            "audio" -> "🎤 ${msg.text}"
                                            "file" -> "📎 ${msg.fileName.ifBlank { msg.text }}"
                                            "poll" -> "📊 Poll: ${msg.text}"
                                            else -> msg.text
                                        },
                                        style = MaterialTheme.typography.bodyMedium,
                                        maxLines = 3,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onUnstar(msg) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = "Remove star",
                                        tint = Color(0xFFFACC15)
                                    )
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AnnouncementsSheet(
    announcements: List<BroadcastAnnouncement>,
    isAdmin: Boolean,
    onDismiss: () -> Unit,
    onDelete: (String) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                Text("Admin Announcements (${announcements.size})", style = MaterialTheme.typography.headlineSmall)
            }
            if (announcements.isEmpty()) {
                Text(
                    text = "No announcements right now.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 12.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.heightIn(max = 400.dp)
                ) {
                    items(announcements, key = { it.id }) { item ->
                        val isUrgent = item.priority == "urgent"
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isUrgent) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.65f)
                            else MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                verticalAlignment = Alignment.Top
                            ) {
                                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (isUrgent) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = MaterialTheme.colorScheme.error
                                            ) {
                                                Text(
                                                    text = "URGENT",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onError,
                                                    fontWeight = FontWeight.Bold,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                                )
                                            }
                                        }
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                    Text(
                                        text = item.body,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                    Text(
                                        text = "By ${item.authorName.ifBlank { "Admin" }} · ${formatRelativeTimestamp(item.createdAt)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (isAdmin) {
                                    IconButton(onClick = { onDelete(item.id) }) {
                                        Icon(
                                            imageVector = Icons.Filled.DeleteOutline,
                                            contentDescription = "Delete announcement",
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

