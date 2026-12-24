package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.CallSession
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.ui.theme.OnlineGreen

@Composable
fun CallsHistoryScreen(
    currentUserId: String,
    callHistoryState: UiState<List<CallSession>>,
    chatsState: UiState<List<ChatRoom>>,
    peerProfiles: Map<String, PublicProfile> = emptyMap(),
    onStartCall: (ChatRoom, String) -> Unit,
    onDeleteCall: (CallSession) -> Unit,
    onClearAllCalls: (List<CallSession>) -> Unit,
    onBack: () -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val rooms = (chatsState as? UiState.Success)?.data.orEmpty()
    val allCalls = (callHistoryState as? UiState.Success)?.data.orEmpty()
    val hasRemovableCalls = allCalls.any { it.status != "ringing" && it.status != "active" }

    var confirmClearAll by remember { mutableStateOf(false) }
    var callPendingDelete by remember { mutableStateOf<CallSession?>(null) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        ChatgramAuroraBackdrop()

        Column(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .statusBarsPadding()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 6.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("calls_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = stringResource(R.string.back)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = stringResource(R.string.tab_calls),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "Voice & video calls with your Chato contacts",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (hasRemovableCalls) {
                    IconButton(
                        onClick = { confirmClearAll = true },
                        modifier = Modifier.testTag("clear_all_calls_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear call history",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            when (callHistoryState) {
                is UiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                            text = callHistoryState.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is UiState.Success -> {
                    val calls = callHistoryState.data
                    if (calls.isEmpty()) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Filled.Call,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(34.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(14.dp))
                            Text(
                                text = "No calls yet",
                                style = MaterialTheme.typography.titleLarge
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Open any direct chat to start a live voice or video call.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        LazyColumn(
                            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(calls, key = { it.id }) { call ->
                                val isOutgoing = call.callerId == currentUserId
                                val matchingRoom = rooms.firstOrNull { it.id == call.chatId }
                                val peerId = if (isOutgoing) call.calleeId else call.callerId
                                val peerHandle = matchingRoom?.participantHandles?.get(peerId)
                                    ?: if (!isOutgoing) call.callerHandle else ""
                                val peerProfile = peerProfiles[peerId]
                                    ?: peerHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
                                val peerName = peerProfile?.displayName?.ifBlank { null }
                                    ?: if (isOutgoing) call.calleeName else call.callerName
                                val isVideo = call.callType == "video"
                                val isMissedOrDeclined = call.status == "declined" ||
                                    (call.status == "ended" && call.startedAt == null)
                                val isOngoingCall = call.status == "ringing" || call.status == "active"

                                val durationLabel = if (call.startedAt != null && call.endedAt != null) {
                                    val secs = ((call.endedAt.toDate().time - call.startedAt.toDate().time) / 1000L)
                                        .coerceAtLeast(0L)
                                    "%d:%02d".format(secs / 60L, secs % 60L)
                                } else {
                                    null
                                }

                                val statusText = when {
                                    call.status == "ringing" -> if (isOutgoing) "Ringing…" else "Incoming…"
                                    call.status == "active" -> "Ongoing"
                                    call.status == "declined" -> "Declined"
                                    durationLabel != null -> "${if (isOutgoing) "Outgoing" else "Incoming"} · $durationLabel"
                                    isOutgoing -> "Outgoing · No answer"
                                    else -> "Missed call"
                                }

                                NeonGlassCard(
                                    shape = RoundedCornerShape(22.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("call_history_item_${call.id}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ChatgramAvatar(
                                            emoji = peerProfile?.avatarEmoji?.ifBlank { null }
                                                ?: if (isVideo) "📹" else "📞",
                                            accentIndex = peerProfile?.accentIndex
                                                ?: (call.id.hashCode().let { if (it < 0) -it else it } % 8).toLong(),
                                            size = 48.dp,
                                            hasRing = true,
                                            imageBase64 = peerProfile?.avatarImageBase64.orEmpty()
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = peerName.ifBlank { "Chato Call" },
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Spacer(modifier = Modifier.height(3.dp))
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Icon(
                                                    imageVector = when {
                                                        isMissedOrDeclined && !isOutgoing -> Icons.AutoMirrored.Filled.CallMissed
                                                        isOutgoing -> Icons.AutoMirrored.Filled.CallMade
                                                        else -> Icons.AutoMirrored.Filled.CallReceived
                                                    },
                                                    contentDescription = null,
                                                    tint = when {
                                                        isMissedOrDeclined -> MaterialTheme.colorScheme.error
                                                        else -> OnlineGreen
                                                    },
                                                    modifier = Modifier.size(15.dp)
                                                )
                                                Text(
                                                    text = "$statusText · ${formatRelativeTimestamp(call.createdAt)}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (isMissedOrDeclined) MaterialTheme.colorScheme.error
                                                    else MaterialTheme.colorScheme.onSurfaceVariant,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                        }
                                        if (matchingRoom != null) {
                                            IconButton(onClick = { onStartCall(matchingRoom, "audio") }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Call,
                                                    contentDescription = "Voice callback",
                                                    tint = MaterialTheme.colorScheme.primary
                                                )
                                            }
                                            IconButton(onClick = { onStartCall(matchingRoom, "video") }) {
                                                Icon(
                                                    imageVector = Icons.Filled.Videocam,
                                                    contentDescription = "Video callback",
                                                    tint = MaterialTheme.colorScheme.secondary
                                                )
                                            }
                                        }
                                        if (!isOngoingCall) {
                                            IconButton(
                                                onClick = { callPendingDelete = call },
                                                modifier = Modifier.testTag("delete_call_${call.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Filled.DeleteOutline,
                                                    contentDescription = "Delete call log",
                                                    tint = MaterialTheme.colorScheme.error
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(72.dp)) }
                        }
                    }
                }
            }
        }
    }

    callPendingDelete?.let { target ->
        val isTargetOutgoing = target.callerId == currentUserId
        val targetPeerId = if (isTargetOutgoing) target.calleeId else target.callerId
        val targetRoom = rooms.firstOrNull { it.id == target.chatId }
        val targetHandle = targetRoom?.participantHandles?.get(targetPeerId)
            ?: if (!isTargetOutgoing) target.callerHandle else ""
        val targetProfile = peerProfiles[targetPeerId]
            ?: targetHandle.takeIf { it.isNotBlank() }?.let { peerProfiles[it.lowercase()] }
        val peer = targetProfile?.displayName?.ifBlank { null }
            ?: if (isTargetOutgoing) target.calleeName else target.callerName
        AlertDialog(
            onDismissRequest = { callPendingDelete = null },
            title = { Text("Delete Call Log?") },
            text = { Text("Remove this call entry with ${peer.ifBlank { "contact" }} from call history?") },
            confirmButton = {
                Button(
                    onClick = {
                        val toDelete = target
                        callPendingDelete = null
                        onDeleteCall(toDelete)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Delete")
                }
            },
            dismissButton = {
                TextButton(onClick = { callPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    if (confirmClearAll) {
        AlertDialog(
            onDismissRequest = { confirmClearAll = false },
            title = { Text("Clear Call History?") },
            text = { Text("Remove all finished call logs from your call history?") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClearAll = false
                        onClearAllCalls(allCalls)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Clear All")
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClearAll = false }) {
                    Text("Cancel")
                }
            }
        )
    }
}
