package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

@Keep
@IgnoreExtraProperties
data class UserAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val handle: String = "",
    val role: String = "member",
    val approvalStatus: String = "pending",
    val notificationsEnabled: Boolean = true,
    val darkThemeEnabled: Boolean = true,
    val themeColorIndex: Long = 0L,
    val appLockEnabled: Boolean = false,
    val appLockPinHash: String = "",
    val lockOnBackground: Boolean = true,
    val biometricEnabled: Boolean = false,
    val blockedUserIds: List<String> = emptyList(),
    val accountPrivacy: String = "public",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AccessRequest(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val handle: String = "",
    val passcodeHash: String = "",
    val note: String = "",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatPreference(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val wallpaperId: String = "obsidian",
    val customWallpaperBase64: String = "",
    val wallpaperDimAlpha: Long = 35L,
    val pinned: Boolean = false,
    val muted: Boolean = false,
    val locked: Boolean = false,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PublicProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val handle: String = "",
    val displayName: String = "",
    val bio: String = "",
    val statusText: String = "",
    val avatarEmoji: String = "💬",
    val avatarImageBase64: String = "",
    val accentIndex: Long = 0L,
    val presenceStatus: String = "online",
    val accountPrivacy: String = "public",
    @ServerTimestamp val lastActiveAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatRoom(
    @DocumentId val id: String = "",
    val title: String = "",
    val roomType: String = "direct",
    val createdBy: String = "",
    val participantIds: List<String> = emptyList(),
    val participantNames: Map<String, String> = emptyMap(),
    val participantHandles: Map<String, String> = emptyMap(),
    val joinableByCode: Boolean = false,
    val inviteCode: String = "",
    val subtitle: String = "",
    val lastMessageText: String = "",
    val lastMessageSenderName: String = "",
    val lastMessageSenderId: String = "",
    val typingMap: Map<String, String> = emptyMap(),
    val lastDeliveredAtByUser: Map<String, Timestamp> = emptyMap(),
    val lastReadAtByUser: Map<String, Timestamp> = emptyMap(),
    val unreadCounts: Map<String, Long> = emptyMap(),
    val disappearingHours: Long = 0L,
    val requestStatus: String = "accepted",
    val requestSenderId: String = "",
    val requestRecipientId: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val isPendingSync: Boolean = false,
    @get:Exclude val isFromCache: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val senderEmoji: String = "💬",
    val text: String = "",
    val messageType: String = "text",
    val mediaBase64: String = "",
    val mediaChunkCount: Long = 0L,
    val fileSizeBytes: Long = 0L,
    val fileName: String = "",
    val mimeType: String = "",
    val mediaDurationSec: Long = 0L,
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Long> = emptyMap(),
    val starredBy: List<String> = emptyList(),
    val hiddenBy: List<String> = emptyList(),
    val viewOnce: Boolean = false,
    val viewedBy: List<String> = emptyList(),
    val scheduledAt: Timestamp? = null,
    val expiresAt: Timestamp? = null,
    val forwarded: Boolean = false,
    val edited: Boolean = false,
    val replyToId: String = "",
    val replyToPreview: String = "",
    val replyToSender: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
    @get:Exclude val isPendingSync: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class MomentPost(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val authorHandle: String = "",
    val authorEmoji: String = "✨",
    val caption: String = "",
    val moodTag: String = "Chilling",
    val gradientIndex: Long = 0L,
    val photoBase64: String = "",
    val viewerIds: List<String> = emptyList(),
    val likedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CallSession(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val callerId: String = "",
    val callerName: String = "",
    val callerHandle: String = "",
    val calleeId: String = "",
    val calleeName: String = "",
    val callType: String = "audio",
    val status: String = "ringing",
    val participantIds: List<String> = emptyList(),
    val offerSdp: String = "",
    val answerSdp: String = "",
    val startedAt: Timestamp? = null,
    val endedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class IceCandidateRecord(
    @DocumentId val id: String = "",
    val senderId: String = "",
    val sdpMid: String = "",
    val sdpMLineIndex: Long = 0L,
    val candidate: String = "",
    val participantIds: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BroadcastAnnouncement(
    @DocumentId val id: String = "",
    val authorId: String = "",
    val authorName: String = "",
    val title: String = "",
    val body: String = "",
    val priority: String = "normal",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

enum class ChatWallpaper(val id: String, val label: String) {
    OBSIDIAN("obsidian", "Obsidian"),
    VIOLET_AURORA("aurora", "Violet Aurora"),
    MIDNIGHT_TEAL("teal", "Midnight Teal"),
    SUNSET_CORAL("coral", "Sunset Glow"),
    EMERALD_MATRIX("matrix", "Emerald Pulse"),
    ROYAL_GOLD("gold", "Crown Gold"),
    STARRY_INDIGO("indigo", "Starry Sky"),
    ROSE_VELVET("velvet", "Rose Velvet");

    companion object {
        fun fromId(raw: String?): ChatWallpaper =
            entries.firstOrNull { it.id == raw } ?: OBSIDIAN
    }
}

data class ActiveChatWallpaperState(
    val preset: ChatWallpaper = ChatWallpaper.OBSIDIAN,
    val customImageBase64: String = "",
    val dimPercent: Long = 35L
)
