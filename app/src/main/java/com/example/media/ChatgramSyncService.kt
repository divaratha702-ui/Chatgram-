package com.example.media

import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.ServiceInfo
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.Build
import android.os.IBinder
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.R
import com.example.data.AccessRequest
import com.example.data.BroadcastAnnouncement
import com.example.data.CallSession
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.ui.resolveChatTitle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration
import java.util.concurrent.ConcurrentHashMap

object ChatoNotificationTracker {
    private const val PREFS_NAME = "chato_notif_state"
    private const val FRESH_UNREAD_WINDOW_MS = 120_000L
    private const val FUTURE_CLOCK_SKEW_MS = 60_000L
    private const val REPEAT_TIMESTAMP_DELTA_MS = 15_000L

    private fun prefs(context: Context): SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    @Synchronized
    fun hasChatBaseline(context: Context, uid: String): Boolean {
        return prefs(context).getBoolean("chat_baseline_$uid", false)
    }

    @Synchronized
    fun markChatBaseline(context: Context, uid: String) {
        prefs(context).edit().putBoolean("chat_baseline_$uid", true).apply()
    }

    /**
     * Determines whether an incoming message snapshot in [room] should trigger a notification
     * for [uid]. Persists incoming watermarks in SharedPreferences so service restarts,
     * ViewModel/Service overlaps, or outgoing ESTIMATE timestamps never cause duplicates or
     * swallow valid incoming replies.
     */
    @Synchronized
    fun shouldNotifyIncomingChat(
        context: Context,
        uid: String,
        room: ChatRoom,
        hadBaselineBeforeBatch: Boolean,
        nowMs: Long = System.currentTimeMillis()
    ): Boolean {
        if (uid.isBlank() || room.id.isBlank()) return false
        if (room.lastMessageText.isBlank()) return false
        // Outgoing or empty sender messages never alert us and never overwrite incoming watermark
        if (room.lastMessageSenderId.isBlank() || room.lastMessageSenderId == uid) return false

        val shared = prefs(context)
        val timeKey = "chat_in_time_${uid}_${room.id}"
        val sigKey = "chat_in_sig_${uid}_${room.id}"
        val unreadKey = "chat_in_unread_${uid}_${room.id}"

        val unread = room.unreadCounts[uid] ?: 0L
        val msgTime = room.lastMessageAt?.toDate()?.time ?: 0L
        val myReadMs = room.lastReadAtByUser[uid]?.toDate()?.time ?: 0L
        val sig = "${room.lastMessageSenderId}|${room.lastMessageText.hashCode()}"

        // Already read by the user -> record silently and do not notify
        if (unread <= 0L && msgTime > 0L && myReadMs >= msgTime) {
            shared.edit()
                .putLong(timeKey, msgTime)
                .putString(sigKey, sig)
                .putLong(unreadKey, 0L)
                .apply()
            return false
        }

        val hasRecord = shared.contains(sigKey)
        if (!hasRecord) {
            shared.edit()
                .putLong(timeKey, msgTime)
                .putString(sigKey, sig)
                .putLong(unreadKey, unread)
                .apply()
            val isFreshUnread = unread > 0L &&
                msgTime > 0L &&
                (nowMs - msgTime) in -FUTURE_CLOCK_SKEW_MS..FRESH_UNREAD_WINDOW_MS
            return hadBaselineBeforeBatch || isFreshUnread
        }

        val prevTime = shared.getLong(timeKey, 0L)
        val prevSig = shared.getString(sigKey, "").orEmpty()
        val prevUnread = shared.getLong(unreadKey, 0L)

        val isNewMessage = (unread > prevUnread) ||
            (sig != prevSig && (unread > 0L || msgTime > prevTime)) ||
            (msgTime > 0L && prevTime > 0L && (msgTime - prevTime) >= REPEAT_TIMESTAMP_DELTA_MS)

        if (isNewMessage || unread != prevUnread || sig != prevSig) {
            shared.edit()
                .putLong(timeKey, maxOf(msgTime, prevTime))
                .putString(sigKey, sig)
                .putLong(unreadKey, unread)
                .apply()
        }
        return isNewMessage
    }

    @Synchronized
    fun shouldNotifyIncomingCall(context: Context, uid: String, callId: String): Boolean {
        if (uid.isBlank() || callId.isBlank()) return false
        val shared = prefs(context)
        val key = "call_seen_${uid}_${callId}"
        if (shared.getBoolean(key, false)) return false
        shared.edit().putBoolean(key, true).apply()
        return true
    }

    @Synchronized
    fun markCallSeenSilently(context: Context, uid: String, callId: String) {
        if (uid.isBlank() || callId.isBlank()) return
        val shared = prefs(context)
        val key = "call_seen_${uid}_${callId}"
        if (!shared.getBoolean(key, false)) {
            shared.edit().putBoolean(key, true).apply()
        }
    }

    @Synchronized
    fun hasAnnouncementBaseline(context: Context, uid: String): Boolean =
        prefs(context).getBoolean("ann_baseline_$uid", false)

    @Synchronized
    fun markAnnouncementBaseline(context: Context, uid: String) {
        prefs(context).edit().putBoolean("ann_baseline_$uid", true).apply()
    }

    @Synchronized
    fun shouldNotifyAnnouncement(
        context: Context,
        uid: String,
        announcementId: String,
        hadBaseline: Boolean
    ): Boolean {
        if (uid.isBlank() || announcementId.isBlank()) return false
        val shared = prefs(context)
        val key = "ann_seen_${uid}_${announcementId}"
        if (shared.getBoolean(key, false)) return false
        shared.edit().putBoolean(key, true).apply()
        return hadBaseline
    }

    @Synchronized
    fun hasRequestBaseline(context: Context, uid: String): Boolean =
        prefs(context).getBoolean("req_baseline_$uid", false)

    @Synchronized
    fun markRequestBaseline(context: Context, uid: String) {
        prefs(context).edit().putBoolean("req_baseline_$uid", true).apply()
    }

    @Synchronized
    fun shouldNotifyAccessRequest(
        context: Context,
        uid: String,
        requestId: String,
        hadBaseline: Boolean
    ): Boolean {
        if (uid.isBlank() || requestId.isBlank()) return false
        val shared = prefs(context)
        val key = "req_seen_${uid}_${requestId}"
        if (shared.getBoolean(key, false)) return false
        shared.edit().putBoolean(key, true).apply()
        return hadBaseline
    }
}

object ChatgramNotificationCoordinator {
    @Volatile var isAppInForeground: Boolean = false
    @Volatile var activeChatId: String? = null
    @Volatile var notificationsEnabled: Boolean = true
    @Volatile var isAdmin: Boolean = false
    @Volatile var blockedUserIds: Set<String> = emptySet()
    @Volatile var mutedChatIds: Set<String> = emptySet()
    @Volatile var lockedChatIds: Set<String> = emptySet()

    private val cachedPeerProfiles = ConcurrentHashMap<String, PublicProfile>()

    fun updatePeerProfiles(profiles: Map<String, PublicProfile>) {
        if (profiles.isEmpty()) return
        cachedPeerProfiles.putAll(profiles)
    }

    fun getCachedPeerProfile(peerId: String, fallbackHandle: String = ""): PublicProfile? {
        if (peerId.isNotBlank()) {
            cachedPeerProfiles[peerId]?.let { return it }
        }
        val cleanHandle = fallbackHandle.trim().removePrefix("@").lowercase()
        if (cleanHandle.length >= 3) {
            cachedPeerProfiles[cleanHandle]?.let { return it }
        }
        return null
    }

    fun cachePeerProfile(peerId: String, fallbackHandle: String, profile: PublicProfile) {
        if (peerId.isNotBlank()) cachedPeerProfiles[peerId] = profile
        if (profile.userId.isNotBlank()) cachedPeerProfiles[profile.userId] = profile
        val cleanFallback = fallbackHandle.trim().removePrefix("@").lowercase()
        if (cleanFallback.length >= 3) cachedPeerProfiles[cleanFallback] = profile
        if (profile.handle.isNotBlank()) cachedPeerProfiles[profile.handle.lowercase()] = profile
    }

    fun processChatsSnapshot(
        context: Context,
        uid: String,
        rooms: List<ChatRoom>,
        peerProfilesOverride: Map<String, PublicProfile> = emptyMap(),
        onResolveAndNotify: ((room: ChatRoom, peerId: String?, peerHandle: String) -> Unit)? = null
    ) {
        if (uid.isBlank()) return
        if (peerProfilesOverride.isNotEmpty()) {
            updatePeerProfiles(peerProfilesOverride)
        }
        val hadBaseline = ChatoNotificationTracker.hasChatBaseline(context, uid)
        rooms.forEach { room ->
            val shouldNotify = ChatoNotificationTracker.shouldNotifyIncomingChat(
                context = context,
                uid = uid,
                room = room,
                hadBaselineBeforeBatch = hadBaseline
            )
            if (!shouldNotify) return@forEach

            val isMuted = room.id in mutedChatIds
            val isLocked = room.id in lockedChatIds
            val isCurrentOpen = isAppInForeground && activeChatId == room.id
            val isBlockedSender = room.lastMessageSenderId in blockedUserIds
            if (!notificationsEnabled || isMuted || isCurrentOpen || isBlockedSender) {
                return@forEach
            }

            val peerId = if (room.roomType == "direct" && room.participantIds.size == 2) {
                room.participantIds.firstOrNull { it != uid }
            } else null
            val peerHandle = peerId?.let { room.participantHandles[it] }.orEmpty()

            if (onResolveAndNotify != null) {
                onResolveAndNotify(room, peerId, peerHandle)
            } else {
                val peerProfile = getCachedPeerProfile(peerId.orEmpty(), peerHandle)
                val senderProfile = getCachedPeerProfile(
                    room.lastMessageSenderId,
                    room.participantHandles[room.lastMessageSenderId].orEmpty()
                )
                postChatNotification(context, uid, room, peerProfile, senderProfile, isLocked)
            }
        }
        if (!hadBaseline) {
            ChatoNotificationTracker.markChatBaseline(context, uid)
        }
    }

    fun postChatNotification(
        context: Context,
        uid: String,
        room: ChatRoom,
        peerProfile: PublicProfile?,
        senderProfile: PublicProfile?,
        isLocked: Boolean
    ) {
        val isIncomingRequest = room.requestStatus == "pending" && room.requestRecipientId == uid
        val resolvedChatTitle = resolveChatTitle(room, uid, peerProfile)
        val title = when {
            isLocked -> "Locked Chat"
            isIncomingRequest -> "Message Request · $resolvedChatTitle"
            else -> resolvedChatTitle
        }
        val liveSenderName = senderProfile?.displayName?.ifBlank { null }
            ?: room.lastMessageSenderName.ifBlank { null }
            ?: room.participantNames[room.lastMessageSenderId]
        val body = when {
            isLocked -> "New message received"
            isIncomingRequest -> room.lastMessageText.ifBlank { "Wants to message you on Chato" }
            room.roomType == "group" && !liveSenderName.isNullOrBlank() ->
                "$liveSenderName: ${room.lastMessageText}"
            else -> room.lastMessageText.ifBlank { "New message" }
        }
        ChatgramNotificationHelper.showMessageNotification(
            context = context,
            notificationId = room.id.hashCode(),
            title = title,
            body = body,
            chatId = room.id
        )
    }

    fun processCallsSnapshot(
        context: Context,
        uid: String,
        calls: List<CallSession>,
        onResolveAndNotifyCall: ((call: CallSession) -> Unit)? = null
    ) {
        if (uid.isBlank()) return
        calls.filter { it.status != "ringing" }.forEach {
            ChatoNotificationTracker.markCallSeenSilently(context, uid, it.id)
        }
        val ringingForMe = calls.filter {
            it.status == "ringing" &&
                it.calleeId == uid &&
                it.callerId !in blockedUserIds &&
                notificationsEnabled
        }
        ringingForMe.forEach { call ->
            if (ChatoNotificationTracker.shouldNotifyIncomingCall(context, uid, call.id)) {
                if (onResolveAndNotifyCall != null) {
                    onResolveAndNotifyCall(call)
                } else {
                    val liveProfile = getCachedPeerProfile(call.callerId, call.callerHandle)
                    val callerName = liveProfile?.displayName?.ifBlank { null }
                        ?: call.callerName.ifBlank { "Chato Contact" }
                    ChatgramNotificationHelper.showCallNotification(
                        context = context,
                        callerName = callerName,
                        callType = call.callType,
                        chatId = call.chatId.takeIf { it.isNotBlank() }
                    )
                }
            }
        }
        if (calls.none { it.status == "ringing" && it.calleeId == uid }) {
            ChatgramNotificationHelper.cancelCallNotification(context)
        }
    }

    fun processAnnouncementsSnapshot(
        context: Context,
        uid: String,
        items: List<BroadcastAnnouncement>
    ) {
        if (uid.isBlank()) return
        val hadBaseline = ChatoNotificationTracker.hasAnnouncementBaseline(context, uid)
        items.forEach { item ->
            if (ChatoNotificationTracker.shouldNotifyAnnouncement(context, uid, item.id, hadBaseline)) {
                if (notificationsEnabled && item.authorId != uid) {
                    ChatgramNotificationHelper.showMessageNotification(
                        context = context,
                        notificationId = item.id.hashCode(),
                        title = if (item.priority == "urgent") "URGENT: ${item.title}" else "Announcement: ${item.title}",
                        body = item.body
                    )
                }
            }
        }
        if (!hadBaseline) {
            ChatoNotificationTracker.markAnnouncementBaseline(context, uid)
        }
    }

    fun processAccessRequestsSnapshot(
        context: Context,
        uid: String,
        requests: List<AccessRequest>
    ) {
        if (uid.isBlank()) return
        val hadBaseline = ChatoNotificationTracker.hasRequestBaseline(context, uid)
        requests.filter { it.status == "pending" }.forEach { req ->
            if (ChatoNotificationTracker.shouldNotifyAccessRequest(context, uid, req.id, hadBaseline)) {
                if (notificationsEnabled && req.userId != uid) {
                    ChatgramNotificationHelper.showMessageNotification(
                        context = context,
                        notificationId = req.id.hashCode(),
                        title = "New Access Request",
                        body = "${req.displayName} (@${req.handle}) requested access to Chato"
                    )
                }
            }
        }
        if (!hadBaseline) {
            ChatoNotificationTracker.markRequestBaseline(context, uid)
        }
    }

    fun startIfAllowed(context: Context) {
        if (!notificationsEnabled) {
            stop(context)
            return
        }
        if (Firebase.auth.currentUser == null) {
            stop(context)
            return
        }
        runCatching {
            val intent = Intent(context.applicationContext, ChatgramSyncService::class.java)
            ContextCompat.startForegroundService(context.applicationContext, intent)
        }
    }

    fun stop(context: Context) {
        runCatching {
            context.applicationContext.stopService(
                Intent(context.applicationContext, ChatgramSyncService::class.java)
            )
        }
    }
}

class ChatgramSyncService : Service() {

    private var listeningUid: String? = null
    private var chatsReg: ListenerRegistration? = null
    private var callsReg: ListenerRegistration? = null
    private var announcementsReg: ListenerRegistration? = null
    private var requestsReg: ListenerRegistration? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        val notification = ChatgramNotificationHelper.buildSyncNotification(this)
        val serviceType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_DATA_SYNC
        } else {
            0
        }
        ServiceCompat.startForeground(this, SYNC_NOTIFICATION_ID, notification, serviceType)

        val uid = Firebase.auth.currentUser?.uid
        if (uid.isNullOrBlank() || !ChatgramNotificationCoordinator.notificationsEnabled) {
            stopSelf()
            return START_NOT_STICKY
        }

        if (listeningUid != uid) {
            detachListeners()
            attachListeners(uid)
        } else if (ChatgramNotificationCoordinator.isAdmin && requestsReg == null) {
            attachAdminRequestListener()
        }

        return START_STICKY
    }

    override fun onTimeout(startId: Int, fgsType: Int) {
        stopSelf()
    }

    override fun onDestroy() {
        detachListeners()
        super.onDestroy()
    }

    private fun detachListeners() {
        chatsReg?.remove()
        chatsReg = null
        callsReg?.remove()
        callsReg = null
        announcementsReg?.remove()
        announcementsReg = null
        requestsReg?.remove()
        requestsReg = null
        listeningUid = null
    }

    private fun resolveLatestPeerProfileAsync(
        db: FirebaseFirestore,
        peerId: String,
        fallbackHandle: String,
        onResolved: (PublicProfile?) -> Unit
    ) {
        val cleanId = peerId.trim()
        val cleanHandle = fallbackHandle.trim().removePrefix("@").lowercase()
            .takeIf { it.matches(Regex("^[a-z0-9_]{3,24}$")) }
            .orEmpty()

        val cached = ChatgramNotificationCoordinator.getCachedPeerProfile(cleanId, cleanHandle)
        if (cleanId.isNotBlank() && cleanId.matches(Regex("^[a-zA-Z0-9_\\-]{1,128}$"))) {
            db.collection("profiles").document(cleanId).get()
                .addOnSuccessListener { snap ->
                    val byUid = if (snap.exists()) {
                        snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else null
                    if (byUid != null) {
                        ChatgramNotificationCoordinator.cachePeerProfile(cleanId, cleanHandle, byUid)
                        onResolved(byUid)
                    } else if (cleanHandle.isNotBlank()) {
                        lookupHandleOnce(db, cleanId, cleanHandle, cached, onResolved)
                    } else {
                        onResolved(cached)
                    }
                }
                .addOnFailureListener {
                    if (cleanHandle.isNotBlank()) {
                        lookupHandleOnce(db, cleanId, cleanHandle, cached, onResolved)
                    } else {
                        onResolved(cached)
                    }
                }
        } else if (cleanHandle.isNotBlank()) {
            lookupHandleOnce(db, cleanId, cleanHandle, cached, onResolved)
        } else {
            onResolved(cached)
        }
    }

    private fun lookupHandleOnce(
        db: FirebaseFirestore,
        peerId: String,
        cleanHandle: String,
        fallbackCached: PublicProfile?,
        onResolved: (PublicProfile?) -> Unit
    ) {
        db.collection("handles").document(cleanHandle).get()
            .addOnSuccessListener { snap ->
                val profile = if (snap.exists()) {
                    snap.toObject(PublicProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                } else null
                if (profile != null) {
                    ChatgramNotificationCoordinator.cachePeerProfile(peerId, cleanHandle, profile)
                    onResolved(profile)
                } else {
                    onResolved(fallbackCached)
                }
            }
            .addOnFailureListener {
                onResolved(fallbackCached)
            }
    }

    private fun attachListeners(uid: String) {
        listeningUid = uid
        val databaseId = getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)

        chatsReg = db.collection("chats")
            .whereArrayContains("participantIds", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val rooms = snapshot.toObjects(ChatRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                val canConfirmDelivery = !snapshot.metadata.isFromCache && isDeviceOnline()
                if (canConfirmDelivery) {
                    rooms.forEach { room ->
                        val lastMsgTime = room.lastMessageAt
                        val myDelivered = room.lastDeliveredAtByUser[uid]
                        if (room.id.isNotBlank() &&
                            room.lastMessageSenderId.isNotBlank() &&
                            room.lastMessageSenderId != uid &&
                            lastMsgTime != null &&
                            (myDelivered == null || myDelivered < lastMsgTime)
                        ) {
                            db.collection("chats").document(room.id).update(
                                mapOf(
                                    "lastDeliveredAtByUser.$uid" to FieldValue.serverTimestamp(),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            )
                        }
                    }
                }
                ChatgramNotificationCoordinator.processChatsSnapshot(
                    context = this,
                    uid = uid,
                    rooms = rooms
                ) { room, peerId, peerHandle ->
                    val isLocked = room.id in ChatgramNotificationCoordinator.lockedChatIds
                    val senderId = room.lastMessageSenderId
                    val senderHandle = room.participantHandles[senderId].orEmpty()
                    if (!peerId.isNullOrBlank() && room.roomType == "direct") {
                        resolveLatestPeerProfileAsync(db, peerId, peerHandle) { freshPeer ->
                            ChatgramNotificationCoordinator.postChatNotification(
                                context = this,
                                uid = uid,
                                room = room,
                                peerProfile = freshPeer,
                                senderProfile = freshPeer,
                                isLocked = isLocked
                            )
                        }
                    } else if (senderId.isNotBlank()) {
                        resolveLatestPeerProfileAsync(db, senderId, senderHandle) { freshSender ->
                            ChatgramNotificationCoordinator.postChatNotification(
                                context = this,
                                uid = uid,
                                room = room,
                                peerProfile = null,
                                senderProfile = freshSender,
                                isLocked = isLocked
                            )
                        }
                    } else {
                        ChatgramNotificationCoordinator.postChatNotification(
                            context = this,
                            uid = uid,
                            room = room,
                            peerProfile = null,
                            senderProfile = null,
                            isLocked = isLocked
                        )
                    }
                }
            }

        callsReg = db.collection("calls")
            .whereArrayContains("participantIds", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val calls = snapshot.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ChatgramNotificationCoordinator.processCallsSnapshot(
                    context = this,
                    uid = uid,
                    calls = calls
                ) { call ->
                    resolveLatestPeerProfileAsync(db, call.callerId, call.callerHandle) { freshCaller ->
                        val callerName = freshCaller?.displayName?.ifBlank { null }
                            ?: call.callerName.ifBlank { "Chato Contact" }
                        ChatgramNotificationHelper.showCallNotification(
                            context = this,
                            callerName = callerName,
                            callType = call.callType,
                            chatId = call.chatId.takeIf { it.isNotBlank() }
                        )
                    }
                }
            }

        announcementsReg = db.collection("announcements")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val items = snapshot.toObjects(BroadcastAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ChatgramNotificationCoordinator.processAnnouncementsSnapshot(
                    context = this,
                    uid = uid,
                    items = items
                )
            }

        if (ChatgramNotificationCoordinator.isAdmin) {
            attachAdminRequestListener()
        }
    }

    private fun attachAdminRequestListener() {
        val uid = listeningUid ?: return
        if (requestsReg != null) return
        val databaseId = getString(R.string.firestore_database_id)
        val db = FirebaseFirestore.getInstance(databaseId)
        requestsReg = db.collection("access_requests")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val requests = snapshot.toObjects(AccessRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ChatgramNotificationCoordinator.processAccessRequestsSnapshot(
                    context = this,
                    uid = uid,
                    requests = requests
                )
            }
    }

    private fun isDeviceOnline(): Boolean {
        val cm = getSystemService(ConnectivityManager::class.java) ?: return false
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }

    private companion object {
        const val SYNC_NOTIFICATION_ID = 8001
    }
}
