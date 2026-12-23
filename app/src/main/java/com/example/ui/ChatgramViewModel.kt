package com.example.ui

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessRequest
import com.example.data.ActiveChatWallpaperState
import com.example.data.BroadcastAnnouncement
import com.example.data.CallSession
import com.example.data.ChatMessage
import com.example.data.ChatPreference
import com.example.data.ChatRoom
import com.example.data.ChatWallpaper
import com.example.data.ChatgramRepository
import com.example.data.IceCandidateRecord
import com.example.data.MomentPost
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.media.ChatgramMediaHelper
import com.example.media.ReelCategory
import com.example.media.YouTubeReelItem
import com.example.media.YouTubeReelsRepository
import com.google.firebase.Timestamp
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

data class UploadProgressState(
    val fileName: String,
    val uploadedBytes: Long,
    val totalBytes: Long
) {
    val fraction: Float
        get() = if (totalBytes > 0L) (uploadedBytes.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f) else 0f
}

@OptIn(ExperimentalCoroutinesApi::class)
class ChatgramViewModel(
    private val repository: ChatgramRepository,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _uploadProgress = MutableStateFlow<UploadProgressState?>(null)
    val uploadProgress: StateFlow<UploadProgressState?> = _uploadProgress.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _searchedProfile = MutableStateFlow<PublicProfile?>(null)
    val searchedProfile: StateFlow<PublicProfile?> = _searchedProfile.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

    private val _requesterProfiles = MutableStateFlow<Map<String, PublicProfile>>(emptyMap())
    val requesterProfiles: StateFlow<Map<String, PublicProfile>> = _requesterProfiles.asStateFlow()

    private val _reelsState = MutableStateFlow<UiState<List<YouTubeReelItem>>>(UiState.Loading)
    val reelsState: StateFlow<UiState<List<YouTubeReelItem>>> = _reelsState.asStateFlow()

    private val _selectedReelCategory = MutableStateFlow(ReelCategory.TRENDING)
    val selectedReelCategory: StateFlow<ReelCategory> = _selectedReelCategory.asStateFlow()

    private val _reelSearchQuery = MutableStateFlow("")
    val reelSearchQuery: StateFlow<String> = _reelSearchQuery.asStateFlow()

    private val _isLoadingMoreReels = MutableStateFlow(false)
    val isLoadingMoreReels: StateFlow<Boolean> = _isLoadingMoreReels.asStateFlow()

    private val _likedReelIds = MutableStateFlow<Set<String>>(emptySet())
    val likedReelIds: StateFlow<Set<String>> = _likedReelIds.asStateFlow()

    private val _savedReels = MutableStateFlow<List<YouTubeReelItem>>(emptyList())
    val savedReels: StateFlow<List<YouTubeReelItem>> = _savedReels.asStateFlow()

    private val _reelsDataSaver = MutableStateFlow(false)
    val reelsDataSaver: StateFlow<Boolean> = _reelsDataSaver.asStateFlow()

    private var nextReelsPageToken: String? = null
    private var lastReelsQueryUsed: String? = null
    private var reelsPrefsHydrated = false
    private val sessionShownReelIds = mutableSetOf<String>()

    val userAccount: StateFlow<UserAccount?> = repository.observeUserAccount(currentUserId)
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observeUserAccount")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val publicProfile: StateFlow<PublicProfile?> = userAccount
        .flatMapLatest { account ->
            val handle = account?.handle.orEmpty()
            if (handle.isBlank()) flowOf(null)
            else repository.observePublicProfile(handle)
        }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observePublicProfile")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val chatPrefsMap: StateFlow<Map<String, ChatPreference>> = userAccount
        .flatMapLatest { account ->
            if (account?.approvalStatus == "approved") {
                repository.observeAllChatPreferences(currentUserId)
            } else {
                flowOf(emptyMap())
            }
        }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observeAllChatPreferences")
            emit(emptyMap())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    val accessRequestsState: StateFlow<UiState<List<AccessRequest>>> = userAccount
        .flatMapLatest { account ->
            if (account?.role == "admin") {
                repository.observeAllAccessRequests()
                    .map<List<AccessRequest>, UiState<List<AccessRequest>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreOrRethrow(error, "observeAllAccessRequests")
                        emit(UiState.Error(root.message ?: "Failed to load access requests"))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val chatsState: StateFlow<UiState<List<ChatRoom>>> = userAccount
        .flatMapLatest { account ->
            if (account?.approvalStatus == "approved") {
                repository.observeChats(currentUserId)
                    .map<List<ChatRoom>, UiState<List<ChatRoom>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreOrRethrow(error, "observeChats")
                        emit(UiState.Error(root.message ?: "Failed to load chats"))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val momentsState: StateFlow<UiState<List<MomentPost>>> = userAccount
        .flatMapLatest { account ->
            if (account?.approvalStatus == "approved") {
                repository.observeMoments(currentUserId)
                    .map<List<MomentPost>, UiState<List<MomentPost>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreOrRethrow(error, "observeMoments")
                        emit(UiState.Error(root.message ?: "Failed to load moments"))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val callHistoryState: StateFlow<UiState<List<CallSession>>> = userAccount
        .flatMapLatest { account ->
            if (account?.approvalStatus == "approved") {
                repository.observeCalls(currentUserId)
                    .map<List<CallSession>, UiState<List<CallSession>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreOrRethrow(error, "observeCallHistory")
                        emit(UiState.Error(root.message ?: "Failed to load call history"))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeCallSession: StateFlow<CallSession?> = callHistoryState
        .map { state ->
            (state as? UiState.Success)?.data?.firstOrNull { it.status == "ringing" || it.status == "active" }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val activeCallIceCandidates: StateFlow<List<IceCandidateRecord>> = activeCallSession
        .flatMapLatest { call ->
            if (call == null || (call.status != "ringing" && call.status != "active")) {
                flowOf(emptyList())
            } else {
                repository.observeIceCandidates(call.id, currentUserId)
            }
        }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observeIceCandidates")
            emit(emptyList())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val announcementsState: StateFlow<UiState<List<BroadcastAnnouncement>>> = userAccount
        .flatMapLatest { account ->
            if (account?.approvalStatus == "approved" || account?.role == "admin") {
                repository.observeAnnouncements()
                    .map<List<BroadcastAnnouncement>, UiState<List<BroadcastAnnouncement>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreOrRethrow(error, "observeAnnouncements")
                        emit(UiState.Error(root.message ?: "Failed to load announcements"))
                    }
            } else {
                flowOf(UiState.Success(emptyList()))
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val activeChatRoom: StateFlow<ChatRoom?> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(null)
            else repository.observeChatRoom(chatId)
        }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observeChatRoom")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val activePeerProfile: StateFlow<PublicProfile?> = activeChatRoom
        .flatMapLatest { room ->
            if (room == null || room.roomType != "direct" || room.participantIds.size < 2) {
                flowOf(null)
            } else {
                val otherId = room.participantIds.firstOrNull { it != currentUserId }
                val peerHandle = otherId?.let { room.participantHandles[it] }.orEmpty()
                if (peerHandle.isBlank()) flowOf(null)
                else repository.observePublicProfile(peerHandle)
            }
        }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observePeerProfile")
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val activeChatWallpaperState: StateFlow<ActiveChatWallpaperState> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(null)
            else repository.observeChatPreference(currentUserId, chatId)
        }
        .map { pref: ChatPreference? ->
            ActiveChatWallpaperState(
                preset = ChatWallpaper.fromId(pref?.wallpaperId),
                customImageBase64 = pref?.customWallpaperBase64.orEmpty(),
                dimPercent = (pref?.wallpaperDimAlpha
                    ?: if (pref?.customWallpaperBase64.isNullOrBlank()) 0L else 25L
                    ).coerceIn(0L, 85L)
            )
        }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observeChatPreference")
            emit(ActiveChatWallpaperState())
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ActiveChatWallpaperState()
        )

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(chatId, currentUserId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error ->
                        val root = unwrapFirestoreOrRethrow(error, "observeMessages")
                        emit(UiState.Error(root.message ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private var hasInitializedLockCheck = false
    private var lastTypingSentMs = 0L

    init {
        viewModelScope.launch {
            repository.ensureUserProvisioned()
                .onSuccess { account ->
                    if (!hasInitializedLockCheck && account.appLockEnabled && (account.appLockPinHash.isNotBlank() || account.biometricEnabled)) {
                        _isAppLocked.value = true
                    }
                    hasInitializedLockCheck = true
                }
                .onFailure { error ->
                    _events.tryEmit(error.localizedMessage ?: "Failed to initialize Chatgram")
                }
        }
        viewModelScope.launch {
            chatsState.collect { state ->
                val rooms = (state as? UiState.Success)?.data ?: return@collect
                rooms.forEach { room ->
                    val lastAt = room.lastMessageAt
                    val myDelivered = room.lastDeliveredAtByUser[currentUserId]
                    if (!room.isFromCache &&
                        room.id.isNotBlank() &&
                        room.lastMessageSenderId.isNotBlank() &&
                        room.lastMessageSenderId != currentUserId &&
                        lastAt != null &&
                        (myDelivered == null || myDelivered < lastAt)
                    ) {
                        repository.markChatAsDelivered(room.id)
                    }
                }
            }
        }
    }

    fun emitMessage(msg: String) {
        _events.tryEmit(msg)
    }

    fun onForegroundChanged(isForeground: Boolean) {
        val account = userAccount.value
        val handle = account?.handle.orEmpty()
        viewModelScope.launch {
            if (handle.isNotBlank()) {
                repository.updatePresence(handle, online = isForeground)
            }
        }
        if (!isForeground && account != null && account.appLockEnabled && account.lockOnBackground && (account.appLockPinHash.isNotBlank() || account.biometricEnabled)) {
            _isAppLocked.value = true
        }
    }

    fun lockAppNow() {
        val account = userAccount.value ?: return
        if (account.appLockEnabled && (account.appLockPinHash.isNotBlank() || account.biometricEnabled)) {
            _isAppLocked.value = true
        } else {
            _events.tryEmit("Set a PIN or enable Biometric App Lock first")
        }
    }

    fun unlockWithBiometric() {
        _isAppLocked.value = false
    }

    fun unlockWithPin(pin: String): Boolean {
        val expectedHash = userAccount.value?.appLockPinHash.orEmpty()
        if (expectedHash.isBlank()) {
            _isAppLocked.value = false
            return true
        }
        val matches = ChatgramRepository.sha256(pin.trim()) == expectedHash
        if (matches) {
            _isAppLocked.value = false
        }
        return matches
    }

    fun submitAccessProfile(displayName: String, handle: String, passcode: String, note: String) {
        val currentHandle = userAccount.value?.handle.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            repository.submitAccessProfile(currentHandle, displayName, handle, passcode, note)
                .onSuccess { _events.tryEmit("Access details updated!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update request") }
            _isBusy.value = false
        }
    }

    fun reviewAccessRequest(targetUserId: String, approve: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.reviewAccessRequest(targetUserId, approve)
                .onSuccess {
                    _events.tryEmit(if (approve) "User approved!" else "User access suspended")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Action failed") }
            _isBusy.value = false
        }
    }

    fun deleteAccessRequest(targetUserId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteAccessRequest(targetUserId)
                .onSuccess { _events.tryEmit("User record removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Delete failed") }
            _isBusy.value = false
        }
    }

    fun publishAnnouncement(title: String, body: String, urgent: Boolean) {
        val account = userAccount.value ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.publishAnnouncement(account, title, body, urgent)
                .onSuccess { _events.tryEmit("Broadcast announcement sent to all users!") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not publish announcement") }
            _isBusy.value = false
        }
    }

    fun deleteAnnouncement(announcementId: String) {
        viewModelScope.launch {
            repository.deleteAnnouncement(announcementId)
                .onSuccess { _events.tryEmit("Announcement deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete announcement") }
        }
    }

    fun updateAppLock(enabled: Boolean, newPin: String?, lockOnBackground: Boolean, biometricEnabled: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAppLockSettings(enabled, newPin, lockOnBackground, biometricEnabled)
                .onSuccess { _events.tryEmit(if (enabled) "App Lock saved" else "App Lock disabled") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not save App Lock") }
            _isBusy.value = false
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateDarkTheme(enabled)
        }
    }

    fun updateThemeAppearance(darkTheme: Boolean, themeColorIndex: Long) {
        viewModelScope.launch {
            repository.updateThemeAppearance(darkTheme, themeColorIndex)
                .onSuccess { _events.tryEmit("Theme updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update theme") }
        }
    }

    fun setAccountPrivacy(isPrivate: Boolean) {
        val currentHandle = userAccount.value?.handle.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            repository.setAccountPrivacy(currentHandle, isPrivate)
                .onSuccess {
                    _events.tryEmit(
                        if (isPrivate) "Account set to Private · New chats require your approval"
                        else "Account set to Public · Anyone can message you"
                    )
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update privacy mode") }
            _isBusy.value = false
        }
    }

    fun loadRequesterProfiles(handles: List<String>) {
        val cleanHandles = handles
            .map { it.trim().removePrefix("@").lowercase() }
            .filter { it.length >= 3 && it !in _requesterProfiles.value }
            .distinct()
        if (cleanHandles.isEmpty()) return
        viewModelScope.launch {
            cleanHandles.forEach { handle ->
                repository.lookupHandle(handle).onSuccess { profile ->
                    if (profile != null) {
                        _requesterProfiles.value = _requesterProfiles.value + (profile.userId to profile) + (handle to profile)
                    }
                }
            }
        }
    }

    fun respondToChatRequest(room: ChatRoom, accept: Boolean, onAcceptedOpen: ((String) -> Unit)? = null) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.respondToChatRequest(room, accept)
                .onSuccess {
                    if (accept) {
                        _events.tryEmit("Message request accepted")
                        onAcceptedOpen?.invoke(room.id)
                    } else {
                        _events.tryEmit("Message request declined")
                    }
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update request") }
            _isBusy.value = false
        }
    }

    fun setUserBlocked(targetUserId: String, blocked: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.setUserBlocked(targetUserId, blocked)
                .onSuccess {
                    _events.tryEmit(if (blocked) "User blocked" else "User unblocked")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update block list") }
            _isBusy.value = false
        }
    }

    fun setChatPinned(chatId: String, pinned: Boolean) {
        viewModelScope.launch {
            repository.updateChatPreference(chatId = chatId, pinned = pinned)
                .onSuccess { _events.tryEmit(if (pinned) "Chat pinned" else "Chat unpinned") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update pin") }
        }
    }

    fun setChatMuted(chatId: String, muted: Boolean) {
        viewModelScope.launch {
            repository.updateChatPreference(chatId = chatId, muted = muted)
                .onSuccess { _events.tryEmit(if (muted) "Notifications muted" else "Notifications unmuted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update mute") }
        }
    }

    fun setChatLocked(chatId: String, locked: Boolean) {
        viewModelScope.launch {
            repository.updateChatPreference(chatId = chatId, locked = locked)
                .onSuccess { _events.tryEmit(if (locked) "Chat locked with PIN / Biometric" else "Chat lock removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update chat lock") }
        }
    }

    fun setDisappearingTimer(chatId: String, hours: Long) {
        viewModelScope.launch {
            repository.setDisappearingTimer(chatId, hours)
                .onSuccess {
                    val label = when (hours) {
                        24L -> "Disappearing messages: 24 hours"
                        168L -> "Disappearing messages: 7 days"
                        else -> "Disappearing messages turned off"
                    }
                    _events.tryEmit(label)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update timer") }
        }
    }

    fun lookupInstagramId(rawHandle: String) {
        if (rawHandle.isBlank()) {
            _searchedProfile.value = null
            _searchError.value = null
            return
        }
        viewModelScope.launch {
            _isBusy.value = true
            _searchError.value = null
            repository.lookupHandle(rawHandle)
                .onSuccess { profile ->
                    _searchedProfile.value = profile
                    if (profile == null) {
                        _searchError.value = "No Chatgram ID found for @${rawHandle.trim().removePrefix("@").lowercase()}"
                    }
                }
                .onFailure {
                    _searchedProfile.value = null
                    _searchError.value = it.localizedMessage ?: "Invalid ID format"
                }
            _isBusy.value = false
        }
    }

    fun clearIdLookup() {
        _searchedProfile.value = null
        _searchError.value = null
    }

    fun selectChat(chatId: String?) {
        val previous = _selectedChatId.value
        if (previous != null && previous != chatId) {
            val name = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: ""
            viewModelScope.launch { repository.setTypingStatus(previous, name, false) }
        }
        _selectedChatId.value = chatId
        if (!chatId.isNullOrBlank()) {
            viewModelScope.launch { repository.markChatAsRead(chatId) }
        }
    }

    fun markChatAsRead(chatId: String) {
        viewModelScope.launch { repository.markChatAsRead(chatId) }
    }

    fun onTypingChanged(chatId: String, isTyping: Boolean) {
        val name = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Member"
        val now = System.currentTimeMillis()
        if (isTyping && now - lastTypingSentMs < 2500L) return
        lastTypingSentMs = if (isTyping) now else 0L
        viewModelScope.launch {
            repository.setTypingStatus(chatId, name, isTyping)
        }
    }

    fun startDirectChat(handle: String, onChatReady: (String) -> Unit) {
        val account = userAccount.value ?: UserAccount(userId = currentUserId, displayName = "Me")
        viewModelScope.launch {
            _isBusy.value = true
            repository.startDirectChatByHandle(account, handle)
                .onSuccess { chatId -> onChatReady(chatId) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not start chat") }
            _isBusy.value = false
        }
    }

    fun openSavedNotes(onChatReady: (String) -> Unit) {
        val account = userAccount.value ?: UserAccount(userId = currentUserId, displayName = "Me")
        viewModelScope.launch {
            _isBusy.value = true
            repository.createSelfNotesChat(account)
                .onSuccess { chatId -> onChatReady(chatId) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not open Saved Notes") }
            _isBusy.value = false
        }
    }

    fun createGroup(
        title: String,
        subtitle: String,
        joinableByCode: Boolean,
        onChatReady: (String) -> Unit
    ) {
        val account = userAccount.value ?: UserAccount(userId = currentUserId, displayName = "Creator")
        viewModelScope.launch {
            _isBusy.value = true
            repository.createGroupChat(account, title, subtitle, joinableByCode)
                .onSuccess { chatId ->
                    _events.tryEmit("Group room created! Code: $chatId")
                    onChatReady(chatId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not create group") }
            _isBusy.value = false
        }
    }

    fun joinGroupByCode(code: String, onChatReady: (String) -> Unit) {
        val account = userAccount.value ?: UserAccount(userId = currentUserId, displayName = "Member")
        viewModelScope.launch {
            _isBusy.value = true
            repository.joinGroupByCode(account, code)
                .onSuccess { chatId ->
                    _events.tryEmit("Joined group!")
                    onChatReady(chatId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not join group") }
            _isBusy.value = false
        }
    }

    fun addGroupMember(room: ChatRoom, handle: String) {
        val senderName = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Admin"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "👑"
        viewModelScope.launch {
            _isBusy.value = true
            repository.addGroupMemberByHandle(room, handle)
                .onSuccess {
                    val clean = handle.trim().removePrefix("@").lowercase()
                    _events.tryEmit("Added @$clean to group")
                    repository.sendMessage(
                        room = room,
                        senderName = senderName,
                        senderEmoji = senderEmoji,
                        text = "👋 Added @$clean to ${room.title}"
                    )
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not add member") }
            _isBusy.value = false
        }
    }

    fun removeGroupMember(room: ChatRoom, targetUserId: String) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.removeGroupMember(room, targetUserId)
                .onSuccess { _events.tryEmit("Member removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not remove member") }
            _isBusy.value = false
        }
    }

    fun setWallpaper(chatId: String, wallpaper: ChatWallpaper, dimPercent: Long = 0L) {
        viewModelScope.launch {
            repository.setChatWallpaper(chatId, wallpaper.id, dimPercent.coerceIn(0L, 85L))
                .onSuccess { _events.tryEmit("Wallpaper set to ${wallpaper.label}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not change wallpaper") }
        }
    }

    fun setCustomPhotoWallpaper(chatId: String, customBase64: String, dimPercent: Long) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.setCustomChatWallpaper(
                chatId = chatId,
                wallpaperId = if (customBase64.isNotBlank()) "custom" else ChatWallpaper.OBSIDIAN.id,
                customWallpaperBase64 = customBase64,
                wallpaperDimAlpha = dimPercent
            )
                .onSuccess {
                    _events.tryEmit(
                        if (customBase64.isNotBlank()) "Custom photo wallpaper saved for this chat"
                        else "Custom wallpaper removed"
                    )
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not save custom wallpaper") }
            _isBusy.value = false
        }
    }

    fun setWallpaperDim(chatId: String, currentState: ActiveChatWallpaperState, dimPercent: Long) {
        viewModelScope.launch {
            repository.setCustomChatWallpaper(
                chatId = chatId,
                wallpaperId = if (currentState.customImageBase64.isNotBlank()) "custom" else currentState.preset.id,
                customWallpaperBase64 = currentState.customImageBase64,
                wallpaperDimAlpha = dimPercent
            )
                .onSuccess { _events.tryEmit("Wallpaper brightness updated") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update brightness") }
        }
    }

    fun clearChatMessages(room: ChatRoom) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.clearChatMessages(room)
                .onSuccess { _events.tryEmit("All messages cleared") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not clear messages") }
            _isBusy.value = false
        }
    }

    fun deleteSingleChat(room: ChatRoom, onDeleted: () -> Unit) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteSingleChat(room)
                .onSuccess {
                    _events.tryEmit("Chat deleted")
                    onDeleted()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete chat") }
            _isBusy.value = false
        }
    }

    fun deleteAllChats() {
        val rooms = (chatsState.value as? UiState.Success)?.data.orEmpty()
        if (rooms.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteAllChats(rooms)
                .onSuccess { _events.tryEmit("All chats deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete all chats") }
            _isBusy.value = false
        }
    }

    fun sendMessage(room: ChatRoom, text: String, replyTo: ChatMessage? = null, scheduledAt: Timestamp? = null) {
        val senderName = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Member"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "💬"
        viewModelScope.launch {
            repository.sendMessage(room, senderName, senderEmoji, text, replyTo, scheduledAt = scheduledAt)
                .onSuccess {
                    if (scheduledAt != null) {
                        _events.tryEmit("Message scheduled!")
                    }
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Message failed to send") }
        }
    }

    fun sendScheduledNow(room: ChatRoom, message: ChatMessage) {
        viewModelScope.launch {
            repository.sendScheduledMessageNow(room, message)
                .onSuccess { _events.tryEmit("Scheduled message delivered now") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not deliver scheduled message") }
        }
    }

    fun markViewOnceViewed(chatId: String, message: ChatMessage) {
        viewModelScope.launch {
            repository.markViewOnceViewed(chatId, message)
        }
    }

    fun sendMediaMessage(
        room: ChatRoom,
        text: String,
        messageType: String,
        mediaBase64: String,
        fileName: String = "",
        mimeType: String = "",
        durationSec: Long = 0L,
        replyTo: ChatMessage? = null,
        viewOnce: Boolean = false
    ) {
        val senderName = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Member"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "💬"
        viewModelScope.launch {
            _isBusy.value = true
            repository.sendMessage(
                room = room,
                senderName = senderName,
                senderEmoji = senderEmoji,
                text = text,
                replyTo = replyTo,
                messageType = messageType,
                mediaBase64 = mediaBase64,
                fileName = fileName,
                mimeType = mimeType,
                mediaDurationSec = durationSec,
                viewOnce = viewOnce
            ).onFailure { _events.tryEmit(it.localizedMessage ?: "Could not send attachment") }
            _isBusy.value = false
        }
    }

    fun sendFileOrVideoUri(
        context: Context,
        room: ChatRoom,
        uri: Uri,
        forceVideo: Boolean = false,
        caption: String = "",
        replyTo: ChatMessage? = null
    ) {
        val senderName = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Member"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "💬"
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _isBusy.value = true
            val metaRes = withContext(Dispatchers.IO) {
                ChatgramMediaHelper.inspectMediaUri(appCtx, uri, forceVideo)
            }
            val meta = metaRes.getOrElse {
                _events.tryEmit(it.localizedMessage ?: "Could not read selected file")
                _isBusy.value = false
                return@launch
            }
            val isVideo = forceVideo || meta.mimeType.startsWith("video/")
            _uploadProgress.value = UploadProgressState(meta.fileName, 0L, meta.sizeBytes)
            repository.sendChunkedMediaMessage(
                context = appCtx,
                room = room,
                senderName = senderName,
                senderEmoji = senderEmoji,
                uri = uri,
                messageType = if (isVideo) "video" else "file",
                fileName = meta.fileName,
                mimeType = meta.mimeType,
                caption = caption.ifBlank { if (isVideo) "Video" else meta.fileName },
                durationSec = meta.durationSec,
                totalKnownBytes = meta.sizeBytes,
                thumbnailBase64 = meta.thumbnailBase64,
                replyTo = replyTo,
                onProgress = { uploaded, total ->
                    _uploadProgress.value = UploadProgressState(meta.fileName, uploaded, total)
                }
            ).onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not send file")
            }
            _uploadProgress.value = null
            _isBusy.value = false
        }
    }

    fun downloadChunkedMedia(
        context: Context,
        chatId: String,
        message: ChatMessage,
        onReady: (File) -> Unit
    ) {
        val appCtx = context.applicationContext
        viewModelScope.launch {
            _uploadProgress.value = UploadProgressState("Downloading ${message.fileName.ifBlank { "file" }}", 0L, maxOf(message.mediaChunkCount, 1L))
            val res = repository.downloadChunkedMediaToFile(
                context = appCtx,
                chatId = chatId,
                message = message,
                onProgress = { done, total ->
                    _uploadProgress.value = UploadProgressState(
                        "Downloading ${message.fileName.ifBlank { "file" }}",
                        done.toLong(),
                        total.toLong()
                    )
                }
            )
            _uploadProgress.value = null
            res.onSuccess { file -> onReady(file) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not download attachment") }
        }
    }

    fun forwardMessage(targetRoom: ChatRoom, source: ChatMessage) {
        val senderName = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Member"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "💬"
        viewModelScope.launch {
            _isBusy.value = true
            val res = if (source.mediaChunkCount > 0L && source.chatId.isNotBlank() && source.id.isNotBlank()) {
                repository.forwardChunkedMessage(
                    sourceChatId = source.chatId,
                    targetRoom = targetRoom,
                    source = source,
                    senderName = senderName,
                    senderEmoji = senderEmoji
                )
            } else {
                repository.sendMessage(
                    room = targetRoom,
                    senderName = senderName,
                    senderEmoji = senderEmoji,
                    text = source.text,
                    messageType = source.messageType,
                    mediaBase64 = source.mediaBase64,
                    fileName = source.fileName,
                    mimeType = source.mimeType,
                    mediaDurationSec = source.mediaDurationSec,
                    forwarded = true
                )
            }
            res.onSuccess {
                _events.tryEmit("Forwarded to ${resolveChatTitle(targetRoom, currentUserId)}")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not forward message")
            }
            _isBusy.value = false
        }
    }

    fun createPoll(room: ChatRoom, question: String, options: List<String>) {
        val senderName = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Member"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "📊"
        viewModelScope.launch {
            repository.sendMessage(
                room = room,
                senderName = senderName,
                senderEmoji = senderEmoji,
                text = question,
                messageType = "poll",
                pollOptions = options
            ).onFailure { _events.tryEmit(it.localizedMessage ?: "Could not create poll") }
        }
    }

    fun votePoll(chatId: String, message: ChatMessage, optionIndex: Long) {
        viewModelScope.launch {
            repository.votePoll(chatId, message, optionIndex)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not record vote") }
        }
    }

    fun toggleStarMessage(chatId: String, message: ChatMessage) {
        viewModelScope.launch {
            repository.toggleStarMessage(chatId, message)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update star") }
        }
    }

    fun editMessage(room: ChatRoom, message: ChatMessage, newText: String, isLatest: Boolean) {
        viewModelScope.launch {
            repository.editMessage(room, message, newText, isLatest)
                .onSuccess { _events.tryEmit("Message edited") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not edit message") }
        }
    }

    fun toggleReaction(chatId: String, message: ChatMessage, emoji: String) {
        viewModelScope.launch {
            repository.toggleMessageReaction(chatId, message, emoji)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not react") }
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.deleteMessage(chatId, messageId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete message") }
        }
    }

    fun deleteMessageForMe(chatId: String, message: ChatMessage) {
        viewModelScope.launch {
            repository.hideMessageForMe(chatId, message)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not remove message") }
        }
    }

    fun postMoment(
        caption: String,
        moodTag: String,
        gradientIndex: Long,
        photoBase64: String = "",
        onPosted: () -> Unit = {}
    ) {
        val account = userAccount.value ?: return
        val emoji = publicProfile.value?.avatarEmoji ?: "✨"
        val contactIds = (chatsState.value as? UiState.Success)?.data
            ?.flatMap { it.participantIds }
            ?.distinct()
            ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            repository.postMoment(account, emoji, caption, moodTag, gradientIndex, contactIds, photoBase64)
                .onSuccess {
                    _events.tryEmit("Moment shared!")
                    onPosted()
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not share moment") }
            _isBusy.value = false
        }
    }

    fun toggleMomentLike(moment: MomentPost) {
        viewModelScope.launch {
            repository.toggleMomentLike(moment)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not update reaction") }
        }
    }

    fun deleteMoment(momentId: String) {
        viewModelScope.launch {
            repository.deleteMoment(momentId)
                .onSuccess { _events.tryEmit("Moment removed") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete moment") }
        }
    }

    fun updateProfile(
        newHandle: String,
        displayName: String,
        bio: String,
        statusText: String,
        avatarEmoji: String,
        avatarImageBase64: String,
        accentIndex: Long,
        notificationsEnabled: Boolean
    ) {
        val currentHandle = userAccount.value?.handle.orEmpty()
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateProfile(
                currentHandle = currentHandle,
                newHandleRaw = newHandle,
                displayName = displayName,
                bio = bio,
                statusText = statusText,
                avatarEmoji = avatarEmoji,
                avatarImageBase64 = avatarImageBase64,
                accentIndex = accentIndex,
                notificationsEnabled = notificationsEnabled
            ).onSuccess {
                _events.tryEmit("Profile saved")
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Could not save profile")
            }
            _isBusy.value = false
        }
    }

    fun startCall(room: ChatRoom, callType: String) {
        val caller = userAccount.value ?: return
        val calleeId = room.participantIds.firstOrNull { it != currentUserId } ?: return
        val calleeName = room.participantNames[calleeId] ?: resolveChatTitle(room, currentUserId)
        viewModelScope.launch {
            _isBusy.value = true
            repository.startCallSession(room, caller, calleeId, calleeName, callType)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not start call") }
            _isBusy.value = false
        }
    }

    fun answerCall(session: CallSession) {
        viewModelScope.launch {
            repository.updateCallStatus(session.id, "active")
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not join call") }
        }
    }

    fun saveCallOffer(callId: String, offerSdp: String) {
        viewModelScope.launch {
            repository.saveCallOffer(callId, offerSdp)
        }
    }

    fun saveCallAnswer(callId: String, answerSdp: String) {
        viewModelScope.launch {
            repository.saveCallAnswer(callId, answerSdp)
        }
    }

    fun sendIceCandidate(callId: String, participantIds: List<String>, sdpMid: String, sdpMLineIndex: Int, candidate: String) {
        viewModelScope.launch {
            repository.addIceCandidate(callId, participantIds, sdpMid, sdpMLineIndex, candidate)
        }
    }

    fun endCall(session: CallSession, durationSec: Long, isDecline: Boolean = false) {
        val nextStatus = if (isDecline && session.status == "ringing") "declined" else "ended"
        val senderName = publicProfile.value?.displayName ?: userAccount.value?.displayName ?: "Member"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "💬"
        viewModelScope.launch {
            repository.updateCallStatus(session.id, nextStatus)
            val rooms = (chatsState.value as? UiState.Success)?.data.orEmpty()
            val room = rooms.firstOrNull { it.id == session.chatId }
            if (room != null) {
                val mins = durationSec / 60L
                val secs = durationSec % 60L
                val durStr = "%02d:%02d".format(mins, secs)
                val icon = if (session.callType == "video") "📹" else "📞"
                val typeLabel = if (session.callType == "video") "Video call" else "Voice call"
                val summary = when (nextStatus) {
                    "declined" -> "$icon $typeLabel · Declined"
                    else -> if (durationSec > 0L) "$icon $typeLabel · $durStr" else "$icon $typeLabel · Ended"
                }
                repository.sendMessage(
                    room = room,
                    senderName = senderName,
                    senderEmoji = senderEmoji,
                    text = summary,
                    messageType = "call",
                    mediaDurationSec = durationSec
                )
            }
        }
    }

    fun deleteCallRecord(callId: String) {
        viewModelScope.launch {
            repository.deleteCallRecord(callId)
                .onSuccess { _events.tryEmit("Call log deleted") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not delete call log") }
        }
    }

    fun clearCallHistory(calls: List<CallSession>) {
        val removableIds = calls
            .filter { it.status != "ringing" && it.status != "active" }
            .map { it.id }
        if (removableIds.isEmpty()) return
        viewModelScope.launch {
            _isBusy.value = true
            repository.deleteCallRecords(removableIds)
                .onSuccess { _events.tryEmit("Call history cleared") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not clear call history") }
            _isBusy.value = false
        }
    }

    fun hydrateReelsPrefs(context: Context) {
        if (reelsPrefsHydrated) return
        reelsPrefsHydrated = true
        _likedReelIds.value = YouTubeReelsRepository.loadLikedIds(context)
        _savedReels.value = YouTubeReelsRepository.loadSavedReels(context)
        _reelsDataSaver.value = YouTubeReelsRepository.loadDataSaverEnabled(context)
    }

    fun setReelsDataSaver(context: Context, enabled: Boolean) {
        _reelsDataSaver.value = enabled
        YouTubeReelsRepository.persistDataSaverEnabled(context, enabled)
        _events.tryEmit(
            if (enabled) "Data Saver ON · Saves mobile data (360p, no preload)"
            else "HD Quality ON · Crisp 720p/1080p Reels"
        )
    }

    fun markReelSeen(context: Context, videoId: String) {
        if (videoId.isBlank()) return
        sessionShownReelIds.add(videoId)
        YouTubeReelsRepository.markReelSeen(context, videoId)
    }

    fun loadReelsIfNeeded(context: Context) {
        hydrateReelsPrefs(context)
        if (_selectedReelCategory.value == ReelCategory.SAVED) {
            _reelsState.value = UiState.Success(_savedReels.value)
            return
        }
        val current = _reelsState.value
        if (current is UiState.Success && current.data.isNotEmpty()) return
        val search = _reelSearchQuery.value
        if (search.isNotBlank()) {
            fetchReelsPage(context = context, query = search, category = null, reset = true)
        } else {
            fetchReelsPage(context = context, query = null, category = _selectedReelCategory.value, reset = true)
        }
    }

    fun selectReelCategory(context: Context, category: ReelCategory) {
        hydrateReelsPrefs(context)
        _selectedReelCategory.value = category
        _reelSearchQuery.value = ""
        if (category == ReelCategory.SAVED) {
            nextReelsPageToken = null
            lastReelsQueryUsed = null
            _reelsState.value = UiState.Success(_savedReels.value)
            return
        }
        fetchReelsPage(context = context, query = null, category = category, reset = true)
    }

    fun searchReels(context: Context, query: String) {
        hydrateReelsPrefs(context)
        val trimmed = query.trim()
        _reelSearchQuery.value = trimmed
        if (trimmed.isBlank()) {
            val cat = _selectedReelCategory.value
            if (cat == ReelCategory.SAVED) {
                _reelsState.value = UiState.Success(_savedReels.value)
            } else {
                fetchReelsPage(context = context, query = null, category = cat, reset = true)
            }
            return
        }
        if (_selectedReelCategory.value == ReelCategory.SAVED) {
            _selectedReelCategory.value = ReelCategory.TRENDING
        }
        fetchReelsPage(context = context, query = trimmed, category = null, reset = true)
    }

    fun refreshReels(context: Context) {
        hydrateReelsPrefs(context)
        val cat = _selectedReelCategory.value
        if (cat == ReelCategory.SAVED) {
            _reelsState.value = UiState.Success(_savedReels.value)
            return
        }
        val search = _reelSearchQuery.value
        if (search.isNotBlank()) {
            fetchReelsPage(context = context, query = search, category = null, reset = true)
        } else {
            fetchReelsPage(context = context, query = null, category = cat, reset = true)
        }
    }

    fun loadMoreReels(context: Context) {
        if (_selectedReelCategory.value == ReelCategory.SAVED) return
        val token = nextReelsPageToken ?: return
        if (_isLoadingMoreReels.value) return
        val search = _reelSearchQuery.value
        if (search.isNotBlank()) {
            fetchReelsPage(context = context, query = search, category = null, reset = false, pageToken = token)
        } else {
            fetchReelsPage(
                context = context,
                query = lastReelsQueryUsed,
                category = _selectedReelCategory.value,
                reset = false,
                pageToken = token
            )
        }
    }

    private fun fetchReelsPage(
        context: Context,
        query: String?,
        category: ReelCategory?,
        reset: Boolean,
        pageToken: String? = null
    ) {
        viewModelScope.launch {
            if (reset) {
                _reelsState.value = UiState.Loading
                nextReelsPageToken = null
                if (category != null) lastReelsQueryUsed = null
            } else {
                _isLoadingMoreReels.value = true
            }

            val dataSaver = _reelsDataSaver.value
            val result = if (category != null && query.isNullOrBlank()) {
                YouTubeReelsRepository.fetchFreshCategoryShorts(
                    context = context,
                    category = category,
                    dataSaver = dataSaver,
                    excludeIds = sessionShownReelIds,
                    pageToken = pageToken,
                    lockedQuery = lastReelsQueryUsed
                )
            } else {
                val effectiveQuery = query?.takeIf { it.isNotBlank() } ?: category?.query ?: ReelCategory.TRENDING.query
                if (category != null && !reset && lastReelsQueryUsed != null) {
                    YouTubeReelsRepository.fetchFreshCategoryShorts(
                        context = context,
                        category = category,
                        dataSaver = dataSaver,
                        excludeIds = sessionShownReelIds,
                        pageToken = pageToken,
                        lockedQuery = lastReelsQueryUsed
                    )
                } else {
                    YouTubeReelsRepository.fetchShorts(
                        context = context,
                        query = effectiveQuery,
                        pageToken = pageToken,
                        dataSaver = dataSaver,
                        excludeIds = sessionShownReelIds
                    )
                }
            }

            result
                .onSuccess { page ->
                    nextReelsPageToken = page.nextPageToken
                    lastReelsQueryUsed = page.effectiveQueryUsed
                    val existing = if (reset) emptyList() else (_reelsState.value as? UiState.Success)?.data.orEmpty()
                    val merged = (existing + page.items).distinctBy { it.videoId }
                    merged.forEach { sessionShownReelIds.add(it.videoId) }
                    _reelsState.value = UiState.Success(merged)
                }
                .onFailure { err ->
                    if (reset) {
                        _reelsState.value = UiState.Error(err.localizedMessage ?: "Failed to load Reels")
                    } else {
                        _events.tryEmit(err.localizedMessage ?: "Could not load more Reels")
                    }
                }
            _isLoadingMoreReels.value = false
        }
    }

    fun toggleReelLike(context: Context, videoId: String) {
        val current = _likedReelIds.value
        val updated = if (videoId in current) current - videoId else current + videoId
        _likedReelIds.value = updated
        YouTubeReelsRepository.persistLikedIds(context, updated)
    }

    fun toggleReelSave(context: Context, reel: YouTubeReelItem) {
        val current = _savedReels.value
        val alreadySaved = current.any { it.videoId == reel.videoId }
        val updated = if (alreadySaved) {
            current.filterNot { it.videoId == reel.videoId }
        } else {
            listOf(reel) + current
        }
        _savedReels.value = updated
        YouTubeReelsRepository.persistSavedReels(context, updated)
        if (_selectedReelCategory.value == ReelCategory.SAVED) {
            _reelsState.value = UiState.Success(updated)
        }
        _events.tryEmit(if (alreadySaved) "Removed from Saved Reels" else "Reel saved")
    }

    fun shareReelToChat(room: ChatRoom, reel: YouTubeReelItem) {
        val shareText = buildString {
            append("🎬 ")
            append(reel.title)
            if (reel.channelTitle.isNotBlank()) {
                append("\n👤 ")
                append(reel.channelTitle)
            }
            append("\n")
            append(reel.shortsUrl)
        }
        sendMessage(room = room, text = shareText)
    }

    private fun unwrapFirestoreOrRethrow(error: Throwable, tagContext: String): Throwable {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error in $tagContext", rootError)
        return rootError
    }

    private companion object {
        const val TAG = "ChatgramVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
