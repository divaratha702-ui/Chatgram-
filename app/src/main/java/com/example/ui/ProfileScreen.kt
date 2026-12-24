package com.example.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.ChatBubble
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Layers
import androidx.compose.material.icons.filled.LightMode
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Public
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.R
import com.example.auth.signOut
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.data.UserAccount
import com.example.media.ChatgramBiometricHelper
import com.example.media.ChatgramMediaHelper
import com.example.media.ChatgramNotificationHelper
import com.example.ui.theme.AccentPalette
import com.example.ui.theme.ChatBubbleStyle
import com.example.ui.theme.ChatgramSurfaceStyle
import com.example.ui.theme.ChatgramThemePreset
import com.example.ui.theme.LocalChatoAppearance
import com.example.ui.theme.adaptiveReadTickColor
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class ProfileSubPage {
    MAIN,
    EDIT_PROFILE,
    THEME,
    PRIVACY
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    userAccount: UserAccount?,
    publicProfile: PublicProfile?,
    chats: List<ChatRoom>,
    peerProfiles: Map<String, PublicProfile> = emptyMap(),
    isBusy: Boolean,
    onSaveProfile: (String, String, String, String, String, String, Long, Boolean) -> Unit,
    onSaveAppLock: (Boolean, String?, Boolean, Boolean) -> Unit,
    onLockNow: () -> Unit,
    onUpdateTheme: (Boolean, Long) -> Unit,
    onUpdateSurfaceStyle: (ChatgramSurfaceStyle) -> Unit,
    onUpdateBubbleStyle: (ChatBubbleStyle) -> Unit,
    onUpdateDynamicColor: (Boolean) -> Unit,
    onSetAccountPrivacy: (Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onOpenCallHistory: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val biometricAvailable = remember(context) { ChatgramBiometricHelper.isAvailable(context) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var osNotificationsEnabled by remember {
        mutableStateOf(ChatgramNotificationHelper.areAppNotificationsEffectivelyEnabled(context))
    }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                osNotificationsEnabled = ChatgramNotificationHelper.areAppNotificationsEffectivelyEnabled(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    var subPage by remember { mutableStateOf(ProfileSubPage.MAIN) }
    BackHandler(enabled = subPage != ProfileSubPage.MAIN) {
        subPage = ProfileSubPage.MAIN
    }

    var displayName by remember(userAccount?.displayName) {
        mutableStateOf(userAccount?.displayName ?: "")
    }
    var handle by remember(userAccount?.handle) {
        mutableStateOf(userAccount?.handle ?: "")
    }
    var bio by remember(publicProfile?.bio) {
        mutableStateOf(publicProfile?.bio ?: "Hey there! I'm on Chato.")
    }
    var statusText by remember(publicProfile?.statusText) {
        mutableStateOf(publicProfile?.statusText ?: "Online on Chato")
    }
    var avatarEmoji by remember(publicProfile?.avatarEmoji) {
        mutableStateOf(publicProfile?.avatarEmoji ?: "💬")
    }
    var avatarImageBase64 by remember(publicProfile?.avatarImageBase64) {
        mutableStateOf(publicProfile?.avatarImageBase64 ?: "")
    }
    var accentIndex by remember(publicProfile?.accentIndex) {
        mutableLongStateOf(publicProfile?.accentIndex ?: 0L)
    }
    var notificationsEnabled by remember(userAccount?.notificationsEnabled) {
        mutableStateOf(userAccount?.notificationsEnabled ?: true)
    }
    var appLockEnabled by remember(userAccount?.appLockEnabled) {
        mutableStateOf(userAccount?.appLockEnabled ?: false)
    }
    var lockOnBg by remember(userAccount?.lockOnBackground) {
        mutableStateOf(userAccount?.lockOnBackground ?: true)
    }
    var biometricEnabled by remember(userAccount?.biometricEnabled) {
        mutableStateOf(userAccount?.biometricEnabled ?: false)
    }
    var pinInput by remember { mutableStateOf("") }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        osNotificationsEnabled = ChatgramNotificationHelper.areAppNotificationsEffectivelyEnabled(context)
        if (granted) {
            ChatgramNotificationHelper.ensureChannels(context)
            onNotify("Push notifications enabled")
        } else {
            onNotify("Notification permission denied; tap Open Settings to enable alerts")
        }
    }

    val avatarPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        if (uri != null) {
            scope.launch {
                val res = withContext(Dispatchers.IO) {
                    ChatgramMediaHelper.compressImageUriToBase64(
                        context = context,
                        uri = uri,
                        maxDimension = 256,
                        maxBase64Length = 150_000
                    )
                }
                res.onSuccess { b64 ->
                    avatarImageBase64 = b64
                    onNotify("Photo selected — tap Save Profile to publish")
                }.onFailure {
                    onNotify(it.localizedMessage ?: "Could not load avatar photo")
                }
            }
        }
    }

    LaunchedEffect(userAccount, publicProfile) {
        if (userAccount != null) {
            if (displayName.isBlank()) displayName = userAccount.displayName
            if (handle.isBlank()) handle = userAccount.handle
        }
        if (publicProfile != null) {
            bio = publicProfile.bio
            statusText = publicProfile.statusText
            avatarEmoji = publicProfile.avatarEmoji
            avatarImageBase64 = publicProfile.avatarImageBase64
            accentIndex = publicProfile.accentIndex
        }
    }

    val emojiChoices = listOf("💬", "👑", "🚀", "⚡", "🎨", "🎧", "☕", "🔥")
    val blockedIds = userAccount?.blockedUserIds.orEmpty()
    val isPrivateAccount = userAccount?.accountPrivacy == "private"
    val appearance = LocalChatoAppearance.current
    val darkThemeEnabled = userAccount?.darkThemeEnabled ?: appearance.darkTheme
    val activeColorIndex = (userAccount?.themeColorIndex ?: appearance.themeColorIndex.toLong()).toInt()
    val activePreset = ChatgramThemePreset.fromIndex(activeColorIndex)

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        ChatgramAuroraBackdrop()

        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .statusBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            when (subPage) {
                ProfileSubPage.MAIN -> {
                    Text(
                        text = stringResource(R.string.tab_profile),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold
                    )

                    // Neon Glass Hero Card: ONLY Profile Photo + Display Name + gradient Edit Profile pill button
                    NeonGlassCard(
                        shape = RoundedCornerShape(26.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 24.dp, horizontal = 20.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            ChatgramAvatar(
                                emoji = avatarEmoji,
                                accentIndex = accentIndex,
                                size = 94.dp,
                                hasRing = true,
                                showOnlineDot = false,
                                imageBase64 = avatarImageBase64
                            )
                            Text(
                                text = displayName.ifBlank { "Chato User" },
                                style = MaterialTheme.typography.headlineSmall,
                                fontWeight = FontWeight.Bold,
                                textAlign = TextAlign.Center,
                                modifier = Modifier.testTag("profile_main_name")
                            )

                            Surface(
                                onClick = { subPage = ProfileSubPage.EDIT_PROFILE },
                                shape = RoundedCornerShape(50),
                                color = Color.Transparent,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(48.dp)
                                    .testTag("open_edit_profile_button")
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .clip(RoundedCornerShape(50))
                                        .background(
                                            Brush.horizontalGradient(
                                                listOf(
                                                    MaterialTheme.colorScheme.primary,
                                                    MaterialTheme.colorScheme.tertiary
                                                )
                                            )
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Edit,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.onPrimary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                        Text(
                                            text = "Edit Profile",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = MaterialTheme.colorScheme.onPrimary
                                        )
                                    }
                                }
                            }
                        }
                    }

                    // Grouped Neon Glass Settings Card matching mockup menu rows
                    NeonGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(modifier = Modifier.fillMaxWidth()) {
                            val presetLabel = if (appearance.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                "Dynamic"
                            } else {
                                activePreset.label
                            }
                            ProfileGroupedRow(
                                icon = Icons.Filled.Palette,
                                title = "Theme & Appearance",
                                subtitle = "${if (darkThemeEnabled) "Black Mode" else "White Mode"} · ${appearance.surfaceStyle.label} · $presetLabel",
                                tag = "open_theme_settings_button",
                                onClick = { subPage = ProfileSubPage.THEME }
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            ProfileGroupedRow(
                                icon = Icons.Filled.Shield,
                                title = "Privacy & Security",
                                subtitle = "${if (isPrivateAccount) "Private Account" else "Public Account"} · App Lock & alerts",
                                tag = "open_privacy_settings_button",
                                onClick = { subPage = ProfileSubPage.PRIVACY }
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
                                modifier = Modifier.padding(horizontal = 16.dp)
                            )
                            ProfileGroupedRow(
                                icon = Icons.Filled.Call,
                                title = "Call History",
                                subtitle = "Voice & video call logs",
                                tag = "open_call_history_button",
                                onClick = onOpenCallHistory
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(4.dp))

                    OutlinedButton(
                        onClick = {
                            signOut(credentialManager = credentialManager, scope = scope)
                        },
                        shape = RoundedCornerShape(18.dp),
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.55f)),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(50.dp)
                            .testTag("sign_out_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(stringResource(R.string.sign_out))
                    }
                }

                ProfileSubPage.EDIT_PROFILE -> {
                    SubPageHeader(
                        title = "Edit Profile",
                        onBack = { subPage = ProfileSubPage.MAIN }
                    )

                    NeonGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(18.dp),
                            verticalArrangement = Arrangement.spacedBy(14.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ChatgramAvatar(
                                emoji = avatarEmoji,
                                accentIndex = accentIndex,
                                size = 84.dp,
                                hasRing = true,
                                showOnlineDot = false,
                                imageBase64 = avatarImageBase64
                            )
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        avatarPickerLauncher.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    },
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Icon(Icons.Filled.AddPhotoAlternate, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(if (avatarImageBase64.isBlank()) "Set Photo" else "Change Photo")
                                }
                                if (avatarImageBase64.isNotBlank()) {
                                    OutlinedButton(
                                        onClick = { avatarImageBase64 = "" },
                                        modifier = Modifier.height(48.dp)
                                    ) {
                                        Icon(Icons.Filled.DeleteOutline, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Remove")
                                    }
                                }
                            }
                        }
                    }

                    NeonGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Avatar Badge", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                emojiChoices.forEach { emoji ->
                                    val selected = avatarEmoji == emoji
                                    Surface(
                                        onClick = { avatarEmoji = emoji },
                                        shape = CircleShape,
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer
                                        else MaterialTheme.colorScheme.surfaceVariant,
                                        modifier = Modifier.size(48.dp)
                                    ) {
                                        Box(contentAlignment = Alignment.Center) {
                                            Text(emoji, fontSize = 22.sp)
                                        }
                                    }
                                }
                            }

                            Text("Profile Ring Color", style = MaterialTheme.typography.titleSmall)
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                AccentPalette.forEachIndexed { idx, pair ->
                                    val isSelected = accentIndex == idx.toLong()
                                    Box(
                                        modifier = Modifier
                                            .size(48.dp)
                                            .clip(CircleShape)
                                            .clickable { accentIndex = idx.toLong() }
                                            .padding(if (isSelected) 2.dp else 6.dp)
                                            .clip(CircleShape)
                                            .background(Brush.linearGradient(listOf(pair.first, pair.second)))
                                            .then(
                                                if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
                                                else Modifier
                                            )
                                    )
                                }
                            }
                        }
                    }

                    OutlinedTextField(
                        value = displayName,
                        onValueChange = { displayName = it.take(50) },
                        label = { Text("Display name") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("profile_name_input")
                    )

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        OutlinedTextField(
                            value = handle,
                            onValueChange = {
                                handle = it.lowercase()
                                    .filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }
                                    .take(24)
                            },
                            label = { Text("Chato @id") },
                            leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                            supportingText = { Text("3–24 chars: lowercase letters, numbers, underscores") },
                            singleLine = true,
                            modifier = Modifier
                                .weight(1f)
                                .testTag("profile_handle_input")
                        )
                        IconButton(
                            onClick = {
                                if (handle.isNotBlank()) {
                                    clipboard.setText(AnnotatedString("@$handle"))
                                    onNotify("Copied @$handle")
                                }
                            },
                            modifier = Modifier.testTag("copy_handle_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy @id")
                        }
                    }

                    OutlinedTextField(
                        value = statusText,
                        onValueChange = { statusText = it.take(80) },
                        label = { Text("Status vibe") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = bio,
                        onValueChange = { bio = it.take(160) },
                        label = { Text("Bio") },
                        minLines = 2,
                        maxLines = 3,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = {
                            onSaveProfile(
                                handle,
                                displayName,
                                bio,
                                statusText,
                                avatarEmoji,
                                avatarImageBase64,
                                accentIndex,
                                notificationsEnabled
                            )
                            subPage = ProfileSubPage.MAIN
                        },
                        enabled = !isBusy && displayName.isNotBlank() && handle.length >= 3,
                        shape = RoundedCornerShape(18.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("save_profile_button")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Save Profile")
                    }
                }

                ProfileSubPage.THEME -> {
                    SubPageHeader(
                        title = "Theme & Styles",
                        onBack = { subPage = ProfileSubPage.MAIN }
                    )

                    // Live Theme & Bubble Preview Card
                    NeonGlassCard(
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "Live Style Preview",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = MaterialTheme.colorScheme.primaryContainer
                                ) {
                                    Text(
                                        text = "${appearance.surfaceStyle.label} · ${appearance.bubbleStyle.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            val isGlassBubble = appearance.bubbleStyle == ChatBubbleStyle.GLASS_OUTLINE
                            val inShape = when (appearance.bubbleStyle) {
                                ChatBubbleStyle.SOFT_PILL -> RoundedCornerShape(22.dp)
                                ChatBubbleStyle.CRISP_MODERN -> RoundedCornerShape(10.dp, 10.dp, 10.dp, 4.dp)
                                else -> RoundedCornerShape(18.dp, 18.dp, 18.dp, 6.dp)
                            }
                            val outShape = when (appearance.bubbleStyle) {
                                ChatBubbleStyle.SOFT_PILL -> RoundedCornerShape(22.dp)
                                ChatBubbleStyle.CRISP_MODERN -> RoundedCornerShape(10.dp, 10.dp, 4.dp, 10.dp)
                                else -> RoundedCornerShape(18.dp, 18.dp, 6.dp, 18.dp)
                            }
                            val outBg = if (isGlassBubble) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.85f)
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                            val outFg = if (isGlassBubble) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onPrimary
                            }
                            val tickColor = adaptiveReadTickColor(outBg, outFg, isGlassBubble)

                            Surface(
                                shape = RoundedCornerShape(18.dp),
                                color = MaterialTheme.colorScheme.background.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterStart) {
                                        Surface(
                                            shape = inShape,
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = if (isGlassBubble) 0.78f else 0.96f),
                                            border = if (isGlassBubble) {
                                                BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f))
                                            } else null
                                        ) {
                                            Text(
                                                text = "Hey! Love the new Chato look 🔥",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                            )
                                        }
                                    }
                                    Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.CenterEnd) {
                                        Surface(
                                            shape = outShape,
                                            color = outBg,
                                            border = if (isGlassBubble) {
                                                BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.75f))
                                            } else null
                                        ) {
                                            Row(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                                verticalAlignment = Alignment.Bottom,
                                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                                            ) {
                                                Text(
                                                    text = "Clean & super readable ✨",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = outFg
                                                )
                                                Text(
                                                    text = "✓✓",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    fontWeight = FontWeight.Bold,
                                                    color = tickColor
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Display Mode + Dynamic Material You
                    NeonGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Display Mode", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ModeChoiceCard(
                                    icon = Icons.Filled.LightMode,
                                    label = "White Mode",
                                    selected = !darkThemeEnabled,
                                    previewBg = Color(0xFFFFFFFF),
                                    previewInk = Color(0xFF111118),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_white_mode_button"),
                                    onClick = { onUpdateTheme(false, activeColorIndex.toLong()) }
                                )
                                ModeChoiceCard(
                                    icon = Icons.Filled.DarkMode,
                                    label = "Black Mode",
                                    selected = darkThemeEnabled,
                                    previewBg = Color(0xFF07070D),
                                    previewInk = Color(0xFFF5F3FF),
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("theme_black_mode_button"),
                                    onClick = { onUpdateTheme(true, activeColorIndex.toLong()) }
                                )
                            }

                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                                HorizontalDivider(
                                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
                                )
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.weight(1f)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.AutoAwesome,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary
                                        )
                                        Column {
                                            Text(
                                                text = "Dynamic Material You",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = "Match colors with your device wallpaper",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                    Switch(
                                        checked = appearance.dynamicColor,
                                        onCheckedChange = { onUpdateDynamicColor(it) },
                                        modifier = Modifier.testTag("theme_dynamic_color_switch")
                                    )
                                }
                            }
                        }
                    }

                    // UI Surface Styles
                    NeonGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.Layers, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                                Text("UI Surface Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                ChatgramSurfaceStyle.entries.chunked(2).forEach { pair ->
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        pair.forEach { style ->
                                            val selected = appearance.surfaceStyle == style
                                            Surface(
                                                onClick = { onUpdateSurfaceStyle(style) },
                                                shape = RoundedCornerShape(16.dp),
                                                color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                                else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                                border = BorderStroke(
                                                    width = if (selected) 1.75.dp else 1.dp,
                                                    color = if (selected) MaterialTheme.colorScheme.primary
                                                    else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                                ),
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .testTag("surface_style_${style.index}")
                                            ) {
                                                Column(
                                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                                ) {
                                                    Row(
                                                        modifier = Modifier.fillMaxWidth(),
                                                        horizontalArrangement = Arrangement.SpaceBetween,
                                                        verticalAlignment = Alignment.CenterVertically
                                                    ) {
                                                        Text(
                                                            text = style.label,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = if (selected) FontWeight.Bold else FontWeight.SemiBold,
                                                            color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer
                                                            else MaterialTheme.colorScheme.onSurface
                                                        )
                                                        if (selected) {
                                                            Icon(
                                                                imageVector = Icons.Filled.CheckCircle,
                                                                contentDescription = "Selected",
                                                                tint = MaterialTheme.colorScheme.primary,
                                                                modifier = Modifier.size(16.dp)
                                                            )
                                                        }
                                                    }
                                                    Text(
                                                        text = style.subtitle,
                                                        style = MaterialTheme.typography.labelSmall,
                                                        color = if (selected) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f)
                                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                                    )
                                                }
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // Chat Bubble Styles
                    NeonGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Icon(Icons.Filled.ChatBubble, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Text("Chat Bubble Style", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                ChatBubbleStyle.entries.forEach { bStyle ->
                                    val selected = appearance.bubbleStyle == bStyle
                                    val chipPreviewShape = when (bStyle) {
                                        ChatBubbleStyle.CLASSIC_TAIL -> RoundedCornerShape(10.dp, 10.dp, 3.dp, 10.dp)
                                        ChatBubbleStyle.SOFT_PILL -> RoundedCornerShape(50)
                                        ChatBubbleStyle.CRISP_MODERN -> RoundedCornerShape(6.dp, 6.dp, 2.dp, 6.dp)
                                        ChatBubbleStyle.GLASS_OUTLINE -> RoundedCornerShape(10.dp, 10.dp, 3.dp, 10.dp)
                                    }
                                    Surface(
                                        onClick = { onUpdateBubbleStyle(bStyle) },
                                        shape = RoundedCornerShape(14.dp),
                                        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f)
                                        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
                                        border = BorderStroke(
                                            width = if (selected) 1.75.dp else 1.dp,
                                            color = if (selected) MaterialTheme.colorScheme.primary
                                            else MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
                                        ),
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("bubble_style_${bStyle.index}")
                                    ) {
                                        Column(
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 10.dp),
                                            horizontalAlignment = Alignment.CenterHorizontally,
                                            verticalArrangement = Arrangement.spacedBy(6.dp)
                                        ) {
                                            Surface(
                                                shape = chipPreviewShape,
                                                color = if (bStyle == ChatBubbleStyle.GLASS_OUTLINE) {
                                                    MaterialTheme.colorScheme.primary.copy(alpha = 0.2f)
                                                } else {
                                                    MaterialTheme.colorScheme.primary
                                                },
                                                border = if (bStyle == ChatBubbleStyle.GLASS_OUTLINE) {
                                                    BorderStroke(1.2.dp, MaterialTheme.colorScheme.primary)
                                                } else null,
                                                modifier = Modifier
                                                    .width(34.dp)
                                                    .height(18.dp)
                                            ) {}
                                            Text(
                                                text = bStyle.label,
                                                style = MaterialTheme.typography.labelSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                                maxLines = 1
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    // 10 Chato Color Themes
                    NeonGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Text("Chato Color Theme", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            ChatgramThemePreset.entries.forEach { preset ->
                                val selected = !appearance.dynamicColor && activeColorIndex == preset.index
                                val primarySwatch = if (darkThemeEnabled) preset.swatchDark else preset.swatchLight
                                val accentSwatch = if (darkThemeEnabled) preset.accentDark else preset.accentLight
                                Surface(
                                    onClick = {
                                        if (appearance.dynamicColor) {
                                            onUpdateDynamicColor(false)
                                        }
                                        onUpdateTheme(darkThemeEnabled, preset.index.toLong())
                                    },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                                    border = if (selected) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("theme_preset_${preset.index}")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .size(32.dp)
                                                    .clip(CircleShape)
                                                    .background(Brush.linearGradient(listOf(primarySwatch, accentSwatch)))
                                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                            )
                                            Text(
                                                text = preset.label,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                                            )
                                        }
                                        if (selected) {
                                            Icon(
                                                imageVector = Icons.Filled.CheckCircle,
                                                contentDescription = "Selected",
                                                tint = MaterialTheme.colorScheme.primary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                ProfileSubPage.PRIVACY -> {
                    SubPageHeader(
                        title = "Privacy & Security",
                        onBack = { subPage = ProfileSubPage.MAIN }
                    )

                    NeonGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        highlightBorder = isPrivateAccount,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = if (isPrivateAccount) Icons.Filled.Lock else Icons.Filled.Public,
                                        contentDescription = null,
                                        tint = if (isPrivateAccount) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Account Privacy",
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Surface(
                                    shape = RoundedCornerShape(50),
                                    color = (if (isPrivateAccount) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary).copy(alpha = 0.16f)
                                ) {
                                    Text(
                                        text = if (isPrivateAccount) "Private" else "Public",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = if (isPrivateAccount) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Text(
                                text = if (isPrivateAccount) {
                                    "New people who message you wait in Message Requests until you check who they are and tap Accept."
                                } else {
                                    "Anyone searching your @id can message you directly right away."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )

                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Surface(
                                    onClick = { if (isPrivateAccount && !isBusy) onSetAccountPrivacy(false) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (!isPrivateAccount) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = if (!isPrivateAccount) BorderStroke(1.5.dp, MaterialTheme.colorScheme.primary) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("privacy_public_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Public",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (!isPrivateAccount) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }

                                Surface(
                                    onClick = { if (!isPrivateAccount && !isBusy) onSetAccountPrivacy(true) },
                                    shape = RoundedCornerShape(16.dp),
                                    color = if (isPrivateAccount) MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.65f)
                                    else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                                    border = if (isPrivateAccount) BorderStroke(1.5.dp, MaterialTheme.colorScheme.secondary) else null,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("privacy_private_button")
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.Center
                                    ) {
                                        Icon(Icons.Filled.Lock, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = "Private",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = if (isPrivateAccount) FontWeight.Bold else FontWeight.Medium
                                        )
                                    }
                                }
                            }
                        }
                    }

                    NeonGlassCard(
                        shape = RoundedCornerShape(18.dp),
                        highlightBorder = notificationsEnabled && !osNotificationsEnabled,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text("Push & Message Alerts", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        "Notify when new messages or calls arrive",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = notificationsEnabled,
                                    onCheckedChange = { enabled ->
                                        notificationsEnabled = enabled
                                        if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                            !ChatgramNotificationHelper.canPostNotifications(context)
                                        ) {
                                            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                        }
                                        onSaveProfile(
                                            handle,
                                            displayName,
                                            bio,
                                            statusText,
                                            avatarEmoji,
                                            avatarImageBase64,
                                            accentIndex,
                                            enabled
                                        )
                                    }
                                )
                            }
                            if (notificationsEnabled && !osNotificationsEnabled) {
                                Text(
                                    text = "Device notification permission is blocked. Enable notifications in system settings to receive alerts.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.error
                                )
                                OutlinedButton(
                                    onClick = { ChatgramNotificationHelper.openNotificationSettings(context) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                        .testTag("profile_open_notif_settings_button")
                                ) {
                                    Text("Open Notification Settings")
                                }
                            }
                        }
                    }

                    NeonGlassCard(
                        shape = RoundedCornerShape(22.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("App Lock & Biometrics", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Enable App Lock", style = MaterialTheme.typography.titleSmall)
                                Switch(checked = appLockEnabled, onCheckedChange = { appLockEnabled = it })
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Icon(Icons.Filled.Fingerprint, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Fingerprint / Face Unlock", style = MaterialTheme.typography.titleSmall)
                                    }
                                    Text(
                                        text = if (biometricAvailable) "Unlock app and locked chats with biometrics"
                                        else "Set a screen lock / fingerprint on device to enable",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Switch(
                                    checked = biometricEnabled,
                                    onCheckedChange = { biometricEnabled = it },
                                    enabled = biometricAvailable
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Lock on Background", style = MaterialTheme.typography.titleSmall)
                                Switch(checked = lockOnBg, onCheckedChange = { lockOnBg = it })
                            }
                            OutlinedTextField(
                                value = pinInput,
                                onValueChange = { ch -> pinInput = ch.filter { it.isDigit() }.take(8) },
                                label = {
                                    Text(
                                        if (userAccount?.appLockPinHash.isNullOrBlank()) "4–8 Digit PIN"
                                        else "New PIN (optional)"
                                    )
                                },
                                leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth()
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.fillMaxWidth()) {
                                Button(
                                    onClick = {
                                        onSaveAppLock(appLockEnabled, pinInput.ifBlank { null }, lockOnBg, biometricEnabled)
                                        pinInput = ""
                                    },
                                    enabled = !isBusy && (!appLockEnabled || biometricEnabled || pinInput.length >= 4 || !userAccount?.appLockPinHash.isNullOrBlank()),
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Text("Save Lock")
                                }
                                OutlinedButton(
                                    onClick = onLockNow,
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Lock Now")
                                }
                            }
                        }
                    }

                    if (blockedIds.isNotEmpty()) {
                        NeonGlassCard(
                            shape = RoundedCornerShape(22.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(16.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(Icons.Filled.Block, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text("Blocked Contacts (${blockedIds.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                }
                                blockedIds.forEach { blockedUid ->
                                    val matchingRoom = chats.firstOrNull { blockedUid in it.participantIds }
                                    val blockedProfile = peerProfiles[blockedUid]
                                    val blockedLabel = blockedProfile?.displayName?.ifBlank { null }
                                        ?: matchingRoom?.participantNames?.get(blockedUid)
                                        ?: blockedProfile?.handle?.ifBlank { null }?.let { "@$it" }
                                        ?: matchingRoom?.participantHandles?.get(blockedUid)?.let { "@$it" }
                                        ?: "User ${blockedUid.take(8)}"
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(blockedLabel, style = MaterialTheme.typography.bodyMedium)
                                        OutlinedButton(
                                            onClick = { onUnblockUser(blockedUid) },
                                            modifier = Modifier.height(48.dp)
                                        ) {
                                            Text("Unblock")
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}

@Composable
private fun SubPageHeader(
    title: String,
    onBack: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        IconButton(
            onClick = onBack,
            modifier = Modifier.testTag("profile_subpage_back")
        ) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(
            text = title,
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Bold
        )
    }
}

@Composable
private fun ProfileGroupedRow(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
            modifier = Modifier.size(40.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Icon(
            imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ModeChoiceCard(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    previewBg: Color,
    previewInk: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(18.dp),
        color = if (selected) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.7f)
        else MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        border = BorderStroke(
            width = if (selected) 2.dp else 1.dp,
            color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant
        ),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Surface(
                shape = CircleShape,
                color = previewBg,
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
                modifier = Modifier.size(40.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(icon, contentDescription = label, tint = previewInk, modifier = Modifier.size(20.dp))
                }
            }
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
            )
        }
    }
}
