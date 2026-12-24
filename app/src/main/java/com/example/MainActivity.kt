package com.example

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.data.ActiveChatWallpaperState
import com.example.data.BroadcastAnnouncement
import com.example.data.CallSession
import com.example.data.ChatMessage
import com.example.data.ChatPreference
import com.example.data.ChatgramRepository
import com.example.data.IceCandidateRecord
import com.example.data.UiState
import com.example.media.ChatgramNotificationCoordinator
import com.example.media.ChatgramNotificationHelper
import com.example.ui.AdminConsoleScreen
import com.example.ui.AnnouncementsSheet
import com.example.ui.AppLockOverlay
import com.example.ui.ApprovalGateScreen
import com.example.ui.AuthScreen
import com.example.ui.CallOverlayScreen
import com.example.ui.CallsHistoryScreen
import com.example.ui.ChatDetailScreen
import com.example.ui.ChatgramViewModel
import com.example.ui.ChatsScreen
import com.example.ui.ForwardMessageSheet
import com.example.ui.GroupMembersSheet
import com.example.ui.NewChatBottomSheet
import com.example.ui.PendingLoginCredentials
import com.example.ui.ProfileScreen
import com.example.ui.WallpaperPickerSheet
import com.example.ui.resolveChatTitle
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.ChatgramSurfaceStyle
import com.example.ui.theme.ChatgramTheme
import com.example.ui.theme.ChatoAppearanceState
import com.example.ui.theme.ChatoThemePrefs
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

const val ROUTE_CHATS = "chats"
const val ROUTE_CALLS = "calls"
const val ROUTE_ADMIN = "admin"
const val ROUTE_PROFILE = "profile"
const val ROUTE_CHAT_DETAIL = "chat/{chatId}"

class MainActivity : ComponentActivity() {
    private val pendingChatIdState = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        handleNotificationIntent(intent)
        enableEdgeToEdge()
        setContent {
            AppContent(
                pendingNotificationChatId = pendingChatIdState.value,
                onConsumedNotificationChatId = { pendingChatIdState.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        handleNotificationIntent(intent)
    }

    private fun handleNotificationIntent(intent: Intent?) {
        val chatId = intent?.getStringExtra(ChatgramNotificationHelper.EXTRA_OPEN_CHAT_ID)
        if (!chatId.isNullOrBlank()) {
            pendingChatIdState.value = chatId
            intent.removeExtra(ChatgramNotificationHelper.EXTRA_OPEN_CHAT_ID)
        }
    }
}

@Composable
fun AppContent(
    pendingNotificationChatId: String? = null,
    onConsumedNotificationChatId: () -> Unit = {}
) {
    val context = LocalContext.current
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var pendingCredentials by remember { mutableStateOf<PendingLoginCredentials?>(null) }
    var appearancePrefs by remember { mutableStateOf(ChatoThemePrefs.load(context)) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        LaunchedEffect(Unit) {
            ChatgramNotificationCoordinator.isAppInForeground = false
            ChatgramNotificationCoordinator.stop(context)
        }
        ChatgramTheme(
            darkTheme = true,
            themeColorIndex = appearancePrefs.themeColorIndex,
            dynamicColor = appearancePrefs.dynamicColor,
            surfaceStyle = appearancePrefs.surfaceStyle,
            bubbleStyle = appearancePrefs.bubbleStyle
        ) {
            AuthScreen(
                onAuthSuccess = { pending ->
                    pendingCredentials = pending
                    currentUser = Firebase.auth.currentUser
                }
            )
        }
    } else {
        val uid = user.uid
        key(uid) {
            ChatgramMainShell(
                currentUserId = uid,
                pendingCredentials = pendingCredentials,
                pendingNotificationChatId = pendingNotificationChatId,
                onConsumedNotificationChatId = onConsumedNotificationChatId,
                appearancePrefs = appearancePrefs,
                onUpdateSurfaceStyle = { style ->
                    ChatoThemePrefs.saveSurfaceStyle(context, style)
                    appearancePrefs = appearancePrefs.copy(surfaceStyle = style)
                },
                onUpdateBubbleStyle = { style ->
                    ChatoThemePrefs.saveBubbleStyle(context, style)
                    appearancePrefs = appearancePrefs.copy(bubbleStyle = style)
                },
                onUpdateDynamicColor = { enabled ->
                    ChatoThemePrefs.saveDynamicColor(context, enabled)
                    appearancePrefs = appearancePrefs.copy(dynamicColor = enabled)
                },
                onSyncDisplayPrefs = { dark, idx ->
                    ChatoThemePrefs.saveDisplay(context, dark, idx)
                    appearancePrefs = appearancePrefs.copy(darkTheme = dark, themeColorIndex = idx)
                },
                onConsumedPendingCredentials = { pendingCredentials = null }
            )
        }
    }
}

@Composable
fun ChatgramMainShell(
    currentUserId: String,
    pendingCredentials: PendingLoginCredentials?,
    pendingNotificationChatId: String?,
    onConsumedNotificationChatId: () -> Unit,
    appearancePrefs: ChatoAppearanceState,
    onUpdateSurfaceStyle: (ChatgramSurfaceStyle) -> Unit,
    onUpdateBubbleStyle: (ChatBubbleStyle) -> Unit,
    onUpdateDynamicColor: (Boolean) -> Unit,
    onSyncDisplayPrefs: (Boolean, Int) -> Unit,
    onConsumedPendingCredentials: () -> Unit
) {
    val shellContext = LocalContext.current
    val viewModel: ChatgramViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                ChatgramViewModel(ChatgramRepository(db), currentUserId, app.applicationContext)
            }
        }
    )

    val userAccount by viewModel.userAccount.collectAsStateWithLifecycle()
    val publicProfile by viewModel.publicProfile.collectAsStateWithLifecycle()
    val chatPrefsMap by viewModel.chatPrefsMap.collectAsStateWithLifecycle()
    val accessRequestsState by viewModel.accessRequestsState.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val callHistoryState by viewModel.callHistoryState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val activeCallSession by viewModel.activeCallSession.collectAsStateWithLifecycle()
    val activeCallIceCandidates by viewModel.activeCallIceCandidates.collectAsStateWithLifecycle()
    val activeChatRoom by viewModel.activeChatRoom.collectAsStateWithLifecycle()
    val activePeerProfile by viewModel.activePeerProfile.collectAsStateWithLifecycle()
    val activeChatWallpaperState by viewModel.activeChatWallpaperState.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val searchedProfile by viewModel.searchedProfile.collectAsStateWithLifecycle()
    val searchError by viewModel.searchError.collectAsStateWithLifecycle()
    val requesterProfiles by viewModel.requesterProfiles.collectAsStateWithLifecycle()
    val chatPeerProfiles by viewModel.chatPeerProfiles.collectAsStateWithLifecycle()
    val isAppLocked by viewModel.isAppLocked.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    LaunchedEffect(userAccount?.userId, pendingCredentials) {
        val account = userAccount ?: return@LaunchedEffect
        val pending = pendingCredentials ?: return@LaunchedEffect
        val targetHandle = pending.usernameId.ifBlank { account.handle }
        if (pending.usernameId.length >= 3 || pending.passcode.length >= 4) {
            val safePasscode = pending.passcode.ifBlank { "0000" }
            viewModel.submitAccessProfile(
                displayName = account.displayName.ifBlank { targetHandle },
                handle = targetHandle,
                passcode = safePasscode,
                note = "Submitted via Chato Login"
            )
        }
        onConsumedPendingCredentials()
    }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId, shellContext) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> {
                    ChatgramNotificationCoordinator.isAppInForeground = true
                    viewModel.onForegroundChanged(true)
                    ChatgramNotificationCoordinator.startIfAllowed(shellContext)
                }
                Lifecycle.Event.ON_STOP -> {
                    ChatgramNotificationCoordinator.isAppInForeground = false
                    viewModel.onForegroundChanged(false)
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val darkTheme = userAccount?.darkThemeEnabled ?: appearancePrefs.darkTheme
    val themeColorIndex = (userAccount?.themeColorIndex ?: appearancePrefs.themeColorIndex.toLong()).toInt()

    LaunchedEffect(userAccount?.darkThemeEnabled, userAccount?.themeColorIndex) {
        val acc = userAccount ?: return@LaunchedEffect
        onSyncDisplayPrefs(acc.darkThemeEnabled, acc.themeColorIndex.toInt().coerceIn(0, 9))
    }

    val isOwnerAdmin = remember(currentUserId) {
        val u = Firebase.auth.currentUser
        u != null && u.isEmailVerified && u.email.equals(ChatgramRepository.ADMIN_EMAIL, ignoreCase = true)
    }

    ChatgramTheme(
        darkTheme = darkTheme,
        themeColorIndex = themeColorIndex,
        dynamicColor = appearancePrefs.dynamicColor,
        surfaceStyle = appearancePrefs.surfaceStyle,
        bubbleStyle = appearancePrefs.bubbleStyle
    ) {
        val account = userAccount
        when {
            account == null -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }

            account.approvalStatus != "approved" && account.role != "admin" && !isOwnerAdmin -> {
                ApprovalGateScreen(
                    userAccount = account,
                    isBusy = isBusy,
                    onSubmitRequest = viewModel::submitAccessProfile
                )
            }

            isAppLocked -> {
                AppLockOverlay(
                    biometricEnabled = account.biometricEnabled,
                    title = "Chato Locked",
                    hasPinSet = account.appLockPinHash.isNotBlank(),
                    onVerifyPin = viewModel::unlockWithPin,
                    onBiometricSuccess = viewModel::unlockWithBiometric
                )
            }

            else -> {
                val effectiveAccount = if (isOwnerAdmin && (account.role != "admin" || account.approvalStatus != "approved")) {
                    account.copy(role = "admin", approvalStatus = "approved")
                } else {
                    account
                }
                ChatgramApprovedContent(
                    currentUserId = currentUserId,
                    viewModel = viewModel,
                    account = effectiveAccount,
                    publicProfile = publicProfile,
                    chatPrefsMap = chatPrefsMap,
                    accessRequestsState = accessRequestsState,
                    chatsState = chatsState,
                    callHistoryState = callHistoryState,
                    announcementsState = announcementsState,
                    activeCallSession = activeCallSession,
                    activeCallIceCandidates = activeCallIceCandidates,
                    activeChatRoom = activeChatRoom,
                    activePeerProfile = activePeerProfile,
                    activeChatWallpaperState = activeChatWallpaperState,
                    activeMessagesState = activeMessagesState,
                    searchedProfile = searchedProfile,
                    searchError = searchError,
                    requesterProfiles = requesterProfiles,
                    chatPeerProfiles = chatPeerProfiles,
                    pendingNotificationChatId = pendingNotificationChatId,
                    onConsumedNotificationChatId = onConsumedNotificationChatId,
                    onUpdateSurfaceStyle = onUpdateSurfaceStyle,
                    onUpdateBubbleStyle = onUpdateBubbleStyle,
                    onUpdateDynamicColor = onUpdateDynamicColor,
                    isBusy = isBusy
                )
            }
        }
    }
}

@Composable
private fun ChatgramApprovedContent(
    currentUserId: String,
    viewModel: ChatgramViewModel,
    account: com.example.data.UserAccount,
    publicProfile: com.example.data.PublicProfile?,
    chatPrefsMap: Map<String, ChatPreference>,
    accessRequestsState: UiState<List<com.example.data.AccessRequest>>,
    chatsState: UiState<List<com.example.data.ChatRoom>>,
    callHistoryState: UiState<List<CallSession>>,
    announcementsState: UiState<List<BroadcastAnnouncement>>,
    activeCallSession: CallSession?,
    activeCallIceCandidates: List<IceCandidateRecord>,
    activeChatRoom: com.example.data.ChatRoom?,
    activePeerProfile: com.example.data.PublicProfile?,
    activeChatWallpaperState: ActiveChatWallpaperState,
    activeMessagesState: UiState<List<ChatMessage>>,
    searchedProfile: com.example.data.PublicProfile?,
    searchError: String?,
    requesterProfiles: Map<String, com.example.data.PublicProfile>,
    chatPeerProfiles: Map<String, com.example.data.PublicProfile>,
    pendingNotificationChatId: String?,
    onConsumedNotificationChatId: () -> Unit,
    onUpdateSurfaceStyle: (ChatgramSurfaceStyle) -> Unit,
    onUpdateBubbleStyle: (ChatBubbleStyle) -> Unit,
    onUpdateDynamicColor: (Boolean) -> Unit,
    isBusy: Boolean
) {
    val context = LocalContext.current
    val navController = rememberNavController()
    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    var showNewChatSheet by remember { mutableStateOf(false) }
    var showWallpaperSheet by remember { mutableStateOf(false) }
    var showGroupMembersSheet by remember { mutableStateOf(false) }
    var showAnnouncementsSheet by remember { mutableStateOf(false) }
    var forwardingMessage by remember { mutableStateOf<ChatMessage?>(null) }
    var unlockedLockedChatIds by remember(currentUserId) { mutableStateOf(setOf<String>()) }
    var lockedFolderUnlocked by remember(currentUserId) { mutableStateOf(false) }
    var showLockedFolderAuthOverlay by remember(currentUserId) { mutableStateOf(false) }

    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, currentUserId) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                unlockedLockedChatIds = emptySet()
                lockedFolderUnlocked = false
                showLockedFolderAuthOverlay = false
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            ChatgramNotificationHelper.ensureChannels(context)
            ChatgramNotificationCoordinator.startIfAllowed(context)
        }
    }
    var requestedNotificationOnce by remember(currentUserId) { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        ChatgramNotificationHelper.ensureChannels(context)
        if (!requestedNotificationOnce &&
            account.notificationsEnabled &&
            Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            !ChatgramNotificationHelper.canPostNotifications(context)
        ) {
            requestedNotificationOnce = true
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val isAdmin = account.role == "admin"
    val topLevelRoutes = if (isAdmin) {
        setOf(ROUTE_CHATS, ROUTE_ADMIN, ROUTE_PROFILE)
    } else {
        setOf(ROUTE_CHATS, ROUTE_PROFILE)
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showTopLevelNav = currentRoute in topLevelRoutes

    LaunchedEffect(
        account.notificationsEnabled,
        account.blockedUserIds,
        isAdmin,
        chatPrefsMap,
        activeChatRoom?.id,
        currentRoute
    ) {
        ChatgramNotificationCoordinator.notificationsEnabled = account.notificationsEnabled
        ChatgramNotificationCoordinator.isAdmin = isAdmin
        ChatgramNotificationCoordinator.blockedUserIds = account.blockedUserIds.toSet()
        ChatgramNotificationCoordinator.mutedChatIds = chatPrefsMap.filterValues { it.muted }.keys
        ChatgramNotificationCoordinator.lockedChatIds = chatPrefsMap.filterValues { it.locked }.keys
        ChatgramNotificationCoordinator.activeChatId =
            if (currentRoute == ROUTE_CHAT_DETAIL) activeChatRoom?.id else null
        if (account.notificationsEnabled) {
            ChatgramNotificationCoordinator.startIfAllowed(context)
        } else {
            ChatgramNotificationCoordinator.stop(context)
        }
    }

    fun navigateTopLevel(route: String) {
        navController.navigate(route) {
            popUpTo(navController.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    fun openChat(chatId: String) {
        viewModel.selectChat(chatId)
        navController.navigate("chat/$chatId") {
            launchSingleTop = true
        }
    }

    LaunchedEffect(pendingNotificationChatId) {
        val targetChatId = pendingNotificationChatId
        if (!targetChatId.isNullOrBlank()) {
            openChat(targetChatId)
            onConsumedNotificationChatId()
        }
    }

    fun unlockLockedFolder() {
        lockedFolderUnlocked = true
        val allLockedIds = chatPrefsMap.filterValues { it.locked }.keys
        unlockedLockedChatIds = unlockedLockedChatIds + allLockedIds
        showLockedFolderAuthOverlay = false
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (showTopLevelNav && !useRail) {
                    val navItemColors = NavigationBarItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Column(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(1.dp)
                                .background(
                                    Brush.horizontalGradient(
                                        colors = listOf(
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f),
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                            MaterialTheme.colorScheme.tertiary.copy(alpha = 0.45f),
                                            MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                                        )
                                    )
                                )
                        )
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f),
                            windowInsets = WindowInsets.navigationBars
                        ) {
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_CHATS,
                                onClick = { navigateTopLevel(ROUTE_CHATS) },
                                colors = navItemColors,
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_CHATS) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                        contentDescription = stringResource(R.string.tab_chats)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_chats)) }
                            )
                            if (isAdmin) {
                                NavigationBarItem(
                                    selected = currentRoute == ROUTE_ADMIN,
                                    onClick = { navigateTopLevel(ROUTE_ADMIN) },
                                    colors = navItemColors,
                                    icon = {
                                        Icon(
                                            imageVector = if (currentRoute == ROUTE_ADMIN) Icons.Filled.AdminPanelSettings else Icons.Outlined.AdminPanelSettings,
                                            contentDescription = "Admin"
                                        )
                                    },
                                    label = { Text("Admin") }
                                )
                            }
                            NavigationBarItem(
                                selected = currentRoute == ROUTE_PROFILE,
                                onClick = { navigateTopLevel(ROUTE_PROFILE) },
                                colors = navItemColors,
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_PROFILE) Icons.Filled.Person else Icons.Outlined.PersonOutline,
                                        contentDescription = stringResource(R.string.tab_profile)
                                    )
                                },
                                label = { Text(stringResource(R.string.tab_profile)) }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .then(
                        if (showTopLevelNav) {
                            Modifier
                                .consumeWindowInsets(innerPadding)
                                .imePadding()
                        } else {
                            Modifier
                        }
                    )
            ) {
                if (showTopLevelNav && useRail) {
                    val railItemColors = NavigationRailItemDefaults.colors(
                        selectedIconColor = MaterialTheme.colorScheme.primary,
                        selectedTextColor = MaterialTheme.colorScheme.primary,
                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.2f),
                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface.copy(alpha = 0.96f)
                    ) {
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_CHATS,
                            onClick = { navigateTopLevel(ROUTE_CHATS) },
                            colors = railItemColors,
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_CHATS) Icons.Filled.ChatBubble else Icons.Outlined.ChatBubbleOutline,
                                    contentDescription = stringResource(R.string.tab_chats)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_chats)) }
                        )
                        if (isAdmin) {
                            NavigationRailItem(
                                selected = currentRoute == ROUTE_ADMIN,
                                onClick = { navigateTopLevel(ROUTE_ADMIN) },
                                colors = railItemColors,
                                icon = {
                                    Icon(
                                        imageVector = if (currentRoute == ROUTE_ADMIN) Icons.Filled.AdminPanelSettings else Icons.Outlined.AdminPanelSettings,
                                        contentDescription = "Admin"
                                    )
                                },
                                label = { Text("Admin") }
                            )
                        }
                        NavigationRailItem(
                            selected = currentRoute == ROUTE_PROFILE,
                            onClick = { navigateTopLevel(ROUTE_PROFILE) },
                            colors = railItemColors,
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == ROUTE_PROFILE) Icons.Filled.Person else Icons.Outlined.PersonOutline,
                                    contentDescription = stringResource(R.string.tab_profile)
                                )
                            },
                            label = { Text(stringResource(R.string.tab_profile)) }
                        )
                    }
                }

                NavHost(
                    navController = navController,
                    startDestination = ROUTE_CHATS,
                    modifier = Modifier.weight(1f)
                ) {
                    composable(ROUTE_CHATS) {
                        val announcementsList = (announcementsState as? UiState.Success)?.data.orEmpty()
                        ChatsScreen(
                            currentUserId = currentUserId,
                            userAccount = account,
                            chatsState = chatsState,
                            chatPrefsMap = chatPrefsMap,
                            announcements = announcementsList,
                            searchedProfile = searchedProfile,
                            searchError = searchError,
                            requesterProfiles = requesterProfiles,
                            peerProfiles = chatPeerProfiles,
                            lockedChatsUnlocked = lockedFolderUnlocked,
                            onRequestUnlockLockedChats = {
                                if (account.appLockPinHash.isNotBlank() || account.biometricEnabled) {
                                    showLockedFolderAuthOverlay = true
                                } else {
                                    unlockLockedFolder()
                                    viewModel.emitMessage("Tip: Set a PIN in Profile -> Privacy & Security to guard Locked Chats")
                                }
                            },
                            onLockLockedFolder = {
                                lockedFolderUnlocked = false
                                unlockedLockedChatIds = emptySet()
                            },
                            onLookupId = viewModel::lookupInstagramId,
                            onClearLookup = viewModel::clearIdLookup,
                            onLoadRequesterProfiles = viewModel::loadRequesterProfiles,
                            onRespondChatRequest = { room, accept ->
                                viewModel.respondToChatRequest(
                                    room = room,
                                    accept = accept,
                                    onAcceptedOpen = { cid -> openChat(cid) }
                                )
                            },
                            onStartDirectChat = { handle ->
                                viewModel.startDirectChat(handle) { chatId -> openChat(chatId) }
                            },
                            onOpenChat = ::openChat,
                            onOpenNewChatSheet = {
                                viewModel.clearIdLookup()
                                showNewChatSheet = true
                            },
                            onOpenAnnouncements = { showAnnouncementsSheet = true },
                            onTogglePin = viewModel::setChatPinned,
                            onToggleMute = viewModel::setChatMuted,
                            onDeleteChat = { room -> viewModel.deleteSingleChat(room) {} },
                            onDeleteAllChats = viewModel::deleteAllChats,
                            onLockNow = viewModel::lockAppNow
                        )
                    }

                    composable(ROUTE_CALLS) {
                        CallsHistoryScreen(
                            currentUserId = currentUserId,
                            callHistoryState = callHistoryState,
                            chatsState = chatsState,
                            peerProfiles = chatPeerProfiles,
                            onStartCall = viewModel::startCall,
                            onDeleteCall = { call -> viewModel.deleteCallRecord(call.id) },
                            onClearAllCalls = viewModel::clearCallHistory,
                            onBack = {
                                if (!navController.popBackStack()) {
                                    navigateTopLevel(ROUTE_PROFILE)
                                }
                            }
                        )
                    }

                    if (isAdmin) {
                        composable(ROUTE_ADMIN) {
                            AdminConsoleScreen(
                                userAccount = account,
                                requestsState = accessRequestsState,
                                announcementsState = announcementsState,
                                isBusy = isBusy,
                                onReviewRequest = viewModel::reviewAccessRequest,
                                onDeleteRequest = viewModel::deleteAccessRequest,
                                onPublishAnnouncement = viewModel::publishAnnouncement,
                                onDeleteAnnouncement = viewModel::deleteAnnouncement,
                                onSaveAppLock = viewModel::updateAppLock,
                                onLockNow = viewModel::lockAppNow,
                                onToggleDarkTheme = viewModel::toggleDarkTheme
                            )
                        }
                    }

                    composable(ROUTE_PROFILE) {
                        val chatsList = (chatsState as? UiState.Success)?.data.orEmpty()
                        ProfileScreen(
                            userAccount = account,
                            publicProfile = publicProfile,
                            chats = chatsList,
                            peerProfiles = chatPeerProfiles,
                            isBusy = isBusy,
                            onSaveProfile = viewModel::updateProfile,
                            onSaveAppLock = viewModel::updateAppLock,
                            onLockNow = viewModel::lockAppNow,
                            onUpdateTheme = viewModel::updateThemeAppearance,
                            onUpdateSurfaceStyle = onUpdateSurfaceStyle,
                            onUpdateBubbleStyle = onUpdateBubbleStyle,
                            onUpdateDynamicColor = onUpdateDynamicColor,
                            onSetAccountPrivacy = viewModel::setAccountPrivacy,
                            onUnblockUser = { uid -> viewModel.setUserBlocked(uid, false) },
                            onOpenCallHistory = {
                                navController.navigate(ROUTE_CALLS) {
                                    launchSingleTop = true
                                }
                            },
                            onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    }

                    composable(
                        route = ROUTE_CHAT_DETAIL,
                        arguments = listOf(navArgument("chatId") { type = NavType.StringType })
                    ) { entry ->
                        val chatId = entry.arguments?.getString("chatId").orEmpty()
                        LaunchedEffect(chatId) {
                            viewModel.selectChat(chatId)
                        }
                        val roomPref = chatPrefsMap[chatId]
                        val isChatLocked = roomPref?.locked == true && chatId !in unlockedLockedChatIds
                        val peerId = if (activeChatRoom?.roomType == "direct" && activeChatRoom.participantIds.size == 2) {
                            activeChatRoom.participantIds.firstOrNull { it != currentUserId }
                        } else null
                        val isPeerBlocked = peerId != null && peerId in account.blockedUserIds

                        val lockTitlePeer = peerId?.let { chatPeerProfiles[it] } ?: activePeerProfile
                        if (isChatLocked) {
                            AppLockOverlay(
                                biometricEnabled = account.biometricEnabled,
                                title = "Chat Locked",
                                subtitle = activeChatRoom?.let { "Unlock ${resolveChatTitle(it, currentUserId, lockTitlePeer)}" } ?: "Unlock private chat",
                                hasPinSet = account.appLockPinHash.isNotBlank(),
                                onVerifyPin = { pin ->
                                    val matches = ChatgramRepository.sha256(pin.trim()) == account.appLockPinHash
                                    if (matches) {
                                        unlockedLockedChatIds = unlockedLockedChatIds + chatId
                                    }
                                    matches
                                },
                                onBiometricSuccess = {
                                    unlockedLockedChatIds = unlockedLockedChatIds + chatId
                                },
                                onCancel = {
                                    viewModel.selectChat(null)
                                    navController.popBackStack()
                                }
                            )
                        } else {
                            val currentUploadProgress by viewModel.uploadProgress.collectAsStateWithLifecycle()
                            ChatDetailScreen(
                                currentUserId = currentUserId,
                                room = activeChatRoom,
                                peerProfile = activePeerProfile,
                                peerProfiles = chatPeerProfiles,
                                chatPref = roomPref,
                                wallpaperState = activeChatWallpaperState,
                                isPeerBlocked = isPeerBlocked,
                                messagesState = activeMessagesState,
                                uploadProgress = currentUploadProgress,
                                onBack = {
                                    viewModel.selectChat(null)
                                    navController.popBackStack()
                                },
                                onRespondChatRequest = { room, accept ->
                                    viewModel.respondToChatRequest(room, accept)
                                    if (!accept) {
                                        viewModel.selectChat(null)
                                        navController.popBackStack()
                                    }
                                },
                                onSendMessage = { room, text, replyTo, scheduledAt ->
                                    viewModel.sendMessage(room, text, replyTo, scheduledAt)
                                },
                                onSendScheduledNow = viewModel::sendScheduledNow,
                                onSendMediaMessage = { room, text, type, b64, fName, mime, dur, reply, viewOnce ->
                                    viewModel.sendMediaMessage(room, text, type, b64, fName, mime, dur, reply, viewOnce)
                                },
                                onSendFileOrVideoUri = { room, uri, forceVideo, caption, reply ->
                                    viewModel.sendFileOrVideoUri(context, room, uri, forceVideo, caption, reply)
                                },
                                onDownloadChunkedMedia = { chatId, msg, onReady ->
                                    viewModel.downloadChunkedMedia(context, chatId, msg, onReady)
                                },
                                onMarkViewOnceViewed = viewModel::markViewOnceViewed,
                                onEditMessage = viewModel::editMessage,
                                onToggleReaction = viewModel::toggleReaction,
                                onDeleteMessage = viewModel::deleteMessage,
                                onDeleteMessageForMe = viewModel::deleteMessageForMe,
                                onForwardRequest = { forwardingMessage = it },
                                onClearMessages = viewModel::clearChatMessages,
                                onDeleteChat = { room ->
                                    viewModel.deleteSingleChat(room) {
                                        viewModel.selectChat(null)
                                        navController.popBackStack()
                                    }
                                },
                                onTypingChanged = viewModel::onTypingChanged,
                                onMarkRead = viewModel::markChatAsRead,
                                onTogglePin = viewModel::setChatPinned,
                                onToggleMute = viewModel::setChatMuted,
                                onToggleLock = { cid, locked ->
                                    viewModel.setChatLocked(cid, locked)
                                    if (locked) {
                                        unlockedLockedChatIds = unlockedLockedChatIds + cid
                                    } else {
                                        unlockedLockedChatIds = unlockedLockedChatIds - cid
                                    }
                                },
                                onSetDisappearingTimer = viewModel::setDisappearingTimer,
                                onCreatePoll = viewModel::createPoll,
                                onVotePoll = viewModel::votePoll,
                                onToggleStar = viewModel::toggleStarMessage,
                                onToggleBlock = viewModel::setUserBlocked,
                                onOpenGroupMembers = { showGroupMembersSheet = true },
                                onStartCall = viewModel::startCall,
                                onOpenWallpaperPicker = { showWallpaperSheet = true },
                                onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showLockedFolderAuthOverlay) {
        AppLockOverlay(
            biometricEnabled = account.biometricEnabled,
            title = "Locked Chats",
            subtitle = "Verify identity to view locked chats",
            hasPinSet = account.appLockPinHash.isNotBlank(),
            onVerifyPin = { pin ->
                val matches = ChatgramRepository.sha256(pin.trim()) == account.appLockPinHash
                if (matches) {
                    unlockLockedFolder()
                }
                matches
            },
            onBiometricSuccess = { unlockLockedFolder() },
            onCancel = { showLockedFolderAuthOverlay = false }
        )
    }

    if (showNewChatSheet) {
        NewChatBottomSheet(
            isBusy = isBusy,
            searchedProfile = searchedProfile,
            searchError = searchError,
            onLookupId = viewModel::lookupInstagramId,
            onDismiss = {
                viewModel.clearIdLookup()
                showNewChatSheet = false
            },
            onStartDirectChat = { handle ->
                viewModel.startDirectChat(handle) { chatId ->
                    viewModel.clearIdLookup()
                    showNewChatSheet = false
                    openChat(chatId)
                }
            },
            onCreateGroup = { title, subtitle, joinable ->
                viewModel.createGroup(title, subtitle, joinable) { chatId ->
                    showNewChatSheet = false
                    openChat(chatId)
                }
            },
            onJoinByCode = { code ->
                viewModel.joinGroupByCode(code) { chatId ->
                    showNewChatSheet = false
                    openChat(chatId)
                }
            },
            onOpenSavedNotes = {
                viewModel.openSavedNotes { chatId ->
                    showNewChatSheet = false
                    openChat(chatId)
                }
            }
        )
    }

    if (showWallpaperSheet && activeChatRoom != null) {
        WallpaperPickerSheet(
            currentState = activeChatWallpaperState,
            onDismiss = { showWallpaperSheet = false },
            onSelectWallpaper = { wp, dim ->
                viewModel.setWallpaper(activeChatRoom.id, wp, dim)
                showWallpaperSheet = false
            },
            onSetCustomPhoto = { b64, dim ->
                viewModel.setCustomPhotoWallpaper(activeChatRoom.id, b64, dim)
                if (b64.isNotBlank()) {
                    showWallpaperSheet = false
                }
            },
            onUpdateDimPercent = { dim ->
                viewModel.setWallpaperDim(activeChatRoom.id, activeChatWallpaperState, dim)
            },
            onNotify = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
        )
    }

    forwardingMessage?.let { msg ->
        val chatsList = (chatsState as? UiState.Success)?.data.orEmpty()
        ForwardMessageSheet(
            currentUserId = currentUserId,
            chats = chatsList,
            peerProfiles = chatPeerProfiles,
            onDismiss = { forwardingMessage = null },
            onForwardToChat = { targetRoom ->
                forwardingMessage = null
                viewModel.forwardMessage(targetRoom, msg)
            }
        )
    }

    if (showGroupMembersSheet && activeChatRoom != null && activeChatRoom.roomType == "group") {
        GroupMembersSheet(
            room = activeChatRoom,
            currentUserId = currentUserId,
            peerProfiles = chatPeerProfiles,
            isBusy = isBusy,
            onDismiss = { showGroupMembersSheet = false },
            onAddMember = { handle -> viewModel.addGroupMember(activeChatRoom, handle) },
            onRemoveMember = { uid -> viewModel.removeGroupMember(activeChatRoom, uid) },
            onLeaveGroup = {
                showGroupMembersSheet = false
                viewModel.deleteSingleChat(activeChatRoom) {
                    viewModel.selectChat(null)
                    navController.popBackStack()
                }
            }
        )
    }

    if (showAnnouncementsSheet) {
        val announcementsList = (announcementsState as? UiState.Success)?.data.orEmpty()
        AnnouncementsSheet(
            announcements = announcementsList,
            isAdmin = isAdmin,
            onDismiss = { showAnnouncementsSheet = false },
            onDelete = viewModel::deleteAnnouncement
        )
    }

    activeCallSession?.let { callSession ->
        CallOverlayScreen(
            callSession = callSession,
            currentUserId = currentUserId,
            iceCandidates = activeCallIceCandidates,
            peerProfiles = chatPeerProfiles,
            onAnswerCall = viewModel::answerCall,
            onSaveOffer = viewModel::saveCallOffer,
            onSaveAnswer = viewModel::saveCallAnswer,
            onSendIceCandidate = viewModel::sendIceCandidate,
            onEndCall = viewModel::endCall
        )
    }
}
