package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.VerticalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DataSaverOn
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.Hd
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SmartDisplay
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import com.example.data.ChatRoom
import com.example.data.UiState
import com.example.media.ReelCategory
import com.example.media.YouTubeReelItem
import com.example.ui.theme.SyneBrandFamily
import kotlinx.coroutines.delay

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ReelsScreen(
    currentUserId: String,
    reelsState: UiState<List<YouTubeReelItem>>,
    selectedCategory: ReelCategory,
    searchQuery: String,
    isLoadingMore: Boolean,
    dataSaverEnabled: Boolean,
    likedReelIds: Set<String>,
    savedReelIds: Set<String>,
    chatsState: UiState<List<ChatRoom>>,
    onLoadIfNeeded: () -> Unit,
    onSelectCategory: (ReelCategory) -> Unit,
    onSearch: (String) -> Unit,
    onRefresh: () -> Unit,
    onLoadMore: () -> Unit,
    onToggleDataSaver: () -> Unit,
    onMarkSeen: (String) -> Unit,
    onToggleLike: (String) -> Unit,
    onToggleSave: (YouTubeReelItem) -> Unit,
    onShareToChat: (ChatRoom, YouTubeReelItem) -> Unit,
    onBack: () -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)
    val keyboard = LocalSoftwareKeyboardController.current

    LaunchedEffect(Unit) {
        onLoadIfNeeded()
    }

    var showSearchBar by remember { mutableStateOf(false) }
    var searchDraft by remember(searchQuery) { mutableStateOf(searchQuery) }
    var isMuted by remember { mutableStateOf(false) }
    var pausedReelId by remember { mutableStateOf<String?>(null) }
    var playingVideoId by remember { mutableStateOf<String?>(null) }
    var isFallbackWebMode by remember { mutableStateOf(false) }
    var sharingReel by remember { mutableStateOf<YouTubeReelItem?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF06080E))
    ) {
        when (reelsState) {
            is UiState.Loading -> {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        color = Color(0xFFFF3B6B),
                        strokeWidth = 2.8.dp,
                        modifier = Modifier.size(34.dp)
                    )
                    Text(
                        text = if (dataSaverEnabled) "Loading fresh Reels (Data Saver)…" else "Loading HD Reels…",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.85f)
                    )
                }
            }

            is UiState.Error -> {
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .padding(horizontal = 28.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.SmartDisplay,
                        contentDescription = null,
                        tint = Color(0xFFFF3B6B),
                        modifier = Modifier.size(48.dp)
                    )
                    Text(
                        text = "Could not load Reels",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Text(
                        text = reelsState.message,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.78f)
                    )
                    Button(
                        onClick = onRefresh,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color(0xFFFF3B6B),
                            contentColor = Color.White
                        ),
                        modifier = Modifier.testTag("reels_retry_button")
                    ) {
                        Text("Try Again")
                    }
                }
            }

            is UiState.Success -> {
                val reels = reelsState.data
                if (reels.isEmpty()) {
                    Column(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(horizontal = 28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            imageVector = if (selectedCategory == ReelCategory.SAVED) Icons.Filled.Bookmark else Icons.Filled.SmartDisplay,
                            contentDescription = null,
                            tint = Color.White.copy(alpha = 0.75f),
                            modifier = Modifier.size(48.dp)
                        )
                        Text(
                            text = if (selectedCategory == ReelCategory.SAVED) {
                                "No saved Reels yet"
                            } else {
                                "No Shorts found"
                            },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            text = if (selectedCategory == ReelCategory.SAVED) {
                                "Tap the Bookmark icon on any Reel to save it here."
                            } else {
                                "Try another category or search keyword."
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = Color.White.copy(alpha = 0.72f)
                        )
                        if (selectedCategory != ReelCategory.SAVED) {
                            OutlinedButton(
                                onClick = onRefresh,
                                colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White)
                            ) {
                                Text("Load Fresh Videos")
                            }
                        }
                    }
                } else {
                    val pagerState = rememberPagerState(pageCount = { reels.size })
                    val settledReel = reels.getOrNull(pagerState.settledPage)
                    val activeReel = reels.getOrNull(pagerState.currentPage)

                    LaunchedEffect(settledReel?.videoId) {
                        val id = settledReel?.videoId ?: return@LaunchedEffect
                        pausedReelId = null
                        if (playingVideoId != id) {
                            playingVideoId = null
                        }
                        onMarkSeen(id)
                    }

                    LaunchedEffect(pagerState.currentPage, reels.size) {
                        if (reels.isNotEmpty() && pagerState.currentPage >= reels.lastIndex - 2) {
                            onLoadMore()
                        }
                    }

                    // Single persistent warm WebView for instant Instagram-like switching and minimal data waste
                    val targetVideoId = settledReel?.videoId.orEmpty()
                    val isPaused = pausedReelId == targetVideoId || sharingReel != null
                    if (targetVideoId.isNotBlank()) {
                        PersistentYouTubeReelPlayer(
                            videoId = targetVideoId,
                            isMuted = isMuted,
                            isPaused = isPaused,
                            dataSaverEnabled = dataSaverEnabled,
                            onVideoPlaying = { readyId ->
                                if (readyId == targetVideoId) {
                                    playingVideoId = readyId
                                }
                            },
                            onFallbackModeChanged = { fallback ->
                                isFallbackWebMode = fallback
                            },
                            modifier = Modifier.fillMaxSize()
                        )
                    }

                    VerticalPager(
                        state = pagerState,
                        beyondViewportPageCount = if (dataSaverEnabled) 0 else 1,
                        key = { idx -> reels[idx].videoId },
                        modifier = Modifier
                            .fillMaxSize()
                            .testTag("reels_vertical_pager")
                    ) { pageIndex ->
                        val reel = reels[pageIndex]
                        val isCurrentAndSettled = pageIndex == pagerState.currentPage &&
                            !pagerState.isScrollInProgress &&
                            sharingReel == null
                        val isLiveVideoVisible = isCurrentAndSettled && playingVideoId == reel.videoId
                        val isBufferingThisReel = isCurrentAndSettled && playingVideoId != reel.videoId
                        val isLiked = reel.videoId in likedReelIds
                        val isSaved = reel.videoId in savedReelIds

                        ReelPageItem(
                            reel = reel,
                            isLiveVideoVisible = isLiveVideoVisible,
                            isBuffering = isBufferingThisReel,
                            isPaused = pausedReelId == reel.videoId,
                            isFallbackWebMode = isFallbackWebMode && isCurrentAndSettled,
                            isMuted = isMuted,
                            isLiked = isLiked,
                            isSaved = isSaved,
                            onTogglePause = {
                                pausedReelId = if (pausedReelId == reel.videoId) null else reel.videoId
                            },
                            onToggleMute = { isMuted = !isMuted },
                            onToggleLike = { onToggleLike(reel.videoId) },
                            onLikeIfNotLiked = {
                                if (!isLiked) onToggleLike(reel.videoId)
                            },
                            onToggleSave = { onToggleSave(reel) },
                            onShare = { sharingReel = reel }
                        )
                    }

                    if (isLoadingMore) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color.Black.copy(alpha = 0.65f),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                                .padding(bottom = 12.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(13.dp),
                                    strokeWidth = 2.dp,
                                    color = Color.White
                                )
                                Text(
                                    text = "Loading new Reels…",
                                    fontSize = 11.sp,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Slim Instagram-style buffering progress line at the very bottom
                    if (activeReel != null && playingVideoId != activeReel.videoId && !pagerState.isScrollInProgress) {
                        LinearProgressIndicator(
                            color = Color.White.copy(alpha = 0.9f),
                            trackColor = Color.White.copy(alpha = 0.18f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(2.dp)
                                .align(Alignment.BottomCenter)
                                .navigationBarsPadding()
                        )
                    }
                }
            }
        }

        // Compact floating Instagram-style top overlay (Back + Reels + HD/Saver pill + Search + Refresh + slim pills)
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .align(Alignment.TopCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Black.copy(alpha = 0.62f),
                            Color.Black.copy(alpha = 0.22f),
                            Color.Transparent
                        )
                    )
                )
                .statusBarsPadding()
                .padding(top = 2.dp, bottom = 6.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("reels_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Text(
                        text = "Reels",
                        fontFamily = SyneBrandFamily,
                        fontWeight = FontWeight.Bold,
                        fontSize = 19.sp,
                        color = Color.White
                    )
                    if (searchQuery.isNotBlank()) {
                        Spacer(modifier = Modifier.width(6.dp))
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = Color(0xFFFF3B6B).copy(alpha = 0.85f)
                        ) {
                            Text(
                                text = searchQuery,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = Color.White,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    // Quick 1-tap Data Saver / HD Quality toggle pill
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable { onToggleDataSaver() }
                            .padding(horizontal = 4.dp)
                            .testTag("reels_data_saver_toggle")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (dataSaverEnabled) Color(0xFF10B981).copy(alpha = 0.28f)
                            else Color.Black.copy(alpha = 0.48f),
                            border = BorderStroke(
                                width = 0.9.dp,
                                color = if (dataSaverEnabled) Color(0xFF34D399) else Color.White.copy(alpha = 0.42f)
                            )
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = if (dataSaverEnabled) Icons.Filled.DataSaverOn else Icons.Filled.Hd,
                                    contentDescription = if (dataSaverEnabled) "Data Saver ON" else "HD Quality ON",
                                    tint = if (dataSaverEnabled) Color(0xFF6EE7B7) else Color.White,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = if (dataSaverEnabled) "Saver" else "HD",
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    color = if (dataSaverEnabled) Color(0xFF6EE7B7) else Color.White
                                )
                            }
                        }
                    }

                    IconButton(
                        onClick = { showSearchBar = !showSearchBar },
                        modifier = Modifier.testTag("reels_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = "Search Reels",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                    IconButton(
                        onClick = onRefresh,
                        modifier = Modifier.testTag("reels_refresh_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Refresh,
                            contentDescription = "Load New Reels",
                            tint = Color.White,
                            modifier = Modifier.size(21.dp)
                        )
                    }
                }
            }

            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchDraft,
                    onValueChange = { searchDraft = it },
                    placeholder = {
                        Text(
                            "Search Shorts (Tamil, Comedy, Songs)…",
                            fontSize = 13.sp,
                            color = Color.White.copy(alpha = 0.65f)
                        )
                    },
                    singleLine = true,
                    leadingIcon = {
                        Icon(Icons.Filled.Search, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
                    },
                    trailingIcon = {
                        if (searchDraft.isNotBlank()) {
                            IconButton(
                                onClick = {
                                    searchDraft = ""
                                    onSearch("")
                                }
                            ) {
                                Icon(Icons.Filled.Close, contentDescription = "Clear search", tint = Color.White, modifier = Modifier.size(18.dp))
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = {
                            keyboard?.hide()
                            onSearch(searchDraft)
                            showSearchBar = false
                        }
                    ),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedBorderColor = Color(0xFFFF3B6B),
                        unfocusedBorderColor = Color.White.copy(alpha = 0.4f),
                        focusedContainerColor = Color.Black.copy(alpha = 0.55f),
                        unfocusedContainerColor = Color.Black.copy(alpha = 0.45f)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 4.dp)
                        .testTag("reels_search_input")
                )
            }

            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(ReelCategory.entries) { cat ->
                    val selected = selectedCategory == cat && searchQuery.isBlank()
                    val interaction = remember { MutableInteractionSource() }
                    Box(
                        contentAlignment = Alignment.Center,
                        modifier = Modifier
                            .heightIn(min = 48.dp)
                            .clickable(
                                interactionSource = interaction,
                                indication = null
                            ) {
                                searchDraft = ""
                                showSearchBar = false
                                onSelectCategory(cat)
                            }
                            .testTag("reels_cat_${cat.name.lowercase()}")
                    ) {
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) Color.White else Color.Black.copy(alpha = 0.42f),
                            border = BorderStroke(
                                width = 0.8.dp,
                                color = if (selected) Color.White else Color.White.copy(alpha = 0.28f)
                            )
                        ) {
                            Text(
                                text = cat.label,
                                fontSize = 11.5.sp,
                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                color = if (selected) Color.Black else Color.White.copy(alpha = 0.92f),
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 5.dp)
                            )
                        }
                    }
                }
            }
        }
    }

    sharingReel?.let { reel ->
        val chats = (chatsState as? UiState.Success)?.data
            ?.filter { it.requestStatus != "pending" }
            .orEmpty()
        ShareReelToChatSheet(
            currentUserId = currentUserId,
            reel = reel,
            chats = chats,
            onDismiss = { sharingReel = null },
            onSelectChat = { room ->
                onShareToChat(room, reel)
                sharingReel = null
                onNotify("Reel shared to ${resolveChatTitle(room, currentUserId)}")
            }
        )
    }
}

@Composable
private fun ReelPageItem(
    reel: YouTubeReelItem,
    isLiveVideoVisible: Boolean,
    isBuffering: Boolean,
    isPaused: Boolean,
    isFallbackWebMode: Boolean,
    isMuted: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    onTogglePause: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onLikeIfNotLiked: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit
) {
    var expandTitle by remember(reel.videoId) { mutableStateOf(false) }
    var showPauseIndicator by remember(reel.videoId) { mutableStateOf(false) }
    var heartBurstCounter by remember(reel.videoId) { mutableStateOf(0) }

    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }
    val backdropAlpha by animateFloatAsState(
        targetValue = if (isLiveVideoVisible) 0f else 1f,
        animationSpec = tween(durationMillis = 180),
        label = "reel_thumb_fade"
    )

    LaunchedEffect(heartBurstCounter) {
        if (heartBurstCounter > 0) {
            heartScale.snapTo(0.4f)
            heartAlpha.snapTo(1f)
            heartScale.animateTo(
                targetValue = 1.25f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMedium
                )
            )
            delay(320L)
            heartAlpha.animateTo(0f)
        }
    }

    LaunchedEffect(showPauseIndicator, isPaused) {
        if (showPauseIndicator && !isPaused) {
            delay(650L)
            showPauseIndicator = false
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // High-res thumbnail backdrop (fades smoothly to reveal underlying WebView once video starts playing)
        if (backdropAlpha > 0.01f) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(backdropAlpha)
                    .background(Color(0xFF06080E))
            ) {
                AsyncImage(
                    model = reel.thumbnailUrl,
                    contentDescription = reel.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // Gesture layer (Single tap = pause/play, Double tap = heart burst like)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(reel.videoId, isFallbackWebMode) {
                    detectTapGestures(
                        onTap = {
                            onTogglePause()
                            showPauseIndicator = true
                        },
                        onDoubleTap = {
                            onLikeIfNotLiked()
                            heartBurstCounter += 1
                        }
                    )
                }
        )

        // Bottom gradient scrim for crisp readable creator & title text
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            Color.Transparent,
                            Color.Black.copy(alpha = 0.52f),
                            Color.Black.copy(alpha = 0.86f)
                        )
                    )
                )
        )

        // Center pause / play indicator (keep buffering unobstructed in center; slim bar runs at bottom)
        if (isPaused || showPauseIndicator) {
            Surface(
                shape = CircleShape,
                color = Color.Black.copy(alpha = 0.55f),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(62.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (isPaused) Icons.Filled.PlayArrow else Icons.Filled.Pause,
                        contentDescription = if (isPaused) "Paused" else "Playing",
                        tint = Color.White,
                        modifier = Modifier.size(32.dp)
                    )
                }
            }
        } else if (isBuffering && backdropAlpha > 0.5f) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.8f),
                strokeWidth = 2.4.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(30.dp)
            )
        }

        // Double-tap animated heart burst
        if (heartAlpha.value > 0.01f) {
            Icon(
                imageVector = Icons.Filled.Favorite,
                contentDescription = null,
                tint = Color(0xFFFF3B6B),
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(100.dp)
                    .scale(heartScale.value)
                    .alpha(heartAlpha.value)
            )
        }

        // Right-side sleek Instagram-style vertical action rail
        Column(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .navigationBarsPadding()
                .padding(end = 6.dp, bottom = 14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            ReelActionButton(
                icon = if (isLiked) Icons.Filled.Favorite else Icons.Outlined.FavoriteBorder,
                label = reel.formattedLikes.ifBlank { if (isLiked) "Liked" else "Like" },
                tint = if (isLiked) Color(0xFFFF3B6B) else Color.White,
                onClick = onToggleLike,
                testTag = "reel_like_${reel.videoId}"
            )
            ReelActionButton(
                icon = Icons.AutoMirrored.Filled.Send,
                label = "Share",
                tint = Color.White,
                onClick = onShare,
                testTag = "reel_share_${reel.videoId}"
            )
            ReelActionButton(
                icon = if (isSaved) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                label = if (isSaved) "Saved" else "Save",
                tint = if (isSaved) Color(0xFFFACC15) else Color.White,
                onClick = onToggleSave,
                testTag = "reel_save_${reel.videoId}"
            )
            ReelActionButton(
                icon = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                label = if (isMuted) "Muted" else "Sound",
                tint = Color.White,
                onClick = onToggleMute,
                testTag = "reel_mute_${reel.videoId}"
            )
        }

        // Bottom-left compact creator + caption overlay
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .navigationBarsPadding()
                .fillMaxWidth(0.76f)
                .padding(start = 14.dp, bottom = 16.dp),
            verticalArrangement = Arrangement.spacedBy(5.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(28.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.linearGradient(
                                listOf(Color(0xFFFF3B6B), Color(0xFFFF8A00))
                            )
                        )
                        .border(1.dp, Color.White.copy(alpha = 0.85f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = reel.channelTitle.trim().take(1).uppercase().ifBlank { "Y" },
                        color = Color.White,
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
                Text(
                    text = "@${reel.channelTitle}",
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = reel.title,
                fontSize = 12.5.sp,
                lineHeight = 16.sp,
                color = Color.White.copy(alpha = 0.94f),
                maxLines = if (expandTitle) 4 else 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.clickable { expandTitle = !expandTitle }
            )

            val metaLine = buildString {
                if (reel.formattedViews.isNotBlank()) {
                    append("${reel.formattedViews} views")
                }
                if (reel.durationSeconds > 0) {
                    if (isNotEmpty()) append(" · ")
                    append(reel.formattedDuration)
                }
            }
            if (metaLine.isNotBlank()) {
                Text(
                    text = metaLine,
                    fontSize = 11.sp,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        }
    }
}

@Composable
private fun ReelActionButton(
    icon: ImageVector,
    label: String,
    tint: Color,
    onClick: () -> Unit,
    testTag: String
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        IconButton(
            onClick = onClick,
            modifier = Modifier.testTag(testTag)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = label,
                tint = tint,
                modifier = Modifier.size(24.dp)
            )
        }
        Text(
            text = label,
            fontSize = 11.sp,
            color = Color.White.copy(alpha = 0.92f),
            fontWeight = FontWeight.Medium
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareReelToChatSheet(
    currentUserId: String,
    reel: YouTubeReelItem,
    chats: List<ChatRoom>,
    onDismiss: () -> Unit,
    onSelectChat: (ChatRoom) -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Send Reel to Chat",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    AsyncImage(
                        model = reel.thumbnailUrl,
                        contentDescription = reel.title,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .size(48.dp)
                            .clip(RoundedCornerShape(10.dp))
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = reel.title,
                            style = MaterialTheme.typography.labelLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = reel.channelTitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            if (chats.isEmpty()) {
                Text(
                    text = "No active chats yet. Start a conversation first!",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.height(280.dp)
                ) {
                    items(chats, key = { it.id }) { room ->
                        val title = resolveChatTitle(room, currentUserId)
                        Surface(
                            onClick = { onSelectChat(room) },
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = title,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = if (room.roomType == "group") "Group" else "Direct chat",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send to $title",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
        }
    }
}

@Composable
fun YouTubeReelPlayerDialog(
    videoId: String,
    title: String = "Shared Reel",
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    var isMuted by remember(videoId) { mutableStateOf(false) }
    var isPaused by remember(videoId) { mutableStateOf(false) }
    var isReady by remember(videoId) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            AsyncImage(
                model = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                contentDescription = title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )

            PersistentYouTubeReelPlayer(
                videoId = videoId,
                isMuted = isMuted,
                isPaused = isPaused,
                dataSaverEnabled = false,
                onVideoPlaying = { isReady = true },
                onFallbackModeChanged = {},
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isReady) 1f else 0.01f)
            )

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(videoId) {
                        detectTapGestures(onTap = { isPaused = !isPaused })
                    }
            )

            if (!isReady) {
                CircularProgressIndicator(
                    color = Color.White,
                    modifier = Modifier.align(Alignment.Center)
                )
            } else if (isPaused) {
                Surface(
                    shape = CircleShape,
                    color = Color.Black.copy(alpha = 0.6f),
                    modifier = Modifier
                        .align(Alignment.Center)
                        .size(64.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = "Resume",
                            tint = Color.White,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = Color.White,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Row {
                    IconButton(onClick = { isMuted = !isMuted }) {
                        Icon(
                            imageVector = if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                            contentDescription = if (isMuted) "Unmute" else "Mute",
                            tint = Color.White
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                context.startActivity(
                                    Intent(Intent.ACTION_VIEW, Uri.parse("https://www.youtube.com/shorts/$videoId"))
                                )
                            }
                        }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.OpenInNew,
                            contentDescription = "Open in YouTube",
                            tint = Color.White
                        )
                    }
                    IconButton(onClick = onDismiss) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = "Close",
                            tint = Color.White
                        )
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun PersistentYouTubeReelPlayer(
    videoId: String,
    isMuted: Boolean,
    isPaused: Boolean,
    dataSaverEnabled: Boolean,
    onVideoPlaying: (String) -> Unit,
    onFallbackModeChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val safeId = remember(videoId) { videoId.replace(Regex("[^A-Za-z0-9_-]"), "") }
    val qualityPref = if (dataSaverEnabled) "large" else "hd1080"
    val embedOrigin = "https://chato-app.web.app"

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var hostPaused by remember { mutableStateOf(false) }
    var useMobileWebFallback by remember { mutableStateOf(false) }
    var hasEmbedActivity by remember(safeId) { mutableStateOf(false) }
    var hasStartedPlayback by remember(safeId) { mutableStateOf(false) }
    var currentTargetId by remember { mutableStateOf(safeId) }

    val latestMutedState = rememberUpdatedState(isMuted)
    val latestPausedState = rememberUpdatedState(isPaused || hostPaused)

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_PAUSE, Lifecycle.Event.ON_STOP -> {
                    hostPaused = true
                    webViewRef?.evaluateJavascript("if(window.chatoSetPaused){chatoSetPaused(true);}", null)
                    webViewRef?.onPause()
                }
                Lifecycle.Event.ON_RESUME -> {
                    hostPaused = false
                    webViewRef?.onResume()
                    if (!isPaused) {
                        webViewRef?.evaluateJavascript("if(window.chatoSetPaused){chatoSetPaused(false);}", null)
                    }
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    // Switch active video on the already-warm WebView without tearing down or redownloading YouTube JS
    LaunchedEffect(safeId) {
        currentTargetId = safeId
        hasStartedPlayback = false
        hasEmbedActivity = false
        val wv = webViewRef ?: return@LaunchedEffect
        if (useMobileWebFallback) {
            useMobileWebFallback = false
            onFallbackModeChanged(false)
            wv.loadDataWithBaseURL(
                embedOrigin,
                buildYouTubeEmbedHtml(safeId, qualityPref, isMuted, embedOrigin),
                "text/html",
                "utf-8",
                embedOrigin
            )
        } else {
            val shouldPause = isPaused || hostPaused
            wv.evaluateJavascript(
                "if(window.chatoLoadVideo){chatoLoadVideo('$safeId','$qualityPref',$isMuted,$shouldPause);}",
                null
            )
        }
    }

    // Safe fallback timer: only falls back if IFrame never starts buffering/playing
    LaunchedEffect(safeId, useMobileWebFallback) {
        if (!useMobileWebFallback && safeId.isNotBlank()) {
            delay(6500L)
            if (!hasStartedPlayback && !useMobileWebFallback && !hasEmbedActivity) {
                useMobileWebFallback = true
                onFallbackModeChanged(true)
                webViewRef?.loadUrl("https://m.youtube.com/shorts/$safeId")
            } else if (!hasStartedPlayback && !useMobileWebFallback) {
                delay(4500L)
                if (!hasStartedPlayback && !useMobileWebFallback) {
                    useMobileWebFallback = true
                    onFallbackModeChanged(true)
                    webViewRef?.loadUrl("https://m.youtube.com/shorts/$safeId")
                }
            }
        }
    }

    LaunchedEffect(qualityPref) {
        webViewRef?.evaluateJavascript(
            "if(window.chatoSetQuality){chatoSetQuality('$qualityPref');}",
            null
        )
    }

    LaunchedEffect(isMuted, useMobileWebFallback) {
        val mStr = if (isMuted) "true" else "false"
        webViewRef?.evaluateJavascript(
            "if(window.chatoSetMuted){chatoSetMuted($mStr);}" +
                "else{document.querySelectorAll('video').forEach(function(v){v.muted=$mStr;});}",
            null
        )
    }

    LaunchedEffect(isPaused, hostPaused, useMobileWebFallback) {
        val shouldPause = isPaused || hostPaused
        val pStr = if (shouldPause) "true" else "false"
        webViewRef?.evaluateJavascript(
            "if(window.chatoSetPaused){chatoSetPaused($pStr);}" +
                "else{document.querySelectorAll('video').forEach(function(v){if($pStr)v.pause();else v.play().catch(function(){});});}",
            null
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                wv.loadUrl("about:blank")
                wv.stopLoading()
                wv.destroy()
            }
            webViewRef = null
        }
    }

    val initialHtml = remember {
        buildYouTubeEmbedHtml(safeId, qualityPref, isMuted, embedOrigin)
    }

    AndroidView(
        factory = {
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                setLayerType(android.view.View.LAYER_TYPE_HARDWARE, null)
                isFocusable = false
                isFocusableInTouchMode = false
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mediaPlaybackRequiresUserGesture = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString = userAgentString.replace("; wv", "")
                }
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url ?: return true
                        val scheme = url.scheme.orEmpty().lowercase()
                        if (scheme != "http" && scheme != "https") {
                            return true
                        }
                        val host = url.host.orEmpty().lowercase()
                        val allowInApp = host.contains("youtube.com") ||
                            host.contains("youtu.be") ||
                            host.contains("googlevideo.com") ||
                            host.contains("ytimg.com") ||
                            host.contains("chato-app.web.app")
                        return !allowInApp
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url?.contains("m.youtube.com/shorts") == true) {
                            val targetForPage = currentTargetId
                            val cleanCssAndPlayJs = """
                                (function(){
                                  window.__chatoTargetId = '$targetForPage';
                                  window.__chatoReportedId = '';
                                  window.__chatoMuted = ${if (latestMutedState.value) "true" else "false"};
                                  window.__chatoPaused = ${if (latestPausedState.value) "true" else "false"};
                                  if (!document.getElementById('chato-shorts-css')) {
                                    var st = document.createElement('style');
                                    st.id = 'chato-shorts-css';
                                    st.innerHTML = 'ytm-mobile-topbar-renderer,ytm-pivot-bar-renderer,#header-bar,.mobile-topbar-header,ytm-upsell-dialog-renderer,ytm-bottom-sheet-renderer,.open-app-button,ytm-reel-action-bar-view-model,.reel-player-header,ytm-reel-player-overlay-renderer .reel-player-header,ytm-reel-metapanel-view-model,reel-action-bar-view-model{display:none!important;visibility:hidden!important;} html,body{background:#000!important;overflow:hidden!important;} video{width:100vw!important;height:100vh!important;object-fit:cover!important;visibility:visible!important;opacity:1!important;}';
                                    document.head.appendChild(st);
                                  }
                                  window.chatoSetMuted = function(m) {
                                    window.__chatoMuted = !!m;
                                    document.querySelectorAll('video').forEach(function(v){v.muted=!!m;});
                                  };
                                  window.chatoSetPaused = function(p) {
                                    window.__chatoPaused = !!p;
                                    document.querySelectorAll('video').forEach(function(v){if(p)v.pause();else v.play().catch(function(){});});
                                  };
                                  function notifyReadyIfPlaying(v) {
                                    if (!v || window.__chatoReportedId === window.__chatoTargetId) return;
                                    if (!v.paused && v.videoWidth > 0 && (v.readyState >= 2 || v.currentTime > 0.02)) {
                                      window.__chatoReportedId = window.__chatoTargetId;
                                      if (window.ChatoBridge) {
                                        window.ChatoBridge.onPlaying(window.__chatoTargetId);
                                      }
                                    }
                                  }
                                  function bindVideos() {
                                    var vids = document.querySelectorAll('video');
                                    vids.forEach(function(v){
                                      v.loop = true;
                                      v.muted = window.__chatoMuted;
                                      if (!v.dataset.chatoBound) {
                                        v.dataset.chatoBound = '1';
                                        v.addEventListener('playing', function(){ notifyReadyIfPlaying(v); });
                                        v.addEventListener('timeupdate', function(){ notifyReadyIfPlaying(v); });
                                        v.addEventListener('loadeddata', function(){ notifyReadyIfPlaying(v); });
                                      }
                                      if (!window.__chatoPaused && v.paused) {
                                        v.play().catch(function(){});
                                      }
                                      notifyReadyIfPlaying(v);
                                    });
                                  }
                                  bindVideos();
                                  var attempts = 0;
                                  var timer = setInterval(function(){
                                    attempts++;
                                    bindVideos();
                                    if (window.__chatoReportedId === window.__chatoTargetId || attempts > 120) {
                                      clearInterval(timer);
                                    }
                                  }, 250);
                                })();
                            """.trimIndent()
                            view?.evaluateJavascript(cleanCssAndPlayJs, null)
                        }
                    }
                }
                addJavascriptInterface(
                    object {
                        @JavascriptInterface
                        fun onEmbedReady() {
                            post { hasEmbedActivity = true }
                        }

                        @JavascriptInterface
                        fun onBuffering(vid: String) {
                            post {
                                if (vid == currentTargetId) {
                                    hasEmbedActivity = true
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onPlaying(vid: String) {
                            post {
                                if (vid == currentTargetId) {
                                    hasStartedPlayback = true
                                    onVideoPlaying(vid)
                                }
                            }
                        }

                        @JavascriptInterface
                        fun onEmbedError(vid: String, code: Int) {
                            post {
                                if (vid == currentTargetId && !useMobileWebFallback) {
                                    useMobileWebFallback = true
                                    onFallbackModeChanged(true)
                                    loadUrl("https://m.youtube.com/shorts/$currentTargetId")
                                }
                            }
                        }
                    },
                    "ChatoBridge"
                )
                loadDataWithBaseURL(embedOrigin, initialHtml, "text/html", "utf-8", embedOrigin)
                webViewRef = this
            }
        },
        modifier = modifier
    )
}

private fun buildYouTubeEmbedHtml(
    initialVideoId: String,
    qualityPref: String,
    isMuted: Boolean,
    embedOrigin: String
): String {
    val initialMute = if (isMuted) 1 else 0
    return """
    <!DOCTYPE html>
    <html>
    <head>
      <meta name="viewport" content="width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no">
      <style>
        * { margin: 0; padding: 0; box-sizing: border-box; }
        html, body { width: 100%; height: 100%; background: #000; overflow: hidden; }
        #player { position: fixed; inset: 0; width: 100vw; height: 100vh; pointer-events: none; }
      </style>
    </head>
    <body>
      <div id="player"></div>
      <script src="https://www.youtube.com/iframe_api"></script>
      <script>
        var player = null;
        var playerReady = false;
        var initialVideoId = '$initialVideoId';
        var chatoTargetVideoId = '$initialVideoId';
        var chatoQualityPref = '$qualityPref';
        var chatoDesiredMuted = ${if (isMuted) "true" else "false"};
        var chatoDesiredPaused = false;

        function applyQuality(target) {
          if (!target) return;
          if (typeof target.setPlaybackQuality === 'function') {
            target.setPlaybackQuality(chatoQualityPref);
          }
          if (typeof target.setPlaybackQualityRange === 'function') {
            if (chatoQualityPref === 'hd1080') {
              target.setPlaybackQualityRange('hd720', 'hd1080');
            } else {
              target.setPlaybackQualityRange('medium', 'large');
            }
          }
        }

        function onYouTubeIframeAPIReady() {
          player = new YT.Player('player', {
            videoId: initialVideoId,
            width: '100%',
            height: '100%',
            playerVars: {
              autoplay: 1,
              playsinline: 1,
              controls: 0,
              rel: 0,
              modestbranding: 1,
              loop: 1,
              playlist: initialVideoId,
              mute: $initialMute,
              fs: 0,
              iv_load_policy: 3,
              vq: chatoQualityPref,
              enablejsapi: 1,
              origin: '$embedOrigin'
            },
            events: {
              onReady: function(e) {
                playerReady = true;
                if (window.ChatoBridge) window.ChatoBridge.onEmbedReady();
                if (chatoDesiredMuted) e.target.mute(); else e.target.unMute();
                applyQuality(e.target);
                if (chatoTargetVideoId && chatoTargetVideoId !== initialVideoId) {
                  e.target.loadVideoById({ videoId: chatoTargetVideoId, suggestedQuality: chatoQualityPref });
                } else if (!chatoDesiredPaused) {
                  e.target.playVideo();
                }
              },
              onStateChange: function(e) {
                if (e.data === 3 && window.ChatoBridge) {
                  window.ChatoBridge.onBuffering(chatoTargetVideoId);
                } else if (e.data === 1) {
                  applyQuality(e.target);
                  if (window.ChatoBridge) window.ChatoBridge.onPlaying(chatoTargetVideoId);
                } else if (e.data === 0 && !chatoDesiredPaused) {
                  e.target.seekTo(0);
                  e.target.playVideo();
                }
              },
              onError: function(e) {
                if (window.ChatoBridge) {
                  window.ChatoBridge.onEmbedError(chatoTargetVideoId, e.data || -1);
                }
              }
            }
          });
        }

        window.chatoLoadVideo = function(vid, quality, muted, paused) {
          chatoTargetVideoId = vid;
          chatoQualityPref = quality || chatoQualityPref;
          chatoDesiredMuted = !!muted;
          chatoDesiredPaused = !!paused;
          if (playerReady && player && typeof player.loadVideoById === 'function') {
            if (chatoDesiredMuted) player.mute(); else player.unMute();
            player.loadVideoById({ videoId: vid, suggestedQuality: chatoQualityPref });
            applyQuality(player);
            if (chatoDesiredPaused && typeof player.pauseVideo === 'function') {
              player.pauseVideo();
            }
          }
        };

        window.chatoSetQuality = function(q) {
          chatoQualityPref = q || 'hd1080';
          if (playerReady && player) applyQuality(player);
        };

        window.chatoSetMuted = function(m) {
          chatoDesiredMuted = !!m;
          if (playerReady && player && typeof player.mute === 'function') {
            if (chatoDesiredMuted) player.mute(); else player.unMute();
          }
        };

        window.chatoSetPaused = function(p) {
          chatoDesiredPaused = !!p;
          if (playerReady && player && typeof player.pauseVideo === 'function') {
            if (chatoDesiredPaused) player.pauseVideo(); else player.playVideo();
          }
        };
      </script>
    </body>
    </html>
    """.trimIndent()
}
