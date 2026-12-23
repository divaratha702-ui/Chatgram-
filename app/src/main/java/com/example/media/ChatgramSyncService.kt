package com.example.media

import android.app.Service
import android.content.Context
import android.content.Intent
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
import com.example.ui.resolveChatTitle
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.ListenerRegistration

object ChatgramNotificationCoordinator {
    @Volatile var isAppInForeground: Boolean = false
    @Volatile var activeChatId: String? = null
    @Volatile var notificationsEnabled: Boolean = true
    @Volatile var isAdmin: Boolean = false
    @Volatile var blockedUserIds: Set<String> = emptySet()
    @Volatile var mutedChatIds: Set<String> = emptySet()
    @Volatile var lockedChatIds: Set<String> = emptySet()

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

    private var initializedChats = false
    private val seenChatMessageTimes = mutableMapOf<String, Long>()

    private var initializedCalls = false
    private val notifiedCallIds = mutableSetOf<String>()

    private var initializedAnnouncements = false
    private val seenAnnouncementIds = mutableSetOf<String>()

    private var initializedRequests = false
    private val seenPendingRequestIds = mutableSetOf<String>()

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
        initializedChats = false
        seenChatMessageTimes.clear()
        initializedCalls = false
        notifiedCallIds.clear()
        initializedAnnouncements = false
        seenAnnouncementIds.clear()
        initializedRequests = false
        seenPendingRequestIds.clear()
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
                if (!initializedChats) {
                    rooms.forEach { room ->
                        seenChatMessageTimes[room.id] = room.lastMessageAt?.toDate()?.time ?: 0L
                    }
                    initializedChats = true
                    return@addSnapshotListener
                }
                rooms.forEach { room ->
                    val msgTime = room.lastMessageAt?.toDate()?.time ?: 0L
                    val prevTime = seenChatMessageTimes[room.id] ?: 0L
                    if (msgTime > prevTime) {
                        seenChatMessageTimes[room.id] = msgTime
                        val isMuted = room.id in ChatgramNotificationCoordinator.mutedChatIds
                        val isLocked = room.id in ChatgramNotificationCoordinator.lockedChatIds
                        val isCurrentOpen = ChatgramNotificationCoordinator.isAppInForeground &&
                            ChatgramNotificationCoordinator.activeChatId == room.id
                        val isBlockedSender = room.lastMessageSenderId in ChatgramNotificationCoordinator.blockedUserIds
                        if (ChatgramNotificationCoordinator.notificationsEnabled &&
                            !isMuted &&
                            !isCurrentOpen &&
                            !isBlockedSender &&
                            room.lastMessageSenderId.isNotBlank() &&
                            room.lastMessageSenderId != uid
                        ) {
                            val isIncomingRequest = room.requestStatus == "pending" && room.requestRecipientId == uid
                            val title = when {
                                isLocked -> "Locked Chat"
                                isIncomingRequest -> "Message Request · ${resolveChatTitle(room, uid)}"
                                else -> resolveChatTitle(room, uid)
                            }
                            val body = when {
                                isLocked -> "New message received"
                                isIncomingRequest -> room.lastMessageText.ifBlank { "Wants to message you on Chato" }
                                room.roomType == "group" && room.lastMessageSenderName.isNotBlank() ->
                                    "${room.lastMessageSenderName}: ${room.lastMessageText}"
                                else -> room.lastMessageText.ifBlank { "New message" }
                            }
                            ChatgramNotificationHelper.showMessageNotification(
                                context = this,
                                notificationId = room.id.hashCode(),
                                title = title,
                                body = body
                            )
                        }
                    }
                }
            }

        callsReg = db.collection("calls")
            .whereArrayContains("participantIds", uid)
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val calls = snapshot.toObjects(CallSession::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (!initializedCalls) {
                    calls.forEach { if (it.status != "ringing") notifiedCallIds.add(it.id) }
                    initializedCalls = true
                }
                val ringingForMe = calls.filter {
                    it.status == "ringing" &&
                        it.calleeId == uid &&
                        it.id !in notifiedCallIds &&
                        ChatgramNotificationCoordinator.notificationsEnabled
                }
                ringingForMe.forEach { call ->
                    notifiedCallIds.add(call.id)
                    ChatgramNotificationHelper.showCallNotification(
                        context = this,
                        callerName = call.callerName,
                        callType = call.callType
                    )
                }
                if (calls.none { it.status == "ringing" && it.calleeId == uid }) {
                    ChatgramNotificationHelper.cancelCallNotification(this)
                }
            }

        announcementsReg = db.collection("announcements")
            .addSnapshotListener { snapshot, error ->
                if (error != null || snapshot == null) return@addSnapshotListener
                val items = snapshot.toObjects(BroadcastAnnouncement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (!initializedAnnouncements) {
                    items.forEach { seenAnnouncementIds.add(it.id) }
                    initializedAnnouncements = true
                    return@addSnapshotListener
                }
                items.filter { it.id !in seenAnnouncementIds }.forEach { item ->
                    seenAnnouncementIds.add(item.id)
                    if (ChatgramNotificationCoordinator.notificationsEnabled && item.authorId != uid) {
                        ChatgramNotificationHelper.showMessageNotification(
                            context = this,
                            notificationId = item.id.hashCode(),
                            title = if (item.priority == "urgent") "URGENT: ${item.title}" else "Announcement: ${item.title}",
                            body = item.body
                        )
                    }
                }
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
                if (!initializedRequests) {
                    requests.filter { it.status == "pending" }.forEach { seenPendingRequestIds.add(it.id) }
                    initializedRequests = true
                    return@addSnapshotListener
                }
                requests.filter { it.status == "pending" && it.id !in seenPendingRequestIds }.forEach { req ->
                    seenPendingRequestIds.add(req.id)
                    if (ChatgramNotificationCoordinator.notificationsEnabled && req.userId != uid) {
                        ChatgramNotificationHelper.showMessageNotification(
                            context = this,
                            notificationId = req.id.hashCode(),
                            title = "New Access Request",
                            body = "${req.displayName} (@${req.handle}) requested access to Chato"
                        )
                    }
                }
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
