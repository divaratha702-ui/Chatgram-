package com.example.ui

import android.annotation.SuppressLint
import android.content.Intent
import android.net.Uri
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.key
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
    var sharingReel by remember { mutableStateOf<YouTubeReelItem?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF06080E))
    ) {
        when (reelsState) {
            is UiState.Loading -> {
                var showSlowRetry by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) {
                    delay(5_000L)
                    showSlowRetry = true
                }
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
                    if (showSlowRetry) {
                        OutlinedButton(
                            onClick = onRefresh,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.35f))
                        ) {
                            Text("Retry", fontSize = 12.sp)
                        }
                    }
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

                    val listSignature = remember(reels) { reels.take(3).joinToString(",") { it.videoId } }
                    LaunchedEffect(listSignature) {
                        if (pagerState.currentPage != 0) {
                            pagerState.scrollToPage(0)
                        }
                    }

                    LaunchedEffect(settledReel?.videoId) {
                        val id = settledReel?.videoId ?: return@LaunchedEffect
                        onMarkSeen(id)
                    }

                    LaunchedEffect(pagerState.currentPage, reels.size) {
                        if (reels.isNotEmpty() && pagerState.currentPage >= reels.lastIndex - 2) {
                            onLoadMore()
                        }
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
                        val isActivePage = pagerState.settledPage == pageIndex && sharingReel == null
                        val isLiked = reel.videoId in likedReelIds
                        val isSaved = reel.videoId in savedReelIds

                        ReelPageItem(
                            reel = reel,
                            isActivePage = isActivePage,
                            isMuted = isMuted,
                            dataSaverEnabled = dataSaverEnabled,
                            isLiked = isLiked,
                            isSaved = isSaved,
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
    isActivePage: Boolean,
    isMuted: Boolean,
    dataSaverEnabled: Boolean,
    isLiked: Boolean,
    isSaved: Boolean,
    onToggleMute: () -> Unit,
    onToggleLike: () -> Unit,
    onLikeIfNotLiked: () -> Unit,
    onToggleSave: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    var isPaused by remember(reel.videoId) { mutableStateOf(false) }
    var isVideoReady by remember(reel.videoId) { mutableStateOf(false) }
    var pageLoaded by remember(reel.videoId) { mutableStateOf(false) }
    var forceRevealPlayer by remember(reel.videoId) { mutableStateOf(false) }
    var manualPlayKick by remember(reel.videoId) { mutableStateOf(0) }
    var loadError by remember(reel.videoId) { mutableStateOf<String?>(null) }
    var isTimedOut by remember(reel.videoId) { mutableStateOf(false) }
    var reloadKey by remember(reel.videoId) { mutableStateOf(0) }
    var expandTitle by remember(reel.videoId) { mutableStateOf(false) }
    var showPauseIndicator by remember(reel.videoId) { mutableStateOf(false) }
    var heartBurstCounter by remember(reel.videoId) { mutableStateOf(0) }

    val heartScale = remember { Animatable(0f) }
    val heartAlpha = remember { Animatable(0f) }

    LaunchedEffect(isActivePage) {
        if (!isActivePage) {
            isPaused = false
            isVideoReady = false
            pageLoaded = false
            forceRevealPlayer = false
            loadError = null
            isTimedOut = false
        }
    }

    LaunchedEffect(isActivePage, pageLoaded, isVideoReady, loadError) {
        if (isActivePage && pageLoaded && !isVideoReady && loadError == null) {
            delay(2_200L)
            forceRevealPlayer = true
        }
    }

    LaunchedEffect(isActivePage, reel.videoId, reloadKey, pageLoaded, isVideoReady, loadError) {
        if (isActivePage && !pageLoaded && !isVideoReady && loadError == null) {
            isTimedOut = false
            delay(8_500L)
            if (!pageLoaded && !isVideoReady && loadError == null) {
                isTimedOut = true
            }
        }
    }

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

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xFF06080E))
    ) {
        // Active YouTube player directly at full alpha (never clipped by Modifier.alpha)
        if (isActivePage) {
            key(reel.videoId, reloadKey) {
                YouTubeReelWebView(
                    videoId = reel.videoId,
                    isMuted = isMuted,
                    isPaused = isPaused,
                    dataSaverEnabled = dataSaverEnabled,
                    playKick = manualPlayKick,
                    onPageLoaded = { pageLoaded = true },
                    onVideoPlaying = {
                        loadError = null
                        isTimedOut = false
                        pageLoaded = true
                        isVideoReady = true
                    },
                    onLoadError = { message ->
                        if (!isVideoReady) {
                            loadError = message
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        // High-res thumbnail covers the player cleanly only until playback starts or page finishes settling
        if (!isActivePage || (!isVideoReady && !forceRevealPlayer)) {
            AsyncImage(
                model = reel.thumbnailUrl,
                contentDescription = reel.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Gesture layer (Single tap = kick play if still loading else pause/play, Double tap = heart burst like)
        Box(
            modifier = Modifier
                .fillMaxSize()
                .pointerInput(reel.videoId) {
                    detectTapGestures(
                        onTap = {
                            if (!isVideoReady) {
                                isPaused = false
                                manualPlayKick += 1
                            } else {
                                isPaused = !isPaused
                                showPauseIndicator = true
                            }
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

        // Buffering indicator, retry pill on stall/error, or Pause/Play overlay
        if (isActivePage && !isVideoReady && (loadError != null || isTimedOut)) {
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = Color.Black.copy(alpha = 0.78f),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.2f)),
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(horizontal = 24.dp)
            ) {
                Column(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 14.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = if (loadError != null) "Network slow or unreachable" else "Video taking too long to start",
                        color = Color.White,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Button(
                            onClick = {
                                loadError = null
                                isTimedOut = false
                                pageLoaded = false
                                forceRevealPlayer = false
                                isVideoReady = false
                                reloadKey += 1
                            },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = Color(0xFFFF3B6B),
                                contentColor = Color.White
                            ),
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            modifier = Modifier.testTag("reel_retry_${reel.videoId}")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Refresh,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Retry", fontSize = 12.5.sp)
                        }
                        OutlinedButton(
                            onClick = {
                                runCatching {
                                    context.startActivity(
                                        Intent(Intent.ACTION_VIEW, Uri.parse(reel.shortsUrl))
                                    )
                                }
                            },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = Color.White),
                            border = BorderStroke(1.dp, Color.White.copy(alpha = 0.45f)),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.OpenInNew,
                                contentDescription = null,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("YouTube", fontSize = 12.5.sp)
                        }
                    }
                }
            }
        } else if (isActivePage && !isVideoReady && !forceRevealPlayer) {
            CircularProgressIndicator(
                color = Color.White.copy(alpha = 0.85f),
                strokeWidth = 2.4.dp,
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(32.dp)
            )
            LinearProgressIndicator(
                color = Color.White.copy(alpha = 0.9f),
                trackColor = Color.White.copy(alpha = 0.18f),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.dp)
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
            )
        } else if (isPaused || showPauseIndicator) {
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
            YouTubeReelWebView(
                videoId = videoId,
                isMuted = isMuted,
                isPaused = isPaused,
                dataSaverEnabled = false,
                playKick = 0,
                onPageLoaded = {},
                onVideoPlaying = { isReady = true },
                onLoadError = {},
                modifier = Modifier.fillMaxSize()
            )

            if (!isReady) {
                AsyncImage(
                    model = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    contentDescription = title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }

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
private fun YouTubeReelWebView(
    videoId: String,
    isMuted: Boolean,
    isPaused: Boolean,
    dataSaverEnabled: Boolean,
    playKick: Int,
    onPageLoaded: () -> Unit,
    onVideoPlaying: () -> Unit,
    onLoadError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val safeId = remember(videoId) { videoId.replace(Regex("[^A-Za-z0-9_-]"), "") }
    val qualityPref = if (dataSaverEnabled) "large" else "hd1080"

    var webViewRef by remember(videoId) { mutableStateOf<WebView?>(null) }
    var hostPaused by remember(videoId) { mutableStateOf(false) }

    val latestMutedState = rememberUpdatedState(isMuted)
    val latestPausedState = rememberUpdatedState(isPaused || hostPaused)
    val latestQualityState = rememberUpdatedState(qualityPref)

    DisposableEffect(lifecycleOwner, videoId) {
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

    LaunchedEffect(playKick, videoId) {
        if (playKick > 0) {
            webViewRef?.evaluateJavascript(
                "if(window.chatoKickPlay){chatoKickPlay();}else if(window.chatoSetPaused){chatoSetPaused(false);}",
                null
            )
        }
    }

    LaunchedEffect(qualityPref, videoId) {
        webViewRef?.evaluateJavascript(
            "if(window.chatoSetQuality){chatoSetQuality('$qualityPref');}",
            null
        )
    }

    LaunchedEffect(isMuted, videoId) {
        val mStr = if (isMuted) "true" else "false"
        webViewRef?.evaluateJavascript(
            "if(window.chatoSetMuted){chatoSetMuted($mStr);}" +
                "else{document.querySelectorAll('video').forEach(function(v){v.muted=$mStr;});}",
            null
        )
    }

    LaunchedEffect(isPaused, hostPaused, videoId) {
        val shouldPause = isPaused || hostPaused
        val pStr = if (shouldPause) "true" else "false"
        webViewRef?.evaluateJavascript(
            "if(window.chatoSetPaused){chatoSetPaused($pStr);}" +
                "else{document.querySelectorAll('video').forEach(function(v){if($pStr)v.pause();else v.play().catch(function(){});});}",
            null
        )
    }

    DisposableEffect(videoId) {
        onDispose {
            webViewRef?.let { wv ->
                wv.loadUrl("about:blank")
                wv.stopLoading()
                wv.destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        factory = {
            WebView(context).apply {
                setBackgroundColor(android.graphics.Color.BLACK)
                CookieManager.getInstance().setAcceptCookie(true)
                CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    cacheMode = WebSettings.LOAD_DEFAULT
                    mediaPlaybackRequiresUserGesture = false
                    useWideViewPort = true
                    loadWithOverviewMode = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    userAgentString = userAgentString.replace("; wv", "")
                }
                webChromeClient = object : WebChromeClient() {
                    override fun getDefaultVideoPoster(): android.graphics.Bitmap {
                        return android.graphics.Bitmap.createBitmap(
                            1,
                            1,
                            android.graphics.Bitmap.Config.ARGB_8888
                        )
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun shouldOverrideUrlLoading(view: WebView?, request: WebResourceRequest?): Boolean {
                        val url = request?.url ?: return true
                        val scheme = url.scheme.orEmpty().lowercase()
                        if (scheme != "http" && scheme != "https") {
                            return true
                        }
                        val host = url.host.orEmpty().lowercase()
                        val allowInApp = host.contains("youtube.com") ||
                            host.contains("youtube-nocookie.com") ||
                            host.contains("youtu.be") ||
                            host.contains("googlevideo.com") ||
                            host.contains("ytimg.com")
                        return !allowInApp
                    }

                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        super.onReceivedError(view, request, error)
                        if (request?.isForMainFrame == true) {
                            post {
                                onLoadError(error?.description?.toString() ?: "Unable to load video")
                            }
                        }
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        super.onPageFinished(view, url)
                        if (url?.contains("youtube") == true) {
                            post { onPageLoaded() }
                            val cleanCssAndPlayJs = """
                                (function(){
                                  var safeId = '$safeId';
                                  var isEmbedUrl = window.location.pathname.indexOf('/embed/') !== -1;
                                  function maybeFallbackToShorts() {
                                    if (!isEmbedUrl || window.__chatoFallbackTried) return false;
                                    var errEl = document.querySelector('.ytp-error, .ytp-error-content-wrap');
                                    var bodyText = (document.body && document.body.innerText || '').toLowerCase();
                                    if (errEl ||
                                        bodyText.indexOf('unavailable') !== -1 ||
                                        bodyText.indexOf('restricted') !== -1 ||
                                        bodyText.indexOf('playback on other websites') !== -1 ||
                                        bodyText.indexOf('watch on youtube') !== -1 ||
                                        bodyText.indexOf('error 15') !== -1 ||
                                        bodyText.indexOf('error 10') !== -1 ||
                                        bodyText.indexOf('disabled by the video owner') !== -1) {
                                      window.__chatoFallbackTried = true;
                                      window.location.replace('https://m.youtube.com/shorts/' + safeId);
                                      return true;
                                    }
                                    return false;
                                  }
                                  if (maybeFallbackToShorts()) return;
                                  window.__chatoReported = false;
                                  window.__chatoQualityApplied = false;
                                  window.__chatoMuted = ${if (latestMutedState.value) "true" else "false"};
                                  window.__chatoPaused = ${if (latestPausedState.value) "true" else "false"};
                                  window.__chatoQuality = '${latestQualityState.value}';
                                  if (!document.getElementById('chato-shorts-css')) {
                                    var st = document.createElement('style');
                                    st.id = 'chato-shorts-css';
                                    st.innerHTML = '.ytp-chrome-top,.ytp-chrome-bottom,.ytp-watermark,.ytp-pause-overlay,.ytp-gradient-top,.ytp-gradient-bottom,ytm-mobile-topbar-renderer,ytm-pivot-bar-renderer,#header-bar,.mobile-topbar-header,ytm-upsell-dialog-renderer,ytm-bottom-sheet-renderer,.open-app-button,ytm-reel-action-bar-view-model,.reel-player-header,ytm-reel-player-overlay-renderer .reel-player-header,ytm-reel-player-overlay-renderer .reel-player-footer,ytm-reel-metapanel-view-model,reel-action-bar-view-model{display:none!important;visibility:hidden!important;} html,body{background:#000!important;margin:0!important;padding:0!important;overflow:hidden!important;}';
                                    document.head.appendChild(st);
                                  }
                                  window.chatoSetQuality = function(q) {
                                    window.__chatoQuality = q || 'hd1080';
                                    var mp = document.getElementById('movie_player');
                                    if (!mp) return;
                                    try {
                                      if (typeof mp.setPlaybackQualityRange === 'function') {
                                        if (window.__chatoQuality === 'large') {
                                          mp.setPlaybackQualityRange('small', 'large');
                                        } else {
                                          mp.setPlaybackQualityRange('large', 'hd1080');
                                        }
                                      } else if (typeof mp.setPlaybackQuality === 'function') {
                                        mp.setPlaybackQuality(window.__chatoQuality);
                                      }
                                    } catch (e) {}
                                  };
                                  window.chatoSetMuted = function(m) {
                                    window.__chatoMuted = !!m;
                                    document.querySelectorAll('video').forEach(function(v){v.muted=!!m;});
                                  };
                                  window.chatoSetPaused = function(p) {
                                    window.__chatoPaused = !!p;
                                    var mp = document.getElementById('movie_player');
                                    if (mp) {
                                      try {
                                        if (p && typeof mp.pauseVideo === 'function') mp.pauseVideo();
                                        else if (!p && typeof mp.playVideo === 'function') mp.playVideo();
                                      } catch (e) {}
                                    }
                                    document.querySelectorAll('video').forEach(function(v){
                                      if(p) v.pause();
                                      else v.play().catch(function(){});
                                    });
                                  };
                                  window.chatoKickPlay = function() {
                                    window.__chatoPaused = false;
                                    window.chatoSetPaused(false);
                                    var btn = document.querySelector('.ytp-large-play-button, button[aria-label="Play"]');
                                    if (btn && btn.click) { try { btn.click(); } catch (e) {} }
                                  };
                                  function notifyReadyIfPlaying(v) {
                                    if (!v || window.__chatoReported) return;
                                    if (!v.paused && v.videoWidth > 0 && (v.currentTime > 0.01 || v.readyState >= 3)) {
                                      window.__chatoReported = true;
                                      if (!window.__chatoQualityApplied) {
                                        window.__chatoQualityApplied = true;
                                        setTimeout(function(){ window.chatoSetQuality(window.__chatoQuality); }, 600);
                                      }
                                      if (window.ChatoBridge) window.ChatoBridge.onPlaying();
                                    }
                                  }
                                  function bindVideos() {
                                    var mp = document.getElementById('movie_player');
                                    if (mp && !window.__chatoPaused) {
                                      try {
                                        if (typeof mp.getPlayerState === 'function' && mp.getPlayerState() !== 1 && typeof mp.playVideo === 'function') {
                                          mp.playVideo();
                                        }
                                      } catch (e) {}
                                    }
                                    document.querySelectorAll('video').forEach(function(v){
                                      v.loop = true;
                                      v.muted = window.__chatoMuted;
                                      if (!v.dataset.chatoBound) {
                                        v.dataset.chatoBound = '1';
                                        v.addEventListener('playing', function(){ notifyReadyIfPlaying(v); });
                                        v.addEventListener('timeupdate', function(){ notifyReadyIfPlaying(v); });
                                        v.addEventListener('canplay', function(){ notifyReadyIfPlaying(v); });
                                      }
                                      if (!window.__chatoPaused && v.paused && v.dataset.chatoPlayPending !== '1') {
                                        v.dataset.chatoPlayPending = '1';
                                        var p = v.play();
                                        if (p && p.then) {
                                          p.then(function(){
                                            v.dataset.chatoPlayPending = '0';
                                            notifyReadyIfPlaying(v);
                                          }).catch(function(){
                                            v.muted = true;
                                            v.play().then(function(){
                                              v.dataset.chatoPlayPending = '0';
                                              setTimeout(function(){ v.muted = window.__chatoMuted; }, 160);
                                              notifyReadyIfPlaying(v);
                                            }).catch(function(){
                                              v.dataset.chatoPlayPending = '0';
                                            });
                                          });
                                        } else {
                                          v.dataset.chatoPlayPending = '0';
                                        }
                                      }
                                      notifyReadyIfPlaying(v);
                                    });
                                  }
                                  bindVideos();
                                  var attempts = 0;
                                  var timer = setInterval(function(){
                                    attempts++;
                                    if (maybeFallbackToShorts()) {
                                      clearInterval(timer);
                                      return;
                                    }
                                    bindVideos();
                                    if (window.__chatoReported || attempts > 120) clearInterval(timer);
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
                        fun onPlaying() {
                            post {
                                onVideoPlaying()
                            }
                        }
                    },
                    "ChatoBridge"
                )
                if (safeId.isNotBlank()) {
                    val embedUrl = "https://www.youtube.com/embed/$safeId?autoplay=1&playsinline=1&controls=0&modestbranding=1&rel=0&iv_load_policy=3&loop=1&playlist=$safeId"
                    loadUrl(embedUrl, mapOf("Referer" to "https://chato-app.web.app/"))
                }
                webViewRef = this
            }
        },
        modifier = modifier
    )
}
