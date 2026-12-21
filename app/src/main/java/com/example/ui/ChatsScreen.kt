package com.example.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PersonSearch
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.BroadcastAnnouncement
import com.example.data.ChatPreference
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.data.UserAccount

@Composable
fun ChatsScreen(
    currentUserId: String,
    userAccount: UserAccount?,
    chatsState: UiState<List<ChatRoom>>,
    chatPrefsMap: Map<String, ChatPreference>,
    announcements: List<BroadcastAnnouncement>,
    searchedProfile: PublicProfile?,
    searchError: String?,
    lockedChatsUnlocked: Boolean,
    onRequestUnlockLockedChats: () -> Unit,
    onLockLockedFolder: () -> Unit,
    onLookupId: (String) -> Unit,
    onClearLookup: () -> Unit,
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
    var searchQuery by remember { mutableStateOf("") }
    var activeFilter by remember { mutableStateOf("All") }
    var headerMenuExpanded by remember { mutableStateOf(false) }
    var confirmDeleteAll by remember { mutableStateOf(false) }
    var roomPendingDelete by remember { mutableStateOf<ChatRoom?>(null) }
    var dismissedAnnouncementId by remember { mutableStateOf<String?>(null) }

    val cleanIdCandidate = searchQuery.trim().removePrefix("@").lowercase()
    val looksLikeHandleSearch = cleanIdCandidate.matches(Regex("^[a-z0-9_]{3,24}$"))
    val blockedIds = userAccount?.blockedUserIds.orEmpty().toSet()

    Scaffold(
        floatingActionButton = {
            FloatingActionButton(
                onClick = onOpenNewChatSheet,
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.testTag("new_chat_fab")
            ) {
                Icon(Icons.Filled.Add, contentDescription = stringResource(R.string.new_chat))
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
                // Header
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = stringResource(R.string.app_name),
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        if (userAccount != null && userAccount.handle.isNotBlank()) {
                            Text(
                                text = "@${userAccount.handle} · Active now",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (announcements.isNotEmpty()) {
                            IconButton(
                                onClick = onOpenAnnouncements,
                                modifier = Modifier.testTag("announcements_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Campaign,
                                    contentDescription = "Admin announcements",
                                    tint = if (announcements.firstOrNull()?.priority == "urgent") {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    }
                                )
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
                                    tint = MaterialTheme.colorScheme.secondary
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
                    Surface(
                        onClick = onOpenAnnouncements,
                        shape = RoundedCornerShape(16.dp),
                        color = if (isUrgent) MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.8f)
                        else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 8.dp)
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
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            IconButton(onClick = { dismissedAnnouncementId = latestAnnouncement.id }) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss announcement", modifier = Modifier.size(18.dp))
                            }
                        }
                    }
                }

                // Compact Search Pill
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .heightIn(min = 48.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        shape = RoundedCornerShape(19.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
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
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Box(
                                modifier = Modifier.weight(1f),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Search chats or @id",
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
                    Surface(
                        onClick = { onLookupId(cleanIdCandidate) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f),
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
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Find Chatgram ID @$cleanIdCandidate",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onPrimaryContainer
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
                    Surface(
                        shape = RoundedCornerShape(18.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            ChatgramAvatar(
                                emoji = profile.avatarEmoji,
                                accentIndex = profile.accentIndex,
                                size = 44.dp,
                                showOnlineDot = presence.isLiveOnline,
                                imageBase64 = profile.avatarImageBase64
                            )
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
                            }
                            Button(
                                onClick = {
                                    onClearLookup()
                                    searchQuery = ""
                                    onStartDirectChat(profile.handle)
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Message")
                            }
                        }
                    }
                }

                // Filter chips (Locked chats are intentionally hidden inside the Locked Chats folder)
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    listOf("All", "Unread", "Pinned", "Direct", "Groups").forEach { filter ->
                        FilterChip(
                            selected = activeFilter == filter,
                            onClick = { activeFilter = filter },
                            label = { Text(filter) }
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
                        val lockedRooms = remember(chatsState.data, chatPrefsMap) {
                            chatsState.data.filter { chatPrefsMap[it.id]?.locked == true }
                        }
                        val unlockedFiltered = remember(chatsState.data, chatPrefsMap, searchQuery, activeFilter, currentUserId) {
                            chatsState.data
                                .filter { room ->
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
                                    val resolvedName = resolveChatTitle(room, currentUserId)
                                    val matchesQuery = searchQuery.isBlank() ||
                                        resolvedName.contains(searchQuery, ignoreCase = true) ||
                                        room.lastMessageText.contains(searchQuery, ignoreCase = true) ||
                                        room.participantHandles.values.any { it.contains(cleanIdCandidate, ignoreCase = true) }
                                    matchesFilter && matchesQuery
                                }
                                .sortedByDescending { room ->
                                    if (chatPrefsMap[room.id]?.pinned == true) 1 else 0
                                }
                        }

                        if (unlockedFiltered.isEmpty() && lockedRooms.isEmpty()) {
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
                                if (lockedRooms.isNotEmpty() && searchQuery.isBlank()) {
                                    item(key = "locked_chats_folder") {
                                        Surface(
                                            onClick = {
                                                if (lockedChatsUnlocked) onLockLockedFolder()
                                                else onRequestUnlockLockedChats()
                                            },
                                            shape = RoundedCornerShape(18.dp),
                                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.75f),
                                            border = BorderStroke(
                                                1.dp,
                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)
                                            ),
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
                                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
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
                                            val isBlocked = peerId != null && peerId in blockedIds

                                            ChatRoomCard(
                                                room = room,
                                                currentUserId = currentUserId,
                                                isPinned = pref?.pinned == true,
                                                isMuted = pref?.muted == true,
                                                isLocked = true,
                                                isBlocked = isBlocked,
                                                unreadCount = room.unreadCounts[currentUserId] ?: 0L,
                                                onClick = { onOpenChat(room.id) },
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
                                    val isBlocked = peerId != null && peerId in blockedIds

                                    ChatRoomCard(
                                        room = room,
                                        currentUserId = currentUserId,
                                        isPinned = pref?.pinned == true,
                                        isMuted = pref?.muted == true,
                                        isLocked = false,
                                        isBlocked = isBlocked,
                                        unreadCount = room.unreadCounts[currentUserId] ?: 0L,
                                        onClick = { onOpenChat(room.id) },
                                        onTogglePin = { onTogglePin(room.id, !(pref?.pinned ?: false)) },
                                        onToggleMute = { onToggleMute(room.id, !(pref?.muted ?: false)) },
                                        onDeleteRequest = { roomPendingDelete = room }
                                    )
                                }
                                item { Spacer(modifier = Modifier.height(72.dp)) }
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
        AlertDialog(
            onDismissRequest = { roomPendingDelete = null },
            title = { Text("Delete Chat?") },
            text = { Text("Remove '${resolveChatTitle(room, currentUserId)}' and its messages?") },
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
}

fun resolveChatTitle(room: ChatRoom, currentUserId: String): String {
    if (room.roomType == "direct" && room.participantIds.size == 2) {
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
    isPinned: Boolean,
    isMuted: Boolean,
    isLocked: Boolean,
    isBlocked: Boolean,
    unreadCount: Long,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onDeleteRequest: () -> Unit
) {
    val displayTitle = resolveChatTitle(room, currentUserId)
    val isSelfNotes = room.roomType == "direct" && room.participantIds.size == 1
    val accent = (room.id.hashCode().let { if (it < 0) -it else it } % 8).toLong()
    val avatarEmoji = when {
        isSelfNotes -> "📝"
        room.roomType == "group" -> "👥"
        else -> "💬"
    }
    var cardMenuExpanded by remember { mutableStateOf(false) }

    val nowMs = remember(room.typingMap) { System.currentTimeMillis() }
    val someoneTyping = remember(room.typingMap, currentUserId, nowMs) {
        room.typingMap.entries.any { (uid, raw) ->
            uid != currentUserId && (nowMs - (raw.split("|").getOrNull(1)?.toLongOrNull() ?: 0L) <= 10_000L)
        }
    }

    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isPinned) 3.dp else 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .testTag("chat_room_card_${room.id}")
    ) {
        Row(
            modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            ChatgramAvatar(emoji = avatarEmoji, accentIndex = accent, size = 50.dp)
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
                            fontWeight = FontWeight.SemiBold,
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
                    Text(
                        text = when {
                            someoneTyping -> "typing…"
                            room.lastMessageSenderName.isNotBlank() && room.roomType == "group" ->
                                "${room.lastMessageSenderName}: ${room.lastMessageText}"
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
