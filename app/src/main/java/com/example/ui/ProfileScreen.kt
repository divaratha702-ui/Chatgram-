package com.example.ui

import android.Manifest
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddPhotoAlternate
import androidx.compose.material.icons.filled.AlternateEmail
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.CredentialManager
import com.example.R
import com.example.auth.signOut
import com.example.data.ChatRoom
import com.example.data.PublicProfile
import com.example.data.UserAccount
import com.example.media.ChatgramBiometricHelper
import com.example.media.ChatgramMediaHelper
import com.example.media.ChatgramNotificationHelper
import com.example.ui.theme.AccentPalette
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ProfileScreen(
    userAccount: UserAccount?,
    publicProfile: PublicProfile?,
    chats: List<ChatRoom>,
    isBusy: Boolean,
    onSaveProfile: (String, String, String, String, String, String, Long, Boolean) -> Unit,
    onSaveAppLock: (Boolean, String?, Boolean, Boolean) -> Unit,
    onLockNow: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit,
    onUnblockUser: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val biometricAvailable = remember(context) { ChatgramBiometricHelper.isAvailable(context) }
    @Suppress("DEPRECATION")
    val clipboard = LocalClipboardManager.current

    var displayName by remember(userAccount?.displayName) {
        mutableStateOf(userAccount?.displayName ?: "")
    }
    var handle by remember(userAccount?.handle) {
        mutableStateOf(userAccount?.handle ?: "")
    }
    var bio by remember(publicProfile?.bio) {
        mutableStateOf(publicProfile?.bio ?: "Hey there! I'm on Chatgram.")
    }
    var statusText by remember(publicProfile?.statusText) {
        mutableStateOf(publicProfile?.statusText ?: "Online on Chatgram")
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
        if (granted) {
            ChatgramNotificationHelper.ensureChannels(context)
            onNotify("Push notifications enabled")
        } else {
            onNotify("Notification permission denied; in-app alerts remain active")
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

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxSize()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text(
                text = stringResource(R.string.tab_profile),
                style = MaterialTheme.typography.headlineMedium
            )

            // Hero card with Profile Photo
            Surface(
                shape = RoundedCornerShape(24.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        ChatgramAvatar(
                            emoji = avatarEmoji,
                            accentIndex = accentIndex,
                            size = 68.dp,
                            hasRing = true,
                            showOnlineDot = true,
                            imageBase64 = avatarImageBase64
                        )
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = displayName.ifBlank { "Chatgrammer" },
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = "@${handle.ifBlank { "loading" }}",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.primary
                            )
                            val email = userAccount?.email
                            if (!email.isNullOrBlank()) {
                                Text(
                                    text = email,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(
                            onClick = {
                                if (handle.isNotBlank()) {
                                    clipboard.setText(AnnotatedString("@$handle"))
                                    onNotify("Copied @$handle")
                                }
                            },
                            modifier = Modifier.testTag("copy_handle_button")
                        ) {
                            Icon(Icons.Filled.ContentCopy, contentDescription = "Copy handle")
                        }
                    }

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
                            Text(if (avatarImageBase64.isBlank()) "Set Profile Photo" else "Change Photo")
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

            // Emoji & Color Picker
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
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

                    Text("Profile Theme Color", style = MaterialTheme.typography.titleSmall)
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

            // Editable Fields
            OutlinedTextField(
                value = displayName,
                onValueChange = { displayName = it.take(50) },
                label = { Text("Display name") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_name_input")
            )

            OutlinedTextField(
                value = handle,
                onValueChange = { handle = it.lowercase().filter { ch -> ch in 'a'..'z' || ch in '0'..'9' || ch == '_' }.take(24) },
                label = { Text("Instagram-style @id") },
                leadingIcon = { Icon(Icons.Filled.AlternateEmail, contentDescription = null) },
                supportingText = { Text("3–24 chars: lowercase letters, numbers, underscores") },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("profile_handle_input")
            )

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

            Surface(
                shape = RoundedCornerShape(18.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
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
                            }
                        )
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Royal Obsidian Dark Mode", style = MaterialTheme.typography.titleSmall)
                        }
                        Switch(
                            checked = userAccount?.darkThemeEnabled ?: true,
                            onCheckedChange = onToggleDarkTheme
                        )
                    }
                }
            }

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

            // Blocked Contacts section
            if (blockedIds.isNotEmpty()) {
                Surface(
                    shape = RoundedCornerShape(22.dp),
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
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
                            val blockedLabel = matchingRoom?.participantNames?.get(blockedUid)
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

            // App Lock card for member convenience
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 1.dp,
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

            OutlinedButton(
                onClick = {
                    signOut(credentialManager = credentialManager, scope = scope)
                },
                shape = RoundedCornerShape(18.dp),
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

            Spacer(modifier = Modifier.height(24.dp))
        }
    }
}
