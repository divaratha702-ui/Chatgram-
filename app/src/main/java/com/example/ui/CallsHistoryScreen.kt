package com.example.ui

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
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallMissed
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import com.example.data.UiState
import com.example.ui.theme.OnlineGreen

@Composable
fun CallsHistoryScreen(
    currentUserId: String,
    callHistoryState: UiState<List<CallSession>>,
    chatsState: UiState<List<ChatRoom>>,
    onStartCall: (ChatRoom, String) -> Unit
) {
    val rooms = (chatsState as? UiState.Success)?.data.orEmpty()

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
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Text(
                    text = stringResource(R.string.tab_calls),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Voice & video calls with your Chatgram contacts",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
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
                                val peerName = if (isOutgoing) call.calleeName else call.callerName
                                val isVideo = call.callType == "video"
                                val isMissedOrDeclined = call.status == "declined" ||
                                    (call.status == "ended" && call.startedAt == null)
                                val matchingRoom = rooms.firstOrNull { it.id == call.chatId }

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
                                        modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 12.dp, bottom = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        ChatgramAvatar(
                                            emoji = if (isVideo) "📹" else "📞",
                                            accentIndex = (call.id.hashCode().let { if (it < 0) -it else it } % 8).toLong(),
                                            size = 48.dp,
                                            hasRing = true
                                        )
                                        Spacer(modifier = Modifier.width(12.dp))
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = peerName.ifBlank { "Chatgram Call" },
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
}
