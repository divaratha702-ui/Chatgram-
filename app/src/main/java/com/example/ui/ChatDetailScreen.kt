package com.example.ui

import android.Manifest
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteForever
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Group
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.ChatMessage
import com.example.data.ChatPreference
import com.example.data.ChatRoom
import com.example.data.ChatWallpaper
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.media.ChatgramMediaHelper
import com.example.media.VoiceNotePlayer
import com.example.media.VoiceNoteRecorder
import com.example.ui.theme.OnlineGreen
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    currentUserId: String,
    room: ChatRoom?,
    peerProfile: PublicProfile?,
    chatPref: ChatPreference?,
    wallpaper: ChatWallpaper,
    isPeerBlocked: Boolean,
    messagesState: UiState<List<ChatMessage>>,
    onBack: () -> Unit,
    onSendMessage: (ChatRoom, String, ChatMessage?) -> Unit,
    onSendMediaMessage: (ChatRoom, String, String, String, String, String, Long, ChatMessage?) -> Unit,
    onEditMessage: (ChatRoom, ChatMessage, String, Boolean) -> Unit,
    onToggleReaction: (String, ChatMessage, String) -> Unit,
    onDeleteMessage: (String, String) -> Unit,
    onForwardRequest: (ChatMessage) -> Unit,
    onClearMessages: (ChatRoom) -> Unit,
    onDeleteChat: (ChatRoom) -> Unit,
    onTypingChanged: (String, Boolean) -> Unit,
    onMarkRead: (String) -> Unit,
    onTogglePin: (String, Boolean) -> Unit,
    onToggleMute: (String, Boolean) -> Unit,
    onToggleLock: (String, Boolean) -> Unit,
    onSetDisappearingTimer: (String, Long) -> Unit,
    onCreatePoll: (ChatRoom, String, List<String>) -> Unit,
    onVotePoll: (String, ChatMessage, Long) -> Unit,
    onToggleStar: (String, ChatMessage) -> Unit,
    onToggleBlock: (String, Boolean) -> Unit,
    onOpenGroupMembers: () -> Unit,
    onStartCall: (ChatRoom, String) -> Unit,
    onOpenWallpaperPicker: () -> Unit,
    onNotify: (String) -> Unit
) {
    BackHandler(onBack = onBack)

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var draft by remember { mutableStateOf("") }
    var replyingTo by remember { mutableStateOf<ChatMessage?>(null) }
    var editingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var selectedMessageId by remember { mutableStateOf<String?>(null) }
    var menuExpanded by remember { mutableStateOf(false) }
    var confirmClearMessages by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showStarredSheet by remember { mutableStateOf(false) }

    var showSearchBar by remember { mutableStateOf(false) }
    var messageSearchQuery by remember { mutableStateOf("") }
    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }

    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    val voicePlayer = remember(context) { VoiceNotePlayer(context) }
    var isRecordingVoice by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableLongStateOf(0L) }
    var playingVoiceId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndDiscard()
            voicePlayer.stop()
            room?.id?.let { onTypingChanged(it, false) }
        }
    }

    LaunchedEffect(isRecordingVoice) {
        if (isRecordingVoice) {
            recordingSeconds = 0L
            while (isRecordingVoice) {
                delay(1000L)
                recordingSeconds += 1L
                if (recordingSeconds >= 45L && room != null) {
                    isRecordingVoice = false
                    val encoded = withContext(Dispatchers.IO) { voiceRecorder.stopAndEncode() }
                    encoded.onSuccess { (b64, dur) ->
                        onSendMediaMessage(room, "Voice note (${dur}s)", "audio", b64, "voice.m4a", "audio/mp4", dur, replyingTo)
                        replyingTo = null
                    }.onFailure {
                        onNotify(it.localizedMessage ?: "Voice note failed")
                    }
                }
            }
        }
    }

    val recordAudioPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            voiceRecorder.startRecording()
                .onSuccess { isRecordingVoice = true }
                .onFailure { onNotify(it.localizedMessage ?: "Could not start microphone") }
        } else {
            onNotify("Microphone permission is needed for voice notes")
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val targetRoom = room ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ChatgramMediaHelper.compressImageUriToBase64(context, uri, maxDimension = 720)
                }
                res.onSuccess { b64 ->
                    val caption = draft.trim().ifBlank { "Photo" }
                    draft = ""
                    val reply = replyingTo
                    replyingTo = null
                    onSendMediaMessage(targetRoom, caption, "image", b64, "photo.jpg", "image/jpeg", 0L, reply)
                }.onFailure {
                    onNotify(it.localizedMessage ?: "Could not process image")
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetRoom = room ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ChatgramMediaHelper.readDocumentUriToBase64(context, uri)
                }
                res.onSuccess { payload ->
                    val reply = replyingTo
                    replyingTo = null
                    onSendMediaMessage(
                        targetRoom,
                        payload.fileName,
                        "file",
                        payload.base64,
                        payload.fileName,
                        payload.mimeType,
                        0L,
                        reply
                    )
                }.onFailure {
                    onNotify(it.localizedMessage ?: "Could not attach document")
                }
            }
        }
    }

    val listState = rememberLazyListState()
    val allMessages = (messagesState as? UiState.Success)?.data.orEmpty()
    val displayedMessages = remember(allMessages, messageSearchQuery) {
        if (messageSearchQuery.isBlank()) allMessages
        else allMessages.filter {
            it.text.contains(messageSearchQuery, ignoreCase = true) ||
                it.fileName.contains(messageSearchQuery, ignoreCase = true)
        }
    }

    LaunchedEffect(allMessages.size, room?.id) {
        if (room != null && allMessages.isNotEmpty()) {
            onMarkRead(room.id)
        }
        if (messageSearchQuery.isBlank() && displayedMessages.isNotEmpty()) {
            listState.animateScrollToItem(displayedMessages.lastIndex)
        }
    }

    val isDirectPeer = room != null && room.roomType == "direct" && room.participantIds.size == 2
    val otherPeerId = if (isDirectPeer) room?.participantIds?.firstOrNull { it != currentUserId } else null
    val presence = if (isDirectPeer) formatInstagramPresence(peerProfile) else null

    val nowMs = remember(room?.typingMap) { System.currentTimeMillis() }
    val activeTypers = remember(room?.typingMap, currentUserId, nowMs) {
        room?.typingMap.orEmpty().entries.mapNotNull { (uid, raw) ->
            if (uid == currentUserId) return@mapNotNull null
            val parts = raw.split("|")
            val name = parts.firstOrNull().orEmpty().ifBlank { "Someone" }
            val ts = parts.getOrNull(1)?.toLongOrNull() ?: 0L
            if (nowMs - ts <= 10_000L) name else null
        }
    }

    val title = room?.let { resolveChatTitle(it, currentUserId) } ?: "Chat"
    val timerSuffix = when (room?.disappearingHours) {
        24L -> " · ⏱ 24h"
        168L -> " · ⏱ 7d"
        else -> ""
    }
    val baseSubtitle = when {
        room == null -> ""
        activeTypers.isNotEmpty() -> "${activeTypers.first()} is typing…"
        isPeerBlocked -> "Blocked user"
        isDirectPeer -> presence?.label ?: room.subtitle.ifBlank { "Direct message" }
        room.roomType == "group" -> "${room.participantIds.size} members" +
            if (room.joinableByCode && room.inviteCode.isNotBlank()) " · Code: ${room.inviteCode}" else ""
        room.participantIds.size == 1 -> "Personal Saved Notes"
        else -> room.subtitle
    }
    val subtitle = if (baseSubtitle.isNotBlank() && timerSuffix.isNotBlank() && activeTypers.isEmpty()) {
        "$baseSubtitle$timerSuffix"
    } else {
        baseSubtitle
    }

    Scaffold(
        contentWindowInsets = WindowInsets.statusBars,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("chat_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.back)
                        )
                    }
                },
                title = {
                    Column {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (subtitle.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (presence?.isLiveOnline == true && activeTypers.isEmpty() && !isPeerBlocked) {
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(OnlineGreen)
                                    )
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = when {
                                        activeTypers.isNotEmpty() -> MaterialTheme.colorScheme.primary
                                        isPeerBlocked -> MaterialTheme.colorScheme.error
                                        presence?.isLiveOnline == true -> OnlineGreen
                                        else -> MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (isDirectPeer && room != null && !isPeerBlocked) {
                        IconButton(onClick = { onStartCall(room, "audio") }) {
                            Icon(Icons.Filled.Call, contentDescription = "Voice Call")
                        }
                        IconButton(onClick = { onStartCall(room, "video") }) {
                            Icon(Icons.Filled.Videocam, contentDescription = "Video Call")
                        }
                    }
                    IconButton(onClick = {
                        showSearchBar = !showSearchBar
                        if (!showSearchBar) messageSearchQuery = ""
                    }) {
                        Icon(Icons.Filled.Search, contentDescription = "Search messages")
                    }
                    if (room != null) {
                        Box {
                            IconButton(
                                onClick = { menuExpanded = true },
                                modifier = Modifier.testTag("chat_detail_menu_button")
                            ) {
                                Icon(Icons.Filled.MoreVert, contentDescription = "Chat options")
                            }
                            DropdownMenu(
                                expanded = menuExpanded,
                                onDismissRequest = { menuExpanded = false }
                            ) {
                                DropdownMenuItem(
                                    text = { Text(if (chatPref?.pinned == true) "Unpin Chat" else "Pin Chat") },
                                    leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onTogglePin(room.id, !(chatPref?.pinned ?: false))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (chatPref?.muted == true) "Unmute Alerts" else "Mute Alerts") },
                                    leadingIcon = {
                                        Icon(
                                            if (chatPref?.muted == true) Icons.Filled.Notifications else Icons.Filled.NotificationsOff,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleMute(room.id, !(chatPref?.muted ?: false))
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(if (chatPref?.locked == true) "Unlock Chat" else "Lock Chat") },
                                    leadingIcon = {
                                        Icon(
                                            if (chatPref?.locked == true) Icons.Filled.LockOpen else Icons.Filled.Lock,
                                            contentDescription = null
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        onToggleLock(room.id, !(chatPref?.locked ?: false))
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        val timerLabel = when (room.disappearingHours) {
                                            24L -> "Disappearing (24h)"
                                            168L -> "Disappearing (7d)"
                                            else -> "Disappearing Messages"
                                        }
                                        Text(timerLabel)
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showDisappearingDialog = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Create Poll") },
                                    leadingIcon = { Icon(Icons.Filled.Poll, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showPollDialog = true
                                    }
                                )
                                val starredCount = allMessages.count { currentUserId in it.starredBy }
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (starredCount > 0) "Starred Messages ($starredCount)"
                                            else "Starred Messages"
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Filled.Star, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        showStarredSheet = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Chat Wallpaper") },
                                    leadingIcon = { Icon(Icons.Filled.Wallpaper, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onOpenWallpaperPicker()
                                    }
                                )
                                if (room.roomType == "group") {
                                    DropdownMenuItem(
                                        text = { Text("Group Members (${room.participantIds.size})") },
                                        leadingIcon = { Icon(Icons.Filled.Group, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onOpenGroupMembers()
                                        }
                                    )
                                    if (room.joinableByCode && room.inviteCode.isNotBlank()) {
                                        DropdownMenuItem(
                                            text = { Text("Copy Code: ${room.inviteCode}") },
                                            leadingIcon = { Icon(Icons.Filled.ContentCopy, contentDescription = null) },
                                            onClick = {
                                                menuExpanded = false
                                                clipboard.setText(AnnotatedString(room.inviteCode))
                                                onNotify("Copied room code: ${room.inviteCode}")
                                            }
                                        )
                                    }
                                }
                                if (otherPeerId != null) {
                                    DropdownMenuItem(
                                        text = {
                                            Text(
                                                if (isPeerBlocked) "Unblock User" else "Block User",
                                                color = if (isPeerBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                                            )
                                        },
                                        leadingIcon = { Icon(Icons.Filled.Block, contentDescription = null) },
                                        onClick = {
                                            menuExpanded = false
                                            onToggleBlock(otherPeerId, !isPeerBlocked)
                                        }
                                    )
                                }
                                DropdownMenuItem(
                                    text = { Text("Clear All Messages") },
                                    leadingIcon = { Icon(Icons.Filled.DeleteSweep, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        confirmClearMessages = true
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Delete Chat", color = MaterialTheme.colorScheme.error) },
                                    leadingIcon = {
                                        Icon(
                                            Icons.Filled.DeleteForever,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.error
                                        )
                                    },
                                    onClick = {
                                        menuExpanded = false
                                        confirmDeleteChat = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            ChatWallpaperBackdrop(wallpaper = wallpaper)

            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.TopCenter
            ) {
                Column(
                    modifier = Modifier
                        .widthIn(max = 760.dp)
                        .fillMaxSize()
                ) {
                    AnimatedVisibility(visible = showSearchBar) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            tonalElevation = 2.dp,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            OutlinedTextField(
                                value = messageSearchQuery,
                                onValueChange = { messageSearchQuery = it },
                                placeholder = { Text("Search messages in this chat…") },
                                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                                trailingIcon = {
                                    if (messageSearchQuery.isNotEmpty()) {
                                        IconButton(onClick = { messageSearchQuery = "" }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Clear")
                                        }
                                    }
                                },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp)
                            )
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    ) {
                        when (messagesState) {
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
                                        text = messagesState.message,
                                        color = MaterialTheme.colorScheme.error,
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }

                            is UiState.Success -> {
                                if (displayedMessages.isEmpty()) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            .padding(28.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                                            tonalElevation = 1.dp
                                        ) {
                                            Text(
                                                text = if (messageSearchQuery.isNotBlank()) "No matching messages."
                                                else "Say hi to kick off this conversation!",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp)
                                            )
                                        }
                                    }
                                } else {
                                    LazyColumn(
                                        state = listState,
                                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        modifier = Modifier.fillMaxSize()
                                    ) {
                                        items(displayedMessages, key = { it.id }) { msg ->
                                            val isMine = msg.senderId == currentUserId
                                            val showActions = selectedMessageId == msg.id
                                            val msgCreated = msg.createdAt
                                            val peers = room?.participantIds?.filter { it != currentUserId }.orEmpty()
                                            val isReadByPeers = if (!isMine || msgCreated == null) {
                                                false
                                            } else if (peers.isEmpty()) {
                                                true
                                            } else {
                                                peers.any { pid ->
                                                    val peerRead = room?.lastReadAtByUser?.get(pid)
                                                    peerRead != null && peerRead >= msgCreated
                                                }
                                            }

                                            MessageBubbleItem(
                                                message = msg,
                                                currentUserId = currentUserId,
                                                isMine = isMine,
                                                isGroup = room?.roomType == "group",
                                                isReadByPeers = isReadByPeers,
                                                isPlayingVoice = playingVoiceId == msg.id,
                                                showActions = showActions,
                                                onSelectToggle = {
                                                    selectedMessageId = if (showActions) null else msg.id
                                                },
                                                onReply = {
                                                    editingMessage = null
                                                    replyingTo = msg
                                                    selectedMessageId = null
                                                },
                                                onEdit = {
                                                    replyingTo = null
                                                    editingMessage = msg
                                                    draft = msg.text
                                                    selectedMessageId = null
                                                },
                                                onForward = {
                                                    selectedMessageId = null
                                                    onForwardRequest(msg)
                                                },
                                                onReact = { emoji ->
                                                    room?.id?.let { onToggleReaction(it, msg, emoji) }
                                                    selectedMessageId = null
                                                },
                                                onToggleStar = {
                                                    room?.id?.let { onToggleStar(it, msg) }
                                                    selectedMessageId = null
                                                },
                                                onVotePoll = { optionIndex ->
                                                    room?.id?.let { onVotePoll(it, msg, optionIndex) }
                                                },
                                                onDelete = {
                                                    room?.id?.let { onDeleteMessage(it, msg.id) }
                                                    selectedMessageId = null
                                                },
                                                onOpenImage = { b64 -> fullscreenImageBase64 = b64 },
                                                onToggleVoicePlay = {
                                                    voicePlayer.togglePlayback(msg.id, msg.mediaBase64) { activeId ->
                                                        playingVoiceId = activeId
                                                    }
                                                },
                                                onOpenFile = {
                                                    ChatgramMediaHelper.openFileFromBase64(
                                                        context = context,
                                                        fileName = msg.fileName.ifBlank { "attachment" },
                                                        mimeType = msg.mimeType,
                                                        base64 = msg.mediaBase64
                                                    ).onFailure {
                                                        onNotify("No app available to open ${msg.fileName}")
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Bottom Composer or Blocked Banner
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                        tonalElevation = 3.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .imePadding()
                            .navigationBarsPadding()
                    ) {
                        if (isPeerBlocked && otherPeerId != null) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "You blocked this contact.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error
                                )
                                OutlinedButton(onClick = { onToggleBlock(otherPeerId, false) }) {
                                    Text("Unblock")
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                AnimatedVisibility(visible = editingMessage != null) {
                                    editingMessage?.let { target ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.7f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.Edit,
                                                    contentDescription = null,
                                                    tint = MaterialTheme.colorScheme.secondary,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                                Spacer(modifier = Modifier.width(8.dp))
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Editing message",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.secondary,
                                                        fontWeight = FontWeight.Bold
                                                    )
                                                    Text(
                                                        text = target.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                IconButton(onClick = {
                                                    editingMessage = null
                                                    draft = ""
                                                }) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Cancel edit")
                                                }
                                            }
                                        }
                                    }
                                }

                                AnimatedVisibility(visible = replyingTo != null && editingMessage == null) {
                                    replyingTo?.let { reply ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Column(modifier = Modifier.weight(1f)) {
                                                    Text(
                                                        text = "Replying to ${reply.senderName}",
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = MaterialTheme.colorScheme.primary,
                                                        fontWeight = FontWeight.SemiBold
                                                    )
                                                    Text(
                                                        text = reply.text,
                                                        style = MaterialTheme.typography.bodySmall,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                }
                                                IconButton(onClick = { replyingTo = null }) {
                                                    Icon(Icons.Filled.Close, contentDescription = "Cancel reply")
                                                }
                                            }
                                        }
                                    }
                                }

                                if (isRecordingVoice) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 4.dp, vertical = 4.dp)
                                    ) {
                                        IconButton(onClick = {
                                            isRecordingVoice = false
                                            voiceRecorder.stopAndDiscard()
                                        }) {
                                            Icon(Icons.Filled.Close, contentDescription = "Cancel recording", tint = MaterialTheme.colorScheme.error)
                                        }
                                        Surface(
                                            shape = RoundedCornerShape(20.dp),
                                            color = MaterialTheme.colorScheme.errorContainer,
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(10.dp)
                                                        .clip(CircleShape)
                                                        .background(MaterialTheme.colorScheme.error)
                                                )
                                                Text(
                                                    text = "Recording voice… %d:%02d".format(recordingSeconds / 60L, recordingSeconds % 60L),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = MaterialTheme.colorScheme.onErrorContainer
                                                )
                                            }
                                        }
                                        Surface(
                                            onClick = {
                                                val targetRoom = room ?: return@Surface
                                                isRecordingVoice = false
                                                scope.launch {
                                                    val encoded = withContext(Dispatchers.IO) { voiceRecorder.stopAndEncode() }
                                                    encoded.onSuccess { (b64, dur) ->
                                                        val reply = replyingTo
                                                        replyingTo = null
                                                        onSendMediaMessage(
                                                            targetRoom,
                                                            "Voice note (${dur}s)",
                                                            "audio",
                                                            b64,
                                                            "voice.m4a",
                                                            "audio/mp4",
                                                            dur,
                                                            reply
                                                        )
                                                    }.onFailure {
                                                        onNotify(it.localizedMessage ?: "Voice note failed")
                                                    }
                                                }
                                            },
                                            shape = CircleShape,
                                            color = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(48.dp)
                                        ) {
                                            Box(contentAlignment = Alignment.Center) {
                                                Icon(
                                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                                    contentDescription = "Send voice note",
                                                    tint = MaterialTheme.colorScheme.onPrimary,
                                                    modifier = Modifier.size(20.dp)
                                                )
                                            }
                                        }
                                    }
                                } else {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        IconButton(
                                            onClick = {
                                                photoPickerLauncher.launch(
                                                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                )
                                            },
                                            enabled = room != null
                                        ) {
                                            Icon(Icons.Filled.PhotoCamera, contentDescription = "Send Photo")
                                        }
                                        AnimatedVisibility(visible = draft.isBlank()) {
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                IconButton(
                                                    onClick = { filePickerLauncher.launch(arrayOf("*/*")) },
                                                    enabled = room != null
                                                ) {
                                                    Icon(Icons.Filled.AttachFile, contentDescription = "Attach Document")
                                                }
                                                IconButton(
                                                    onClick = { showPollDialog = true },
                                                    enabled = room != null,
                                                    modifier = Modifier.testTag("composer_poll_button")
                                                ) {
                                                    Icon(Icons.Filled.Poll, contentDescription = "Create Poll")
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = draft,
                                            onValueChange = { next ->
                                                draft = next.take(1000)
                                                room?.id?.let { onTypingChanged(it, draft.isNotBlank()) }
                                            },
                                            placeholder = { Text(stringResource(R.string.type_message_hint)) },
                                            maxLines = 4,
                                            shape = RoundedCornerShape(24.dp),
                                            colors = OutlinedTextFieldDefaults.colors(
                                                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                focusedContainerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f)
                                            ),
                                            modifier = Modifier
                                                .weight(1f)
                                                .testTag("message_input")
                                        )

                                        val isEditing = editingMessage != null
                                        if (draft.isNotBlank() || isEditing) {
                                            Surface(
                                                onClick = {
                                                    if (room != null && draft.isNotBlank()) {
                                                        val msgText = draft
                                                        val editTarget = editingMessage
                                                        val reply = replyingTo
                                                        draft = ""
                                                        editingMessage = null
                                                        replyingTo = null
                                                        onTypingChanged(room.id, false)
                                                        if (editTarget != null) {
                                                            val isLatest = editTarget.id == allMessages.lastOrNull()?.id
                                                            onEditMessage(room, editTarget, msgText, isLatest)
                                                        } else {
                                                            onSendMessage(room, msgText, reply)
                                                        }
                                                    }
                                                },
                                                enabled = room != null && draft.isNotBlank(),
                                                shape = CircleShape,
                                                color = if (room != null && draft.isNotBlank()) {
                                                    MaterialTheme.colorScheme.primary
                                                } else {
                                                    MaterialTheme.colorScheme.surfaceVariant
                                                },
                                                modifier = Modifier
                                                    .size(48.dp)
                                                    .testTag("send_message_button")
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = if (isEditing) Icons.Filled.Check else Icons.AutoMirrored.Filled.Send,
                                                        contentDescription = if (isEditing) "Save edit" else stringResource(R.string.send_message),
                                                        tint = if (room != null && draft.isNotBlank()) {
                                                            MaterialTheme.colorScheme.onPrimary
                                                        } else {
                                                            MaterialTheme.colorScheme.onSurfaceVariant
                                                        },
                                                        modifier = Modifier.size(20.dp)
                                                    )
                                                }
                                            }
                                        } else {
                                            Surface(
                                                onClick = {
                                                    if (room == null) return@Surface
                                                    val granted = ContextCompat.checkSelfPermission(
                                                        context,
                                                        Manifest.permission.RECORD_AUDIO
                                                    ) == PackageManager.PERMISSION_GRANTED
                                                    if (granted) {
                                                        voiceRecorder.startRecording()
                                                            .onSuccess { isRecordingVoice = true }
                                                            .onFailure { onNotify(it.localizedMessage ?: "Mic unavailable") }
                                                    } else {
                                                        recordAudioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                                                    }
                                                },
                                                enabled = room != null,
                                                shape = CircleShape,
                                                color = MaterialTheme.colorScheme.secondaryContainer,
                                                modifier = Modifier.size(48.dp)
                                            ) {
                                                Box(contentAlignment = Alignment.Center) {
                                                    Icon(
                                                        imageVector = Icons.Filled.Mic,
                                                        contentDescription = "Record voice note",
                                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                                        modifier = Modifier.size(22.dp)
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
            }
        }
    }

    fullscreenImageBase64?.let { b64 ->
        FullScreenImageDialog(
            base64 = b64,
            onDismiss = { fullscreenImageBase64 = null }
        )
    }

    if (confirmClearMessages && room != null) {
        AlertDialog(
            onDismissRequest = { confirmClearMessages = false },
            title = { Text("Clear All Messages?") },
            text = { Text("This deletes every message in this chat.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearMessages = false
                        onClearMessages(room)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearMessages = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmDeleteChat && room != null) {
        AlertDialog(
            onDismissRequest = { confirmDeleteChat = false },
            title = { Text("Delete This Chat?") },
            text = { Text("This removes '${resolveChatTitle(room, currentUserId)}' and its messages.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDeleteChat = false
                        onDeleteChat(room)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteChat = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (showPollDialog && room != null) {
        PollComposerDialog(
            onDismiss = { showPollDialog = false },
            onCreatePoll = { question, options ->
                showPollDialog = false
                onCreatePoll(room, question, options)
            }
        )
    }

    if (showDisappearingDialog && room != null) {
        DisappearingTimerDialog(
            currentHours = room.disappearingHours,
            onDismiss = { showDisappearingDialog = false },
            onSelectHours = { hours ->
                showDisappearingDialog = false
                onSetDisappearingTimer(room.id, hours)
            }
        )
    }

    if (showStarredSheet) {
        StarredMessagesSheet(
            messages = allMessages,
            currentUserId = currentUserId,
            onDismiss = { showStarredSheet = false },
            onUnstar = { msg -> room?.id?.let { onToggleStar(it, msg) } }
        )
    }
}
