package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessRequest
import com.example.data.ChatMessage
import com.example.data.ChatPreference
import com.example.data.ChatRoom
import com.example.data.ChatWallpaper
import com.example.data.ChatgramRepository
import com.example.data.MomentPost
import com.example.data.PublicProfile
import com.example.data.UiState
import com.example.data.UserAccount
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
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

@OptIn(ExperimentalCoroutinesApi::class)
class ChatgramViewModel(
    private val repository: ChatgramRepository,
    val currentUserId: String
) : ViewModel() {

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _isAppLocked = MutableStateFlow(false)
    val isAppLocked: StateFlow<Boolean> = _isAppLocked.asStateFlow()

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _searchedProfile = MutableStateFlow<PublicProfile?>(null)
    val searchedProfile: StateFlow<PublicProfile?> = _searchedProfile.asStateFlow()

    private val _searchError = MutableStateFlow<String?>(null)
    val searchError: StateFlow<String?> = _searchError.asStateFlow()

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

    val activeChatWallpaper: StateFlow<ChatWallpaper> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) flowOf(null)
            else repository.observeChatPreference(currentUserId, chatId)
        }
        .map { pref: ChatPreference? -> ChatWallpaper.fromId(pref?.wallpaperId) }
        .catch { error ->
            unwrapFirestoreOrRethrow(error, "observeChatPreference")
            emit(ChatWallpaper.OBSIDIAN)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = ChatWallpaper.OBSIDIAN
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

    init {
        viewModelScope.launch {
            repository.ensureUserProvisioned()
                .onSuccess { account ->
                    if (!hasInitializedLockCheck && account.appLockEnabled && account.appLockPinHash.isNotBlank()) {
                        _isAppLocked.value = true
                    }
                    hasInitializedLockCheck = true
                }
                .onFailure { error ->
                    _events.tryEmit(error.localizedMessage ?: "Failed to initialize Chatgram")
                }
        }
    }

    fun onForegroundChanged(isForeground: Boolean) {
        val account = userAccount.value
        val handle = account?.handle.orEmpty()
        viewModelScope.launch {
            if (handle.isNotBlank()) {
                repository.updatePresence(handle, online = isForeground)
            }
        }
        if (!isForeground && account != null && account.appLockEnabled && account.lockOnBackground && account.appLockPinHash.isNotBlank()) {
            _isAppLocked.value = true
        }
    }

    fun lockAppNow() {
        val account = userAccount.value ?: return
        if (account.appLockEnabled && account.appLockPinHash.isNotBlank()) {
            _isAppLocked.value = true
        } else {
            _events.tryEmit("Set a PIN and enable App Lock first")
        }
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
                    _events.tryEmit(if (approve) "User approved!" else "User rejected")
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Action failed") }
            _isBusy.value = false
        }
    }

    fun updateAppLock(enabled: Boolean, newPin: String?, lockOnBackground: Boolean) {
        viewModelScope.launch {
            _isBusy.value = true
            repository.updateAppLockSettings(enabled, newPin, lockOnBackground)
                .onSuccess { _events.tryEmit(if (enabled) "App Lock enabled" else "App Lock disabled") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not save App Lock") }
            _isBusy.value = false
        }
    }

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            repository.updateDarkTheme(enabled)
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
        _selectedChatId.value = chatId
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

    fun setWallpaper(chatId: String, wallpaper: ChatWallpaper) {
        viewModelScope.launch {
            repository.setChatWallpaper(chatId, wallpaper.id)
                .onSuccess { _events.tryEmit("Wallpaper set to ${wallpaper.label}") }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not change wallpaper") }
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

    fun sendMessage(room: ChatRoom, text: String, replyTo: ChatMessage? = null) {
        val senderName = publicProfile.value?.displayName
            ?: userAccount.value?.displayName
            ?: "Member"
        val senderEmoji = publicProfile.value?.avatarEmoji ?: "💬"
        viewModelScope.launch {
            repository.sendMessage(room, senderName, senderEmoji, text, replyTo)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Message failed to send") }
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

    fun postMoment(caption: String, moodTag: String, gradientIndex: Long, onPosted: () -> Unit = {}) {
        val account = userAccount.value ?: return
        val emoji = publicProfile.value?.avatarEmoji ?: "✨"
        val contactIds = (chatsState.value as? UiState.Success)?.data
            ?.flatMap { it.participantIds }
            ?.distinct()
            ?: emptyList()
        viewModelScope.launch {
            _isBusy.value = true
            repository.postMoment(account, emoji, caption, moodTag, gradientIndex, contactIds)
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
