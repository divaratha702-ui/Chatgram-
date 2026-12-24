package com.example.ui

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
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
import androidx.compose.material.icons.filled.Download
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
import androidx.compose.material.icons.filled.ScheduleSend
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Timer
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.Wallpaper
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.R
import com.example.data.ActiveChatWallpaperState
import com.example.data.ChatMessage
import com.example.data.ChatPreference
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.media.ChatgramMediaHelper
import com.example.media.VoiceNotePlayer
import com.example.media.VoiceNoteRecorder
import com.example.ui.theme.OnlineGreen
import com.google.firebase.Timestamp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatDetailScreen(
    currentUserId: String,
    room: ChatRoom?,
    peerProfile: PublicProfile?,
    peerProfiles: Map<String, PublicProfile> = emptyMap(),
    chatPref: ChatPreference?,
    wallpaperState: ActiveChatWallpaperState,
    isPeerBlocked: Boolean,
    messagesState: UiState<List<ChatMessage>>,
    uploadProgress: UploadProgressState? = null,
    onBack: () -> Unit,
    onRespondChatRequest: (ChatRoom, Boolean) -> Unit,
    onSendMessage: (ChatRoom, String, ChatMessage?, Timestamp?) -> Unit,
    onSendScheduledNow: (ChatRoom, ChatMessage) -> Unit,
    onSendMediaMessage: (ChatRoom, String, String, String, String, String, Long, ChatMessage?, Boolean) -> Unit,
    onSendFileOrVideoUri: (ChatRoom, Uri, Boolean, String, ChatMessage?) -> Unit,
    onDownloadChunkedMedia: (String, ChatMessage, (File) -> Unit) -> Unit,
    onMarkViewOnceViewed: (String, ChatMessage) -> Unit,
    onEditMessage: (ChatRoom, ChatMessage, String, Boolean) -> Unit,
    onToggleReaction: (String, ChatMessage, String) -> Unit,
    onDeleteMessage: (String, String) -> Unit,
    onDeleteMessageForMe: (String, ChatMessage) -> Unit,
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
    var photoMenuExpanded by remember { mutableStateOf(false) }
    var pendingViewOncePhoto by remember { mutableStateOf(false) }
    var confirmClearMessages by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var showPollDialog by remember { mutableStateOf(false) }
    var showDisappearingDialog by remember { mutableStateOf(false) }
    var showStarredSheet by remember { mutableStateOf(false) }
    var showScheduleDialog by remember { mutableStateOf(false) }

    var showSearchBar by remember { mutableStateOf(false) }
    var messageSearchQuery by remember { mutableStateOf("") }
    var fullscreenImageBase64 by remember { mutableStateOf<String?>(null) }
    var fullscreenImageIsDp by remember { mutableStateOf(false) }
    var fullscreenViewOnceMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var fullscreenVideoPayload by remember { mutableStateOf<Triple<File, String, String>?>(null) }
    var activeFilePreviewPayload by remember { mutableStateOf<Triple<File, String, String>?>(null) }
    var pendingCameraAction by remember { mutableStateOf<String?>(null) }
    var pendingCameraCaptureUri by remember { mutableStateOf<Uri?>(null) }
    var showContactDpDialog by remember { mutableStateOf(false) }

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
                        onSendMediaMessage(room, "Voice note (${dur}s)", "audio", b64, "voice.m4a", "audio/mp4", dur, replyingTo, false)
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
        val isViewOnce = pendingViewOncePhoto
        pendingViewOncePhoto = false
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ChatgramMediaHelper.compressImageUriToBase64(context, uri, maxDimension = 720)
                }
                res.onSuccess { b64 ->
                    val caption = draft.trim().ifBlank { if (isViewOnce) "View-Once Photo" else "Photo" }
                    draft = ""
                    val reply = replyingTo
                    replyingTo = null
                    onSendMediaMessage(targetRoom, caption, "image", b64, "photo.jpg", "image/jpeg", 0L, reply, isViewOnce)
                }.onFailure {
                    onNotify(it.localizedMessage ?: "Could not process image")
                }
            }
        }
    }

    val videoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val targetRoom = room ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val caption = draft.trim()
            draft = ""
            val reply = replyingTo
            replyingTo = null
            onSendFileOrVideoUri(targetRoom, uri, true, caption, reply)
        }
    }

    val takePictureLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture()
    ) { saved ->
        val targetRoom = room
        val uri = pendingCameraCaptureUri
        pendingCameraCaptureUri = null
        if (saved && targetRoom != null && uri != null) {
            val isViewOnce = pendingViewOncePhoto
            pendingViewOncePhoto = false
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ChatgramMediaHelper.compressImageUriToBase64(context, uri, maxDimension = 960)
                }
                res.onSuccess { b64 ->
                    val caption = draft.trim().ifBlank { if (isViewOnce) "View-Once Photo" else "Photo" }
                    draft = ""
                    val reply = replyingTo
                    replyingTo = null
                    onSendMediaMessage(targetRoom, caption, "image", b64, "photo.jpg", "image/jpeg", 0L, reply, isViewOnce)
                }.onFailure {
                    onNotify(it.localizedMessage ?: "Could not process captured photo")
                }
            }
        }
    }

    val captureVideoLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CaptureVideo()
    ) { saved ->
        val targetRoom = room
        val uri = pendingCameraCaptureUri
        pendingCameraCaptureUri = null
        if (saved && targetRoom != null && uri != null) {
            val caption = draft.trim()
            draft = ""
            val reply = replyingTo
            replyingTo = null
            onSendFileOrVideoUri(targetRoom, uri, true, caption, reply)
        }
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val camOk = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        val micOk = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        val action = pendingCameraAction
        pendingCameraAction = null
        val targetRoom = room
        when (action) {
            "take_photo" -> {
                if (camOk) {
                    runCatching {
                        val uri = ChatgramMediaHelper.createCameraCaptureUri(context, isVideo = false)
                        pendingCameraCaptureUri = uri
                        takePictureLauncher.launch(uri)
                    }.onFailure { onNotify("Could not open camera") }
                } else {
                    onNotify("Camera permission denied. Enable it in App Settings.")
                }
            }
            "record_video" -> {
                if (camOk && micOk) {
                    runCatching {
                        val uri = ChatgramMediaHelper.createCameraCaptureUri(context, isVideo = true)
                        pendingCameraCaptureUri = uri
                        captureVideoLauncher.launch(uri)
                    }.onFailure { onNotify("Could not open video camera") }
                } else {
                    onNotify("Camera & Microphone permissions are required to record video.")
                }
            }
            "video_call" -> {
                if (camOk && micOk && targetRoom != null) {
                    onStartCall(targetRoom, "video")
                } else {
                    onNotify("Enable Camera & Microphone permissions in App Settings for video calls.")
                }
            }
        }
    }

    val filePickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri: Uri? ->
        val targetRoom = room ?: return@rememberLauncherForActivityResult
        if (uri != null) {
            val reply = replyingTo
            replyingTo = null
            onSendFileOrVideoUri(targetRoom, uri, false, "", reply)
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

    var nowMs by remember(room?.typingMap) { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(room?.typingMap, currentUserId) {
        val map = room?.typingMap.orEmpty()
        val hasRemoteTyper = map.keys.any { it != currentUserId }
        while (hasRemoteTyper) {
            nowMs = System.currentTimeMillis()
            val anyActive = map.entries.any { (uid, raw) ->
                uid != currentUserId && (nowMs - (raw.split("|").getOrNull(1)?.toLongOrNull() ?: 0L) <= 10_000L)
            }
            if (!anyActive) break
            delay(2000L)
        }
    }
    val activeTypers = remember(room?.typingMap, currentUserId, nowMs) {
        room?.typingMap.orEmpty().entries.mapNotNull { (uid, raw) ->
            if (uid == currentUserId) return@mapNotNull null
            val parts = raw.split("|")
            val name = parts.firstOrNull().orEmpty().ifBlank { "Someone" }
            val ts = parts.getOrNull(1)?.toLongOrNull() ?: 0L
            if (nowMs - ts <= 10_000L) name else null
        }
    }

    val title = room?.let { resolveChatTitle(it, currentUserId, peerProfile) } ?: "Chat"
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

    fun exportChatHistory() {
        val targetRoom = room ?: return
        if (allMessages.isEmpty()) {
            onNotify("No messages to export")
            return
        }
        scope.launch {
            val result = withContext(Dispatchers.IO) {
                runCatching {
                    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.getDefault())
                    val sb = StringBuilder()
                    sb.appendLine("Chato Export: $title")
                    sb.appendLine("Exported on: ${fmt.format(Date())}")
                    sb.appendLine("====================================")
                    allMessages.forEach { msg ->
                        val dateStr = msg.createdAt?.toDate()?.let { fmt.format(it) } ?: "Recent"
                        val body = when {
                            msg.viewOnce -> "[View-Once Photo]"
                            msg.messageType == "image" -> "[Photo] ${msg.text}"
                            msg.messageType == "audio" -> "[Voice Note ${msg.mediaDurationSec}s]"
                            msg.messageType == "file" -> "[File: ${msg.fileName}]"
                            msg.messageType == "poll" -> "[Poll] ${msg.text}"
                            else -> msg.text
                        }
                        val liveSender = peerProfiles[msg.senderId]?.displayName?.ifBlank { null }
                            ?: if (isDirectPeer && msg.senderId != currentUserId) peerProfile?.displayName?.ifBlank { null } else null
                        sb.appendLine("[$dateStr] ${liveSender ?: msg.senderName}: $body")
                    }
                    val dir = File(context.cacheDir, "exports").apply { mkdirs() }
                    val file = File(dir, "chato_${targetRoom.id}.txt")
                    file.writeText(sb.toString())
                    FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                }
            }
            result.onSuccess { uri ->
                val shareIntent = Intent(Intent.ACTION_SEND).apply {
                    type = "text/plain"
                    putExtra(Intent.EXTRA_SUBJECT, "Chato Export - $title")
                    putExtra(Intent.EXTRA_STREAM, uri)
                    addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                }
                context.startActivity(Intent.createChooser(shareIntent, "Export Chat"))
            }.onFailure {
                onNotify(it.localizedMessage ?: "Export failed")
            }
        }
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
                    val isSelfNotes = room != null && room.roomType == "direct" && room.participantIds.size == 1
                    val dpAccent = peerProfile?.accentIndex
                        ?: ((room?.id?.hashCode()?.let { if (it < 0) -it else it } ?: 0) % 8).toLong()
                    val dpEmoji = when {
                        isSelfNotes -> "📝"
                        room?.roomType == "group" -> "👥"
                        else -> peerProfile?.avatarEmoji?.ifBlank { "💬" } ?: "💬"
                    }
                    val dpImage = if (isDirectPeer) peerProfile?.avatarImageBase64.orEmpty() else ""
                    val showLiveDot = presence?.isLiveOnline == true && activeTypers.isEmpty() && !isPeerBlocked

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable(enabled = room != null) {
                                when {
                                    dpImage.isNotBlank() -> {
                                        fullscreenImageIsDp = true
                                        fullscreenImageBase64 = dpImage
                                    }
                                    room?.roomType == "group" -> onOpenGroupMembers()
                                    else -> showContactDpDialog = true
                                }
                            }
                            .testTag("chat_header_dp_row")
                    ) {
                        ChatgramAvatar(
                            emoji = dpEmoji,
                            accentIndex = dpAccent,
                            size = 36.dp,
                            hasRing = false,
                            showOnlineDot = showLiveDot,
                            imageBase64 = dpImage
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (subtitle.isNotBlank()) {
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
                    if (isDirectPeer && room != null && !isPeerBlocked && room.requestStatus != "pending") {
                        IconButton(onClick = { onStartCall(room, "audio") }) {
                            Icon(Icons.Filled.Call, contentDescription = "Voice Call")
                        }
                        IconButton(onClick = {
                            val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                            val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (camOk && micOk) {
                                onStartCall(room, "video")
                            } else {
                                pendingCameraAction = "video_call"
                                cameraPermissionLauncher.launch(
                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                )
                            }
                        }) {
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
                                DropdownMenuItem(
                                    text = { Text("Export Chat (.txt)") },
                                    leadingIcon = { Icon(Icons.Filled.Download, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        exportChatHistory()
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            val isPendingRequest = room != null && room.roomType == "direct" && room.requestStatus == "pending"
            val isIncomingRequestForMe = isPendingRequest && room?.requestRecipientId == currentUserId
            val isOutgoingPending = isPendingRequest && room?.requestSenderId == currentUserId
                    if (isIncomingRequestForMe && room != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
                            tonalElevation = 4.dp,
                            shape = RoundedCornerShape(bottomStart = 20.dp, bottomEnd = 20.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("incoming_request_banner")
                        ) {
                            Column(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Box(
                                        modifier = Modifier.clickable(
                                            enabled = !peerProfile?.avatarImageBase64.isNullOrBlank()
                                        ) {
                                            peerProfile?.avatarImageBase64?.takeIf { it.isNotBlank() }?.let { b64 ->
                                                fullscreenImageIsDp = true
                                                fullscreenImageBase64 = b64
                                            }
                                        }
                                    ) {
                                        ChatgramAvatar(
                                            emoji = peerProfile?.avatarEmoji?.ifBlank { "💬" } ?: "💬",
                                            accentIndex = peerProfile?.accentIndex ?: 0L,
                                            size = 48.dp,
                                            hasRing = true,
                                            imageBase64 = peerProfile?.avatarImageBase64.orEmpty()
                                        )
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Message Request from ${peerProfile?.displayName ?: title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        val peerHandleText = peerProfile?.handle?.takeIf { it.isNotBlank() }
                                            ?: otherPeerId?.let { room.participantHandles[it] }.orEmpty()
                                        if (peerHandleText.isNotBlank()) {
                                            Text(
                                                text = "@$peerHandleText",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                        val about = peerProfile?.bio?.ifBlank { null }
                                            ?: peerProfile?.statusText?.ifBlank { null }
                                            ?: "This account wants to chat with you. Check their message and decide."
                                        Text(
                                            text = about,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 2,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    } else if (isOutgoingPending && room != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.85f),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.Lock,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Private account · Waiting for $title to review & accept your request.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSecondaryContainer
                                )
                            }
                        }
                    }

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
                            .clipToBounds(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        ChatWallpaperBackdrop(wallpaperState = wallpaperState)
                        Box(
                            modifier = Modifier
                                .widthIn(max = 760.dp)
                                .fillMaxSize()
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
                                            val tickState = when {
                                                !isMine || msgCreated == null || msg.isPendingSync -> MessageTickState.SENT_SINGLE
                                                peers.isEmpty() -> MessageTickState.READ_BLUE
                                                peers.any { pid ->
                                                    val peerRead = room?.lastReadAtByUser?.get(pid)
                                                    peerRead != null && peerRead >= msgCreated
                                                } -> MessageTickState.READ_BLUE
                                                peers.any { pid ->
                                                    val peerDelivered = room?.lastDeliveredAtByUser?.get(pid)
                                                    peerDelivered != null && peerDelivered >= msgCreated
                                                } -> MessageTickState.DELIVERED_DOUBLE
                                                else -> MessageTickState.SENT_SINGLE
                                            }

                                            val msgSenderProfile = if (room?.roomType == "group") {
                                                peerProfiles[msg.senderId]
                                                    ?: room.participantHandles[msg.senderId]?.lowercase()?.let { peerProfiles[it] }
                                            } else peerProfile

                                            MessageBubbleItem(
                                                message = msg,
                                                currentUserId = currentUserId,
                                                isMine = isMine,
                                                isGroup = room?.roomType == "group",
                                                tickState = tickState,
                                                isPlayingVoice = playingVoiceId == msg.id,
                                                showActions = showActions,
                                                senderProfile = msgSenderProfile,
                                                onSelectToggle = {
                                                    selectedMessageId = if (showActions) null else msg.id
                                                },
                                                onCopy = {
                                                    clipboard.setText(AnnotatedString(msg.text))
                                                    onNotify("Copied to clipboard")
                                                    selectedMessageId = null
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
                                                onDeleteForMe = {
                                                    room?.id?.let { onDeleteMessageForMe(it, msg) }
                                                    selectedMessageId = null
                                                },
                                                onOpenImage = { b64 ->
                                                    fullscreenImageIsDp = false
                                                    fullscreenImageBase64 = b64
                                                },
                                                onOpenViewOnce = { viewOnceMsg ->
                                                    fullscreenViewOnceMessage = viewOnceMsg
                                                    room?.id?.let { onMarkViewOnceViewed(it, viewOnceMsg) }
                                                },
                                                onSendScheduledNow = {
                                                    room?.let { onSendScheduledNow(it, msg) }
                                                },
                                                onToggleVoicePlay = {
                                                    voicePlayer.togglePlayback(msg.id, msg.mediaBase64) { activeId ->
                                                        playingVoiceId = activeId
                                                    }
                                                },
                                                onOpenVideo = { videoMsg ->
                                                    val cid = room?.id ?: return@MessageBubbleItem
                                                    onDownloadChunkedMedia(cid, videoMsg) { file ->
                                                        fullscreenVideoPayload = Triple(
                                                            file,
                                                            videoMsg.fileName.ifBlank { "Video" },
                                                            videoMsg.mimeType.ifBlank { "video/mp4" }
                                                        )
                                                    }
                                                },
                                                onOpenFile = {
                                                    val cid = room?.id ?: return@MessageBubbleItem
                                                    val displayLabel = msg.fileName.ifBlank { msg.text.ifBlank { "attachment" } }
                                                    if (msg.mediaChunkCount > 0L) {
                                                        onDownloadChunkedMedia(cid, msg) { file ->
                                                            activeFilePreviewPayload = Triple(
                                                                file,
                                                                displayLabel,
                                                                msg.mimeType
                                                            )
                                                        }
                                                    } else {
                                                        scope.launch {
                                                            val res = withContext(Dispatchers.IO) {
                                                                ChatgramMediaHelper.materializeBase64ToFile(
                                                                    context = context,
                                                                    messageId = msg.id,
                                                                    fileName = displayLabel,
                                                                    mimeType = msg.mimeType,
                                                                    base64 = msg.mediaBase64
                                                                )
                                                            }
                                                            res.onSuccess { file ->
                                                                activeFilePreviewPayload = Triple(file, displayLabel, msg.mimeType)
                                                            }.onFailure {
                                                                onNotify(it.localizedMessage ?: "Could not open ${msg.fileName}")
                                                            }
                                                        }
                                                    }
                                                }
                                            )
                                        }
                                    }
                                }
                            }
                        }
                        }
                    }

                    // Bottom Composer (solid surface extending through navigationBars + ime so wallpaper never bleeds underneath)
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .windowInsetsPadding(WindowInsets.navigationBars.union(WindowInsets.ime)),
                            contentAlignment = Alignment.Center
                        ) {
                            Box(
                                modifier = Modifier
                                    .widthIn(max = 760.dp)
                                    .fillMaxWidth()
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
                        } else if (isIncomingRequestForMe && room != null) {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "Accept this message request to start replying and unlock calls.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    if (otherPeerId != null) {
                                        OutlinedButton(
                                            onClick = { onToggleBlock(otherPeerId, true) },
                                            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("detail_block_request_btn")
                                        ) {
                                            Text("Block")
                                        }
                                    }
                                    OutlinedButton(
                                        onClick = { onRespondChatRequest(room, false) },
                                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                                        modifier = Modifier
                                            .weight(1f)
                                            .height(48.dp)
                                            .testTag("detail_decline_request_btn")
                                    ) {
                                        Text("Decline")
                                    }
                                    Button(
                                        onClick = { onRespondChatRequest(room, true) },
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .height(48.dp)
                                            .testTag("detail_accept_request_btn")
                                    ) {
                                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Accept")
                                    }
                                }
                            }
                        } else {
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 10.dp, vertical = 8.dp)
                            ) {
                                AnimatedVisibility(visible = uploadProgress != null) {
                                    uploadProgress?.let { prog ->
                                        Surface(
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                                            shape = RoundedCornerShape(14.dp),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(bottom = 8.dp)
                                        ) {
                                            Column(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalArrangement = Arrangement.spacedBy(4.dp)
                                            ) {
                                                Text(
                                                    text = if (prog.totalBytes > 0L) {
                                                        "${prog.fileName} · ${(prog.fraction * 100).toInt()}%"
                                                    } else {
                                                        "${prog.fileName}…"
                                                    },
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                if (prog.totalBytes > 0L) {
                                                    LinearProgressIndicator(
                                                        progress = { prog.fraction },
                                                        modifier = Modifier.fillMaxWidth()
                                                    )
                                                } else {
                                                    LinearProgressIndicator(modifier = Modifier.fillMaxWidth())
                                                }
                                            }
                                        }
                                    }
                                }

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
                                                            reply,
                                                            false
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
                                        Box {
                                            IconButton(
                                                onClick = { photoMenuExpanded = true },
                                                enabled = room != null,
                                                modifier = Modifier.testTag("photo_options_button")
                                            ) {
                                                Icon(Icons.Filled.PhotoCamera, contentDescription = "Send Photo")
                                            }
                                            DropdownMenu(
                                                expanded = photoMenuExpanded,
                                                onDismissRequest = { photoMenuExpanded = false }
                                            ) {
                                                DropdownMenuItem(
                                                    text = { Text("Take Photo (Camera)") },
                                                    leadingIcon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                                                    onClick = {
                                                        photoMenuExpanded = false
                                                        pendingViewOncePhoto = false
                                                        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                                        if (camOk) {
                                                            runCatching {
                                                                val uri = ChatgramMediaHelper.createCameraCaptureUri(context, isVideo = false)
                                                                pendingCameraCaptureUri = uri
                                                                takePictureLauncher.launch(uri)
                                                            }.onFailure { onNotify("Could not open camera") }
                                                        } else {
                                                            pendingCameraAction = "take_photo"
                                                            cameraPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA))
                                                        }
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Record Video (Camera)") },
                                                    leadingIcon = { Icon(Icons.Filled.Videocam, contentDescription = null) },
                                                    onClick = {
                                                        photoMenuExpanded = false
                                                        val camOk = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                                                        val micOk = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                                        if (camOk && micOk) {
                                                            runCatching {
                                                                val uri = ChatgramMediaHelper.createCameraCaptureUri(context, isVideo = true)
                                                                pendingCameraCaptureUri = uri
                                                                captureVideoLauncher.launch(uri)
                                                            }.onFailure { onNotify("Could not open video camera") }
                                                        } else {
                                                            pendingCameraAction = "record_video"
                                                            cameraPermissionLauncher.launch(
                                                                arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                                            )
                                                        }
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Send Photo (Gallery)") },
                                                    leadingIcon = { Icon(Icons.Filled.PhotoCamera, contentDescription = null) },
                                                    onClick = {
                                                        photoMenuExpanded = false
                                                        pendingViewOncePhoto = false
                                                        photoPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("Send Video (Gallery)") },
                                                    leadingIcon = { Icon(Icons.Filled.VideoLibrary, contentDescription = null) },
                                                    onClick = {
                                                        photoMenuExpanded = false
                                                        videoPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly)
                                                        )
                                                    }
                                                )
                                                DropdownMenuItem(
                                                    text = { Text("View-Once Photo (1️⃣)") },
                                                    leadingIcon = { Icon(Icons.Filled.Timer, contentDescription = null) },
                                                    onClick = {
                                                        photoMenuExpanded = false
                                                        pendingViewOncePhoto = true
                                                        photoPickerLauncher.launch(
                                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                                        )
                                                    }
                                                )
                                            }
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
                                        if (draft.isNotBlank() && !isEditing) {
                                            IconButton(
                                                onClick = { showScheduleDialog = true },
                                                enabled = room != null,
                                                modifier = Modifier.testTag("schedule_message_button")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.ScheduleSend,
                                                    contentDescription = "Schedule message",
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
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
                                                            onSendMessage(room, msgText, reply, null)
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
            subtitle = if (fullscreenImageIsDp) "$title · Profile Photo" else "",
            protectScreenshot = fullscreenImageIsDp,
            onDismiss = {
                fullscreenImageBase64 = null
                fullscreenImageIsDp = false
            }
        )
    }

    fullscreenViewOnceMessage?.let { viewOnceMsg ->
        FullScreenImageDialog(
            base64 = viewOnceMsg.mediaBase64,
            subtitle = "1️⃣ View-Once Photo",
            protectScreenshot = true,
            onDismiss = { fullscreenViewOnceMessage = null }
        )
    }

    fullscreenVideoPayload?.let { (file, label, mime) ->
        FullScreenVideoDialog(
            videoFile = file,
            title = label,
            onSaveToDownloads = {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        ChatgramMediaHelper.saveFileToDownloads(context, file, label, mime)
                    }
                    saved.onSuccess { path ->
                        onNotify("Saved to $path")
                    }.onFailure {
                        onNotify(it.localizedMessage ?: "Could not save video")
                    }
                }
            },
            onOpenExternal = {
                ChatgramMediaHelper.openLocalFile(context, file, mime)
                    .onFailure { onNotify("No video player found for $label") }
            },
            onDismiss = { fullscreenVideoPayload = null }
        )
    }

    activeFilePreviewPayload?.let { (file, label, mime) ->
        InAppFileViewerDialog(
            file = file,
            displayName = label,
            mimeType = mime,
            onCopyText = { copied ->
                clipboard.setText(AnnotatedString(copied))
                onNotify("Copied file contents")
            },
            onSaveToDownloads = {
                scope.launch {
                    val saved = withContext(Dispatchers.IO) {
                        ChatgramMediaHelper.saveFileToDownloads(context, file, label, mime)
                    }
                    saved.onSuccess { path ->
                        onNotify("Saved to $path")
                    }.onFailure {
                        onNotify(it.localizedMessage ?: "Could not save file")
                    }
                }
            },
            onOpenExternal = {
                ChatgramMediaHelper.openLocalFile(context, file, mime)
                    .onFailure { onNotify("No app available to open $label. Use Save instead.") }
            },
            onShare = {
                ChatgramMediaHelper.shareLocalFile(context, file, mime)
                    .onFailure { onNotify("Could not share $label") }
            },
            onDismiss = { activeFilePreviewPayload = null }
        )
    }

    if (showScheduleDialog && room != null && draft.isNotBlank()) {
        val tomorrow9AmMs = remember {
            Calendar.getInstance().apply {
                add(Calendar.DAY_OF_YEAR, 1)
                set(Calendar.HOUR_OF_DAY, 9)
                set(Calendar.MINUTE, 0)
                set(Calendar.SECOND, 0)
                set(Calendar.MILLISECOND, 0)
            }.timeInMillis
        }
        val options = remember(tomorrow9AmMs) {
            val now = System.currentTimeMillis()
            listOf(
                "In 5 minutes" to (now + 5 * 60_000L),
                "In 15 minutes" to (now + 15 * 60_000L),
                "In 1 hour" to (now + 60 * 60_000L),
                "In 3 hours" to (now + 3 * 60 * 60_000L),
                "Tomorrow at 9:00 AM" to tomorrow9AmMs
            )
        }
        AlertDialog(
            onDismissRequest = { showScheduleDialog = false },
            icon = { Icon(Icons.Filled.ScheduleSend, contentDescription = null) },
            title = { Text("Schedule Message") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "\"${draft.trim().take(80)}\"",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    options.forEach { (label, targetMs) ->
                        Surface(
                            onClick = {
                                val msgText = draft
                                val reply = replyingTo
                                draft = ""
                                replyingTo = null
                                showScheduleDialog = false
                                onTypingChanged(room.id, false)
                                onSendMessage(room, msgText, reply, Timestamp(Date(targetMs)))
                            },
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text(
                                text = label,
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium,
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showScheduleDialog = false }) {
                    Text("Cancel")
                }
            }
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
            text = { Text("This removes '${resolveChatTitle(room, currentUserId, peerProfile)}' and its messages.") },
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

    if (showContactDpDialog && room != null) {
        val isSelfNotes = room.roomType == "direct" && room.participantIds.size == 1
        val dpAccent = peerProfile?.accentIndex
            ?: ((room.id.hashCode().let { if (it < 0) -it else it }) % 8).toLong()
        val dpEmoji = when {
            isSelfNotes -> "📝"
            room.roomType == "group" -> "👥"
            else -> peerProfile?.avatarEmoji?.ifBlank { "💬" } ?: "💬"
        }
        val dpImage = if (isDirectPeer) peerProfile?.avatarImageBase64.orEmpty() else ""
        AlertDialog(
            onDismissRequest = { showContactDpDialog = false },
            title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
            text = {
                ProtectScreenCaptureEffect(enabled = true)
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    ChatgramAvatar(
                        emoji = dpEmoji,
                        accentIndex = dpAccent,
                        size = 112.dp,
                        hasRing = true,
                        showOnlineDot = presence?.isLiveOnline == true && !isPeerBlocked,
                        imageBase64 = dpImage
                    )
                    if (peerProfile?.handle?.isNotBlank() == true) {
                        Text(
                            text = "@${peerProfile.handle}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    if (peerProfile?.bio?.isNotBlank() == true) {
                        Text(
                            text = peerProfile.bio,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else if (subtitle.isNotBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = MaterialTheme.colorScheme.surfaceVariant
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Lock,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(13.dp)
                            )
                            Text(
                                text = "Screenshots blocked",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showContactDpDialog = false }) {
                    Text("Close")
                }
            }
        )
    }
}
