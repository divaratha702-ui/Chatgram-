package com.example.ui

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Done
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MarkChatUnread
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsNone
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.data.BroadcastAnnouncement
import com.example.data.ChatPreference
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.media.ChatgramNotificationHelper
import com.example.ui.theme.SyneBrandFamily

@Composable
fun ChatsScreen(
    currentUserId: String,
    userAccount: UserAccount?,
    chatsState: UiState<List<ChatRoom>>,
    chatPrefsMap: Map<String, ChatPreference>,
    announcements: List<BroadcastAnnouncement>,
    searchedProfile: PublicProfile?,
    searchError: String?,
    requesterProfiles: Map<String, PublicProfile>,
    peerProfiles: Map<String, PublicProfile> = emptyMap(),
    lockedChatsUnlocked: Boolean,
    onRequestUnlockLockedChats: () -> Unit,
    onLockLockedFolder: () -> Unit,
    onLookupId: (String) -> Unit,
    onClearLookup: () -> Unit,
    onLoadRequesterProfiles: (List<Pair<String, String>>) -> Unit,
    onRespondChatRequest: (ChatRoom, Boolean) -> Unit,
    onStartDirectChat: (String) -> Unit,
    onOpenChat: (String) -> Unit,
    onOpenNewChatSheet: () -> Unit,
    onOpenAnnouncements: () -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
    onDeleteChat: (ChatRoom) -> Unit,
    onDeleteAllChats: () -> Unit,
    onLockNow: () -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") }
    var headerMenuExpanded by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var roomPendingDelete by remember { mutableStateOf<ChatRoom?>(null) }
    var dismissedAnnouncementId by remember { mutableStateOf<String?>(null) }
    var previewDpPayload by remember { mutableStateOf<Pair<String, String>?>(null) }
    var osNotificationsEnabled by remember {
        mutableStateOf(ChatgramNotificationHelper.areAppNotificationsEffectivelyEnabled(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                osNotificationsEnabled = ChatgramNotificationHelper.areAppNotificationsEffectivelyEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val cleanIdCandidate = searchQuery.trim().removePrefix("@").lowercase()
    val looksLikeHandleSearch = cleanIdCandidate.matches(Regex("^[a-z0-9_]{3,24}$"))
    val blockedIds = userAccount?.blockedUserIds.orEmpty().toSet()

    Box(modifier = Modifier.fillMaxSize()) {
        ChatgramAuroraBackdrop()

        Scaffold(
            containerColor = Color.Transparent,
            contentWindowInsets = WindowInsets.statusBars,
            floatingActionButton = {
                FloatingActionButton(
                    onClick = onOpenNewChatSheet,
                    shape = CircleShape,
                    containerColor = Color.Transparent,
                    elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp),
                    modifier = Modifier
                        .size(58.dp)
                        .testTag("new_chat_fab")
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .clip(CircleShape)
                            .background(
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.tertiary
                                    )
                                )
                            )
                            .border(1.dp, MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.28f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Filled.Add,
                            contentDescription = stringResource(R.string.new_chat),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(28.dp)
                        )
                    }
                }
            }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 720.dp)
                        .fillMaxSize()
                ) {
                    // Neon Brand Header
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 18.dp, end = 8.dp, top = 12.dp, bottom = 8.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(42.dp)
                                    .clip(RoundedCornerShape(14.dp))
                                    .border(
                                        1.5.dp,
                                        Brush.linearGradient(
                                            listOf(
                                                MaterialTheme.colorScheme.primary,
                                                MaterialTheme.colorScheme.tertiary
                                            )
                                        ),
                                        RoundedCornerShape(14.dp)
                                    )
                            ) {
                                Image(
                                    painter = painterResource(id = R.drawable.chatgram_brand_logo),
                                    contentDescription = stringResource(R.string.app_name),
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxSize()
                                )
                            }
                            Column {
                                Text(
                                    text = "CHATO",
                                    fontFamily = SyneBrandFamily,
                                    fontWeight = FontWeight.ExtraBold,
                                    fontSize = 24.sp,
                                    letterSpacing = 2.5.sp,
                                    color = MaterialTheme.colorScheme.onBackground
                                )
                                Text(
                                    text = "Chat • Connect • Share",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }

                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (announcements.isNotEmpty()) {
                                IconButton(
                                    onClick = onOpenAnnouncements,
                                    modifier = Modifier.testTag("announcements_button")
                                ) {
                                    BadgedBox(
                                        badge = {
                                            Badge(containerColor = MaterialTheme.colorScheme.error) {
                                                Text("${announcements.size}", color = MaterialTheme.colorScheme.onError)
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.NotificationsNone,
                                            contentDescription = "Admin announcements",
                                            tint = MaterialTheme.colorScheme.onBackground
                                        )
                                    }
                                }
                            }
                            if (userAccount?.appLockEnabled == true && (userAccount.appLockPinHash.isNotBlank() || userAccount.biometricEnabled)) {
                                IconButton(
                                    onClick = onLockNow,
                                    modifier = Modifier.testTag("header_lock_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Lock,
                                        contentDescription = "Lock app",
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                            Box {
                                IconButton(
                                    onClick = { headerMenuExpanded = true },
                                    modifier = Modifier.testTag("chats_menu_button")
                                ) {
                                    Icon(Icons.Filled.MoreVert, contentDescription = "Chat options")
                                }
                                DropdownMenu(
                                    expanded = headerMenuExpanded,
                                    onDismissRequest = { headerMenuExpanded = false }
                                ) {
                                    DropdownMenuItem(
                                        text = { Text("Find @id or New Chat") },
                                        leadingIcon = { Icon(Icons.Filled.PersonSearch, contentDescription = null) },
                                        onClick = {
                                            headerMenuExpanded = false
                                            onOpenNewChatSheet()
                                        }
                                    )
                                    DropdownMenuItem(
                                        text = { Text("Delete All Chats", color = MaterialTheme.colorScheme.error) },
                                        leadingIcon = {
                                            Icon(
                                                Icons.Filled.DeleteSweep,
                                                contentDescription = null,
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        },
                                        onClick = {
                                            headerMenuExpanded = false
                                            confirmDeleteAll = true
                                        }
                                    )
                                }
                            }
                        }
                    }

                    val latestAnnouncement = announcements.firstOrNull()
                    if (latestAnnouncement != null && dismissedAnnouncementId != latestAnnouncement.id) {
                        val isUrgent = latestAnnouncement.priority == "urgent"
                        NeonGlassCard(
                            onClick = onOpenAnnouncements,
                            shape = RoundedCornerShape(16.dp),
                            highlightBorder = isUrgent,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 6.dp)
                                .testTag("announcement_banner")
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = null,
                                    tint = if (isUrgent) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = if (isUrgent) "URGENT · ${latestAnnouncement.title}" else latestAnnouncement.title,
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = latestAnnouncement.body,
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { dismissedAnnouncementId = latestAnnouncement.id }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Dismiss announcement", modifier = Modifier.size(18.dp))
                                }
                            }
                        }
                    }

                    if (userAccount?.notificationsEnabled == true && !osNotificationsEnabled) {
                        NeonGlassCard(
                            onClick = { ChatgramNotificationHelper.openNotificationSettings(context) },
                            shape = RoundedCornerShape(16.dp),
                            highlightBorder = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .padding(bottom = 6.dp)
                                .testTag("notification_disabled_banner")
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.NotificationsOff,
                                    contentDescription = "Notifications blocked",
                                    tint = MaterialTheme.colorScheme.error,
                                    modifier = Modifier.size(20.dp)
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Notifications are off for Chato",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.Bold,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Tap Enable to receive alerts when messages or calls arrive.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                TextButton(
                                    onClick = { ChatgramNotificationHelper.openNotificationSettings(context) },
                                    modifier = Modifier
                                        .heightIn(min = 48.dp)
                                        .testTag("enable_notifications_banner_btn")
                                ) {
                                    Text("Enable", fontWeight = FontWeight.Bold)
                                }
                            }
                        }
                    }

                    // Compact Glass Search Pill
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .heightIn(min = 48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(19.dp),
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.85f),
                            border = BorderStroke(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                                        MaterialTheme.colorScheme.tertiary.copy(alpha = 0.25f)
                                    )
                                )
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(38.dp)
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(start = 12.dp, end = 6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Search,
                                    contentDescription = "Search",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Box(
                                    modifier = Modifier.weight(1f),
                                    contentAlignment = Alignment.CenterStart
                                ) {
                                    if (searchQuery.isEmpty()) {
                                        Text(
                                            text = "Search chats or @id…",
                                            style = MaterialTheme.typography.bodyMedium.copy(fontSize = 14.sp),
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    BasicTextField(
                                        value = searchQuery,
                                        onValueChange = {
                                            searchQuery = it
                                            if (it.isBlank()) onClearLookup()
                                        },
                                        singleLine = true,
                                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                                            fontSize = 14.sp,
                                            color = MaterialTheme.colorScheme.onSurface
                                        ),
                                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("search_chats_input")
                                    )
                                }
                                if (searchQuery.isNotEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .size(28.dp)
                                            .clip(CircleShape)
                                            .clickable {
                                                searchQuery = ""
                                                onClearLookup()
                                            },
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Close,
                                            contentDescription = "Clear search",
                                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.size(16.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Instagram-style @id quick search action & result card
                    if (looksLikeHandleSearch) {
                        Spacer(modifier = Modifier.height(6.dp))
                        NeonGlassCard(
                            onClick = { onLookupId(cleanIdCandidate) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp)
                                .testTag("quick_lookup_id_card")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.PersonSearch,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = "Find Chato ID @$cleanIdCandidate",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }

                    if (!searchError.isNullOrBlank()) {
                        Text(
                            text = searchError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 6.dp)
                        )
                    }

                    searchedProfile?.let { profile ->
                        val presence = formatInstagramPresence(profile)
                        NeonGlassCard(
                            shape = RoundedCornerShape(18.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 6.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Box(
                                    modifier = Modifier.clickable(enabled = profile.avatarImageBase64.isNotBlank()) {
                                        previewDpPayload = profile.displayName to profile.avatarImageBase64
                                    }
                                ) {
                                    ChatgramAvatar(
                                        emoji = profile.avatarEmoji,
                                        accentIndex = profile.accentIndex,
                                        size = 44.dp,
                                        hasRing = true,
                                        showOnlineDot = presence.isLiveOnline,
                                        imageBase64 = profile.avatarImageBase64
                                    )
                                }
                                Spacer(modifier = Modifier.width(12.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = profile.displayName,
                                        style = MaterialTheme.typography.titleSmall,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = "@${profile.handle} · ${presence.label}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    if (profile.accountPrivacy == "private") {
                                        Text(
                                            text = "🔒 Private · Sends message request",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.secondary
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        onClearLookup()
                                        searchQuery = ""
                                        onStartDirectChat(profile.handle)
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text(if (profile.accountPrivacy == "private") "Request" else "Message")
                                }
                            }
                        }
                    }

                    // Neon Pill Filter Chips
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 16.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf("All", "Unread", "Pinned", "Direct", "Groups").forEach { filter ->
                            val isSelected = activeFilter == filter
                            FilterChip(
                                selected = isSelected,
                                onClick = { activeFilter = filter },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.primary,
                                    selectedLabelColor = MaterialTheme.colorScheme.onPrimary,
                                    containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = isSelected,
                                    borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f)
                                ),
                                label = { Text(filter, fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium) }
                            )
                        }
                    }

                    // Chat list
                    when (chatsState) {
                        is UiState.Loading -> {
                            Box(
                                modifier = Modifier.fillMaxSize(),
                                contentAlignment = Alignment.Center
                            ) {
                                CircularProgressIndicator()
                            }
                        }

                        is UiState.Error -> {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(24.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = chatsState.message,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                            }
                        }

                        is UiState.Success -> {
                            val incomingRequests = remember(chatsState.data, blockedIds, currentUserId) {
                                chatsState.data.filter { room ->
                                    if (room.roomType != "direct" || room.requestStatus != "pending" || room.requestRecipientId != currentUserId) {
                                        return@filter false
                                    }
                                    val senderId = room.requestSenderId.ifBlank {
                                        room.participantIds.firstOrNull { it != currentUserId }.orEmpty()
                                    }
                                    senderId !in blockedIds
                                }
                            }
                            LaunchedEffect(incomingRequests) {
                                val pairs = incomingRequests.mapNotNull { room ->
                                    val senderId = room.requestSenderId.ifBlank {
                                        room.participantIds.firstOrNull { it != currentUserId }.orEmpty()
                                    }
                                    if (senderId.isBlank()) null
                                    else senderId to room.participantHandles[senderId].orEmpty()
                                }
                                if (pairs.isNotEmpty()) {
                                    onLoadRequesterProfiles(pairs)
                                }
                            }
                            val incomingIds = remember(incomingRequests) { incomingRequests.map { it.id }.toSet() }
                            val lockedRooms = remember(chatsState.data, chatPrefsMap, incomingIds) {
                                chatsState.data.filter { chatPrefsMap[it.id]?.locked == true && it.id !in incomingIds }
                            }
                            val unlockedFiltered = remember(chatsState.data, chatPrefsMap, incomingIds, searchQuery, activeFilter, currentUserId, peerProfiles) {
                                chatsState.data
                                    .filter { room ->
                                        if (room.id in incomingIds) return@filter false
                                        val pref = chatPrefsMap[room.id]
                                        if (pref?.locked == true) return@filter false
                                        val unread = room.unreadCounts[currentUserId] ?: 0L
                                        val matchesFilter = when (activeFilter) {
                                            "Unread" -> unread > 0L
                                            "Pinned" -> pref?.pinned == true
                                            "Direct" -> room.roomType == "direct"
                                            "Groups" -> room.roomType == "group"
                                            else -> true
                                        }
                                        val peerId = if (room.roomType == "direct" && room.participantIds.size == 2) {
                                            room.participantIds.firstOrNull { it != currentUserId }
                                        } else null
                                        val peerHandle = peerId?.let { room.participantHandles[it] }.orEmpty()
                                        val peerProfile = peerId?.let { peerProfiles[it] }
                                            ?: peerHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
                                        val resolvedName = resolveChatTitle(room, currentUserId, peerProfile)
                                        val matchesQuery = searchQuery.isBlank() ||
                                            resolvedName.contains(searchQuery, ignoreCase = true) ||
                                            room.lastMessageText.contains(searchQuery, ignoreCase = true) ||
                                            (peerProfile?.handle?.contains(cleanIdCandidate, ignoreCase = true) == true) ||
                                            room.participantHandles.values.any { it.contains(cleanIdCandidate, ignoreCase = true) }
                                        matchesFilter && matchesQuery
                                    }
                                    .sortedByDescending { room ->
                                        if (chatPrefsMap[room.id]?.pinned == true) 1 else 0
                                    }
                            }

                            if (unlockedFiltered.isEmpty() && lockedRooms.isEmpty() && incomingRequests.isEmpty()) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .padding(28.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.Center
                                ) {
                                    Image(
                                        painter = painterResource(id = R.drawable.img_empty_chats_1797752911614),
                                        contentDescription = "No chats yet",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(170.dp)
                                            .clip(RoundedCornerShape(24.dp))
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Text(
                                        text = stringResource(R.string.empty_chats_title),
                                        style = MaterialTheme.typography.titleLarge
                                    )
                                    Spacer(modifier = Modifier.height(6.dp))
                                    Text(
                                        text = stringResource(R.string.empty_chats_body),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    Spacer(modifier = Modifier.height(16.dp))
                                    Button(onClick = onOpenNewChatSheet) {
                                        Text(stringResource(R.string.new_chat))
                                    }
                                }
                            } else {
                                LazyColumn(
                                    contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    if (incomingRequests.isNotEmpty() && searchQuery.isBlank()) {
                                        item(key = "message_requests_header") {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .padding(top = 4.dp, bottom = 2.dp)
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.MarkChatUnread,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(18.dp)
                                                )
                                                Text(
                                                    text = "Message Requests (${incomingRequests.size})",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                        items(incomingRequests, key = { "req_${it.id}" }) { reqRoom ->
                                            val senderId = reqRoom.requestSenderId.ifBlank {
                                                reqRoom.participantIds.firstOrNull { it != currentUserId }.orEmpty()
                                            }
                                            val senderHandle = reqRoom.participantHandles[senderId].orEmpty()
                                            val senderProfile = peerProfiles[senderId]
                                                ?: requesterProfiles[senderId]
                                                ?: peerProfiles[senderHandle.lowercase()]
                                                ?: requesterProfiles[senderHandle.lowercase()]
                                            MessageRequestCard(
                                                room = reqRoom,
                                                currentUserId = currentUserId,
                                                senderProfile = senderProfile,
                                                onInspect = { onOpenChat(reqRoom.id) },
                                                onPreviewDp = { name, b64 ->
                                                    previewDpPayload = name to b64
                                                },
                                                onAccept = { onRespondChatRequest(reqRoom, true) },
                                                onDecline = { onRespondChatRequest(reqRoom, false) }
                                            )
                                        }
                                    }

                                    if (lockedRooms.isNotEmpty() && searchQuery.isBlank()) {
                                        item(key = "locked_chats_folder") {
                                            NeonGlassCard(
                                                onClick = {
                                                    if (lockedChatsUnlocked) onLockLockedFolder()
                                                    else onRequestUnlockLockedChats()
                                                },
                                                shape = RoundedCornerShape(18.dp),
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .testTag("locked_chats_folder_row")
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(horizontal = 16.dp, vertical = 12.dp),
                                                    verticalAlignment = Alignment.CenterVertically,
                                                    horizontalArrangement = Arrangement.SpaceBetween
                                                ) {
                                                    Row(
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                                    ) {
                                                        Surface(
                                                            shape = CircleShape,
                                                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                                                            modifier = Modifier.size(38.dp)
                                                        ) {
                                                            Box(contentAlignment = Alignment.Center) {
                                                                Icon(
                                                                    imageVector = if (lockedChatsUnlocked) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                                                    contentDescription = "Locked chats",
                                                                    tint = MaterialTheme.colorScheme.primary,
                                                                    modifier = Modifier.size(20.dp)
                                                                )
                                                            }
                                                        }
                                                        Column {
                                                            Text(
                                                                text = "Locked Chats (${lockedRooms.size})",
                                                                style = MaterialTheme.typography.titleSmall,
                                                                fontWeight = FontWeight.Bold
                                                            )
                                                            Text(
                                                                text = if (lockedChatsUnlocked) "Tap to hide folder"
                                                                else "Tap to unlock with PIN or Biometric",
                                                                style = MaterialTheme.typography.bodySmall,
                                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = if (lockedChatsUnlocked) "Hide" else "Open",
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                }
                                            }
                                        }

                                        if (lockedChatsUnlocked) {
                                            items(lockedRooms, key = { "locked_${it.id}" }) { room ->
                                                val pref = chatPrefsMap[room.id]
                                                val peerId = if (room.roomType == "direct" && room.participantIds.size == 2) {
                                                    room.participantIds.firstOrNull { it != currentUserId }
                                                } else null
                                                val peerHandle = peerId?.let { room.participantHandles[it] }.orEmpty()
                                                val peerProfile = peerId?.let { peerProfiles[it] }
                                                    ?: peerHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
                                                val isBlocked = peerId != null && peerId in blockedIds

                                                ChatRoomCard(
                                                    room = room,
                                                    currentUserId = currentUserId,
                                                    peerProfile = peerProfile,
                                                    peerProfiles = peerProfiles,
                                                    isPinned = pref?.pinned == true,
                                                    isMuted = pref?.muted == true,
                                                    isLocked = true,
                                                    isBlocked = isBlocked,
                                                    unreadCount = room.unreadCounts[currentUserId] ?: 0L,
                                                    onClick = { onOpenChat(room.id) },
                                                    onPreviewDp = { name, b64 -> previewDpPayload = name to b64 },
                                                    onTogglePin = { onTogglePin(room.id, !(pref?.pinned ?: false)) },
                                                    onToggleMute = { onToggleMute(room.id, !(pref?.muted ?: false)) },
                                                    onDeleteRequest = { roomPendingDelete = room }
                                                )
                                            }
                                        }
                                    }

                                    items(unlockedFiltered, key = { it.id }) { room ->
                                        val pref = chatPrefsMap[room.id]
                                        val peerId = if (room.roomType == "direct" && room.participantIds.size == 2) {
                                            room.participantIds.firstOrNull { it != currentUserId }
                                        } else null
                                        val peerHandle = peerId?.let { room.participantHandles[it] }.orEmpty()
                                        val peerProfile = peerId?.let { peerProfiles[it] }
                                            ?: peerHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
                                        val isBlocked = peerId != null && peerId in blockedIds

                                        ChatRoomCard(
                                            room = room,
                                            currentUserId = currentUserId,
                                            peerProfile = peerProfile,
                                            peerProfiles = peerProfiles,
                                            isPinned = pref?.pinned == true,
                                            isMuted = pref?.muted == true,
                                            isLocked = false,
                                            isBlocked = isBlocked,
                                            unreadCount = room.unreadCounts[currentUserId] ?: 0L,
                                            onClick = { onOpenChat(room.id) },
                                            onPreviewDp = { name, b64 -> previewDpPayload = name to b64 },
                                            onTogglePin = { onTogglePin(room.id, !(pref?.pinned ?: false)) },
                                            onToggleMute = { onToggleMute(room.id, !(pref?.muted ?: false)) },
                                            onDeleteRequest = { roomPendingDelete = room }
                                        )
                                    }
                                    item { Spacer(modifier = Modifier.height(78.dp)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (confirmDeleteAll) {
        AlertDialog(
            onDismissRequest = { confirmDeleteAll = false },
            title = { Text("Delete All Chats?") },
            text = { Text("This deletes all your conversations and their messages permanently.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteAll = false
                        onDeleteAllChats()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteAll = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    roomPendingDelete?.let { room ->
        val peerId = if (room.roomType == "direct" && room.participantIds.size == 2) {
            room.participantIds.firstOrNull { it != currentUserId }
        } else null
        val peerHandle = peerId?.let { room.participantHandles[it] }.orEmpty()
        val peerProfile = peerId?.let { peerProfiles[it] }
            ?: peerHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
        AlertDialog(
            onDismissRequest = { roomPendingDelete = null },
            title = { Text("Delete Chat?") },
            text = { Text("Remove '${resolveChatTitle(room, currentUserId, peerProfile)}' and its messages?") },
            confirmButton = {
                Button(
                    onClick = {
                        val target = room
                        roomPendingDelete = null
                        onDeleteChat(target)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { roomPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    previewDpPayload?.let { (dpName, dpBase64) ->
        FullScreenImageDialog(
            base64 = dpBase64,
            subtitle = "$dpName · Profile Photo",
            protectScreenshot = true,
            onDismiss = { previewDpPayload = null }
        )
    }
}

fun resolveChatTitle(
    room: ChatRoom,
    currentUserId: String,
    peerProfile: PublicProfile? = null
): String {
    if (room.roomType == "direct" && room.participantIds.size == 2) {
        val liveName = peerProfile?.displayName?.trim()
        if (!liveName.isNullOrBlank()) return liveName
        val otherId = room.participantIds.firstOrNull { it != currentUserId }
        val otherName = otherId?.let { room.participantNames[it] }
        if (!otherName.isNullOrBlank()) return otherName
    }
    return room.title.ifBlank { "Conversation" }
}

@Composable
private fun ChatRoomCard(
    room: ChatRoom,
    currentUserId: String,
    peerProfile: PublicProfile? = null,
    peerProfiles: Map<String, PublicProfile> = emptyMap(),
    isPinned: Boolean,
    isMuted: Boolean,
    isLocked: Boolean,
    isBlocked: Boolean,
    unreadCount: Long,
    onClick: () -> Unit,
    onPreviewDp: (String, String) -> Unit = { _, _ -> },
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val displayTitle = resolveChatTitle(room, currentUserId, peerProfile)
    val isSelfNotes = room.roomType == "direct" && room.participantIds.size == 1
    val isDirectPeer = room.roomType == "direct" && room.participantIds.size == 2
    val dpImage = if (isDirectPeer) peerProfile?.avatarImageBase64.orEmpty() else ""
    val accent = (if (isDirectPeer) peerProfile?.accentIndex else null)
        ?: (room.id.hashCode().let { if (it < 0) -it else it } % 8).toLong()
    val avatarEmoji = when {
        isSelfNotes -> "📝"
        room.roomType == "group" -> "👥"
        else -> peerProfile?.avatarEmoji?.ifBlank { null } ?: "💬"
    }
    val presence = if (isDirectPeer && !isBlocked) formatInstagramPresence(peerProfile) else null
    var cardMenuExpanded by remember { mutableStateOf(false) }

    var nowMs by remember(room.typingMap) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(room.typingMap, currentUserId) {
        val hasRemoteTyper = room.typingMap.keys.any { it != currentUserId }
        while (hasRemoteTyper) {
            nowMs = System.currentTimeMillis()
            val anyActive = room.typingMap.entries.any { (uid, raw) ->
                uid != currentUserId && (nowMs - (raw.split("|").getOrNull(1)?.toLongOrNull() ?: 0L) <= 10_000L)
            }
            if (!anyActive) break
            kotlinx.coroutines.delay(2000L)
        }
    }
    val someoneTyping = remember(room.typingMap, currentUserId, nowMs) {
        room.typingMap.entries.any { (uid, raw) ->
            uid != currentUserId && (nowMs - (raw.split("|").getOrNull(1)?.toLongOrNull() ?: 0L) <= 10_000L)
        }
    }

    NeonGlassCard(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        highlightBorder = isPinned || unreadCount > 0L,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_room_card_${room.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier.clickable(enabled = dpImage.isNotBlank()) {
                    onPreviewDp(displayTitle, dpImage)
                }
            ) {
                ChatgramAvatar(
                    emoji = avatarEmoji,
                    accentIndex = accent,
                    size = 50.dp,
                    hasRing = true,
                    showOnlineDot = presence?.isLiveOnline == true,
                    imageBase64 = dpImage
                )
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        if (isPinned) {
                            Icon(
                                imageVector = Icons.Filled.PushPin,
                                contentDescription = "Pinned",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier
                                    .size(15.dp)
                                    .padding(end = 4.dp)
                            )
                        }
                        Text(
                            text = displayTitle,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (isSelfNotes) {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = "Saved Notes",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                        } else if (room.roomType == "group") {
                            Spacer(modifier = Modifier.width(6.dp))
                            Icon(
                                imageVector = Icons.Filled.Groups,
                                contentDescription = "Group Room",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                        if (isLocked) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = "Locked chat",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (room.disappearingHours > 0L) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Timer,
                                contentDescription = "Disappearing messages",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (isMuted) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.NotificationsOff,
                                contentDescription = "Muted",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (isBlocked) {
                            Spacer(modifier = Modifier.width(4.dp))
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = "Blocked",
                                tint = MaterialTheme.colorScheme.error,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                        if (room.requestStatus == "pending") {
                            Spacer(modifier = Modifier.width(6.dp))
                            Surface(
                                shape = RoundedCornerShape(50),
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                            ) {
                                Text(
                                    text = "Pending",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.secondary,
                                    fontWeight = FontWeight.SemiBold,
                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                )
                            }
                        }
                    }
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = formatRelativeTimestamp(room.lastMessageAt ?: room.updatedAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = if (unreadCount > 0L) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.weight(1f),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (!someoneTyping && room.lastMessageSenderId == currentUserId && room.lastMessageText.isNotBlank()) {
                            val peers = room.participantIds.filter { it != currentUserId }
                            val lastMsgAt = room.lastMessageAt
                            val roomTickState = when {
                                room.isPendingSync || lastMsgAt == null -> MessageTickState.SENT_SINGLE
                                peers.isEmpty() -> MessageTickState.READ_BLUE
                                peers.any { pid ->
                                    val peerRead = room.lastReadAtByUser[pid]
                                    peerRead != null && peerRead >= lastMsgAt
                                } -> MessageTickState.READ_BLUE
                                peers.any { pid ->
                                    val peerDelivered = room.lastDeliveredAtByUser[pid]
                                    peerDelivered != null && peerDelivered >= lastMsgAt
                                } -> MessageTickState.DELIVERED_DOUBLE
                                else -> MessageTickState.SENT_SINGLE
                            }
                            val (tickIcon, tickDesc, tickTint) = when (roomTickState) {
                                MessageTickState.SENT_SINGLE -> Triple(
                                    Icons.Filled.Done,
                                    "Sent",
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f)
                                )
                                MessageTickState.DELIVERED_DOUBLE -> Triple(
                                    Icons.Filled.DoneAll,
                                    "Delivered",
                                    MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.85f)
                                )
                                MessageTickState.READ_BLUE -> Triple(
                                    Icons.Filled.DoneAll,
                                    "Read",
                                    com.example.ui.theme.adaptiveListReadTickColor(
                                        com.example.ui.theme.LocalChatoAppearance.current.darkTheme
                                    )
                                )
                            }
                            Icon(
                                imageVector = tickIcon,
                                contentDescription = tickDesc,
                                tint = tickTint,
                                modifier = Modifier.size(15.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                        }
                        val groupSenderId = room.lastMessageSenderId
                        val groupSenderHandle = room.participantHandles[groupSenderId].orEmpty()
                        val groupSenderProfile = peerProfiles[groupSenderId]
                            ?: groupSenderHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
                        val liveGroupSenderName = groupSenderProfile?.displayName?.ifBlank { null }
                            ?: room.lastMessageSenderName
                        Text(
                            text = when {
                                someoneTyping -> "typing…"
                                liveGroupSenderName.isNotBlank() && room.roomType == "group" ->
                                    "$liveGroupSenderName: ${room.lastMessageText}"
                                else -> room.lastMessageText.ifBlank { "No messages yet" }
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = when {
                                someoneTyping -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (unreadCount > 0L) {
                        Spacer(modifier = Modifier.width(8.dp))
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary
                        ) {
                            Text(
                                text = if (unreadCount > 99L) "99+" else "$unreadCount",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            )
                        }
                    }
                }

                if (room.roomType == "group") {
                    Spacer(modifier = Modifier.height(6.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "${room.participantIds.size} members",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSecondaryContainer,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                            )
                        }
                        if (room.joinableByCode && room.inviteCode.isNotBlank()) {
                            Surface(
                                color = MaterialTheme.colorScheme.primaryContainer,
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = "Code: ${room.inviteCode}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                                )
                            }
                        }
                    }
                }
            }
            Box {
                IconButton(
                    onClick = { cardMenuExpanded = true },
                    modifier = Modifier.testTag("chat_card_menu_${room.id}")
                ) {
                    Icon(
                        imageVector = Icons.Filled.MoreVert,
                        contentDescription = "Chat actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = cardMenuExpanded,
                    onDismissRequest = { cardMenuExpanded = false }
                ) {
                    DropdownMenuItem(
                        text = { Text(if (isPinned) "Unpin" else "Pin to top") },
                        leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                        onClick = {
                            cardMenuExpanded = false
                            onTogglePin()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text(if (isMuted) "Unmute" else "Mute") },
                        leadingIcon = {
                            Icon(
                                if (isMuted) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
                                contentDescription = null
                            )
                        },
                        onClick = {
                            cardMenuExpanded = false
                            onToggleMute()
                        }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete Chat", color = MaterialTheme.colorScheme.error) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.DeleteOutline,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            cardMenuExpanded = false
                            onDeleteRequest()
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun MessageRequestCard(
    room: ChatRoom,
    currentUserId: String,
    senderProfile: PublicProfile?,
    onInspect: () -> Unit,
    onPreviewDp: (String, String) -> Unit,
    onAccept: () -> Unit,
    onDecline: () -> Unit
) {
    val senderId = room.requestSenderId.ifBlank {
        room.participantIds.firstOrNull { it != currentUserId }.orEmpty()
    }
    val displayName = senderProfile?.displayName?.ifBlank { null }
        ?: room.participantNames[senderId]?.ifBlank { null }
        ?: resolveChatTitle(room, currentUserId)
    val handle = senderProfile?.handle?.ifBlank { null }
        ?: room.participantHandles[senderId].orEmpty()
    val accent = senderProfile?.accentIndex
        ?: (room.id.hashCode().let { if (it < 0) -it else it } % 8).toLong()
    val bioPreview = senderProfile?.bio?.ifBlank { null } ?: senderProfile?.statusText.orEmpty()

    NeonGlassCard(
        onClick = onInspect,
        shape = RoundedCornerShape(22.dp),
        highlightBorder = true,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("message_request_card_${room.id}")
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier.clickable(
                        enabled = !senderProfile?.avatarImageBase64.isNullOrBlank()
                    ) {
                        senderProfile?.avatarImageBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
                            onPreviewDp(displayName, b64)
                        }
                    }
                ) {
                    ChatgramAvatar(
                        emoji = senderProfile?.avatarEmoji?.ifBlank { "💬" } ?: "💬",
                        accentIndex = accent,
                        size = 48.dp,
                        hasRing = true,
                        imageBase64 = senderProfile?.avatarImageBase64.orEmpty()
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = displayName,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = formatRelativeTimestamp(room.lastMessageAt ?: room.updatedAt),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary
                        )
                    }
                    if (handle.isNotBlank()) {
                        Text(
                            text = "@$handle",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (bioPreview.isNotBlank()) {
                        Text(
                            text = bioPreview,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Text(
                        text = room.lastMessageText.ifBlank { "Sent you a message request" },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedButton(
                    onClick = onDecline,
                    colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("decline_request_btn_${room.id}")
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Decline", maxLines = 1)
                }
                OutlinedButton(
                    onClick = onInspect,
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                        .testTag("inspect_request_btn_${room.id}")
                ) {
                    Text("View", maxLines = 1)
                }
                Button(
                    onClick = onAccept,
                    modifier = Modifier
                        .weight(1.2f)
                        .height(48.dp)
                        .testTag("accept_request_btn_${room.id}")
                ) {
                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Accept", maxLines = 1)
                }
            }
        }
    }
}

