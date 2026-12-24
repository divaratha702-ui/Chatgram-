package com.example.ui

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DarkMode
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AccessRequest
import com.example.data.BroadcastAnnouncement
import com.example.data.UiState
import com.example.data.UserAccount
import com.example.media.ChatgramBiometricHelper
import com.example.ui.theme.ChatgramThemePreset

@Composable
fun AdminConsoleScreen(
    userAccount: UserAccount?,
    requestsState: UiState<List<AccessRequest>>,
    announcementsState: UiState<List<BroadcastAnnouncement>>,
    isBusy: Boolean,
    onReviewRequest: (String, Boolean) -> Unit,
    onDeleteRequest: (String) -> Unit,
    onPublishAnnouncement: (String, String, Boolean) -> Unit,
    onDeleteAnnouncement: (String) -> Unit,
    onSaveAppLock: (Boolean, String?, Boolean, Boolean) -> Unit,
    onLockNow: () -> Unit,
    onToggleDarkTheme: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val biometricAvailable = remember(context) { ChatgramBiometricHelper.isAvailable(context) }

    var statusFilter by remember { mutableStateOf("pending") }
    var userSearchQuery by remember { mutableStateOf("") }
    var requestPendingDelete by remember { mutableStateOf<AccessRequest?>(null) }

    var appLockEnabled by remember(userAccount?.appLockEnabled) {
        mutableStateOf(userAccount?.appLockEnabled ?: false)
    }
    var lockOnBg by remember(userAccount?.lockOnBackground) {
        mutableStateOf(userAccount?.lockOnBackground ?: true)
    }
    var biometricEnabled by remember(userAccount?.biometricEnabled) {
        mutableStateOf(userAccount?.biometricEnabled ?: false)
    }
    var newPin by remember { mutableStateOf("") }

    var announceTitle by remember { mutableStateOf("") }
    var announceBody by remember { mutableStateOf("") }
    var announceUrgent by remember { mutableStateOf(false) }

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        ChatgramAuroraBackdrop()

        LazyColumn(
            modifier = Modifier
                .widthIn(max = 720.dp)
                .fillMaxSize()
                .statusBarsPadding(),
            contentPadding = PaddingValues(horizontal = 20.dp, vertical = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.size(30.dp)
                    )
                    Column {
                        Text("Admin Console", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            text = "User management, broadcasts & security",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Broadcast Announcements Card
            item {
                NeonGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Campaign, contentDescription = null, tint = MaterialTheme.colorScheme.secondary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Broadcast Announcement",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }
                        OutlinedTextField(
                            value = announceTitle,
                            onValueChange = { announceTitle = it.take(80) },
                            label = { Text("Announcement Title") },
                            placeholder = { Text("e.g. Server upgrade tonight") },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broadcast_title_input")
                        )
                        OutlinedTextField(
                            value = announceBody,
                            onValueChange = { announceBody = it.take(400) },
                            label = { Text("Message to all approved users") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("broadcast_body_input")
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Mark as Urgent", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Highlights banner in red for all users",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(checked = announceUrgent, onCheckedChange = { announceUrgent = it })
                        }
                        Button(
                            onClick = {
                                onPublishAnnouncement(announceTitle, announceBody, announceUrgent)
                                announceTitle = ""
                                announceBody = ""
                                announceUrgent = false
                            },
                            enabled = !isBusy && announceTitle.isNotBlank() && announceBody.isNotBlank(),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("send_broadcast_button")
                        ) {
                            Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Send Broadcast")
                        }

                        val activeAnnouncements = (announcementsState as? UiState.Success)?.data.orEmpty()
                        if (activeAnnouncements.isNotEmpty()) {
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Recent Broadcasts (${activeAnnouncements.size})",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                            activeAnnouncements.take(4).forEach { ann ->
                                Surface(
                                    shape = RoundedCornerShape(14.dp),
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = if (ann.priority == "urgent") "URGENT · ${ann.title}" else ann.title,
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.SemiBold
                                            )
                                            Text(
                                                text = ann.body,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                        IconButton(onClick = { onDeleteAnnouncement(ann.id) }) {
                                            Icon(
                                                imageVector = Icons.Filled.DeleteOutline,
                                                contentDescription = "Delete broadcast",
                                                tint = MaterialTheme.colorScheme.error
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // App Lock & Theme Controls inside Admin Console
            item {
                NeonGlassCard(
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(18.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Filled.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "App Lock & Biometrics",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Enable App Lock", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Require PIN or biometric to open Chato",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = appLockEnabled,
                                onCheckedChange = { appLockEnabled = it },
                                modifier = Modifier.testTag("admin_applock_switch")
                            )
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
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Auto-lock on Background", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Lock immediately when leaving app",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Switch(
                                checked = lockOnBg,
                                onCheckedChange = { lockOnBg = it }
                            )
                        }

                        OutlinedTextField(
                            value = newPin,
                            onValueChange = { ch -> newPin = ch.filter { it.isDigit() }.take(8) },
                            label = {
                                Text(
                                    if (userAccount?.appLockPinHash.isNullOrBlank()) "Set 4–8 Digit PIN"
                                    else "Change PIN (leave blank to keep current)"
                                )
                            },
                            leadingIcon = { Icon(Icons.Filled.Lock, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("admin_pin_input")
                        )

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = {
                                    onSaveAppLock(appLockEnabled, newPin.ifBlank { null }, lockOnBg, biometricEnabled)
                                    newPin = ""
                                },
                                enabled = !isBusy && (!appLockEnabled || biometricEnabled || newPin.length >= 4 || !userAccount?.appLockPinHash.isNullOrBlank()),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("save_applock_button")
                            ) {
                                Text("Save Lock")
                            }
                            OutlinedButton(
                                onClick = onLockNow,
                                modifier = Modifier
                                    .height(48.dp)
                                    .testTag("lock_now_button")
                            ) {
                                Text("Lock Now")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            val activePresetName = ChatgramThemePreset.fromIndex(
                                (userAccount?.themeColorIndex ?: 0L).toInt()
                            ).label
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Filled.DarkMode, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text("Black / Dark Mode", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = "Active theme: $activePresetName",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Switch(
                                checked = userAccount?.darkThemeEnabled ?: true,
                                onCheckedChange = onToggleDarkTheme
                            )
                        }
                    }
                }
            }

            // User Management Header + Search + Filters
            item {
                val allRequests = (requestsState as? UiState.Success)?.data.orEmpty()
                val pendingCount = allRequests.count { it.status == "pending" }
                val approvedCount = allRequests.count { it.status == "approved" }
                val rejectedCount = allRequests.count { it.status == "rejected" }

                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "User Management (${allRequests.size})",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = userSearchQuery,
                        onValueChange = { userSearchQuery = it },
                        placeholder = { Text("Search users by @id, name, or email") },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        trailingIcon = {
                            if (userSearchQuery.isNotEmpty()) {
                                IconButton(onClick = { userSearchQuery = "" }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search")
                                }
                            }
                        },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("admin_user_search_input")
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        listOf(
                            "pending" to "Pending ($pendingCount)",
                            "approved" to "Approved ($approvedCount)",
                            "rejected" to "Suspended ($rejectedCount)",
                            "all" to "All (${allRequests.size})"
                        ).forEach { (key, label) ->
                            FilterChip(
                                selected = statusFilter == key,
                                onClick = { statusFilter = key },
                                label = { Text(label) }
                            )
                        }
                    }
                }
            }

            when (requestsState) {
                is UiState.Loading -> {
                    item {
                        Box(modifier = Modifier.fillMaxWidth().padding(24.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator()
                        }
                    }
                }

                is UiState.Error -> {
                    item {
                        Text(
                            text = requestsState.message,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }

                is UiState.Success -> {
                    val filtered = requestsState.data.filter { req ->
                        val matchesStatus = statusFilter == "all" || req.status == statusFilter
                        val matchesSearch = userSearchQuery.isBlank() ||
                            req.displayName.contains(userSearchQuery, ignoreCase = true) ||
                            req.handle.contains(userSearchQuery, ignoreCase = true) ||
                            req.email.contains(userSearchQuery, ignoreCase = true)
                        matchesStatus && matchesSearch
                    }
                    if (filtered.isEmpty()) {
                        item {
                            NeonGlassCard(
                                shape = RoundedCornerShape(18.dp),
                                highlightBorder = false,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "No matching users in $statusFilter.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(20.dp)
                                )
                            }
                        }
                    } else {
                        items(filtered, key = { it.userId }) { req ->
                            AccessRequestCard(
                                req = req,
                                isSelf = req.userId == userAccount?.userId,
                                isBusy = isBusy,
                                onApprove = { onReviewRequest(req.userId, true) },
                                onReject = { onReviewRequest(req.userId, false) },
                                onDelete = { requestPendingDelete = req }
                            )
                        }
                    }
                }
            }
            item { Spacer(modifier = Modifier.height(60.dp)) }
        }
    }

    requestPendingDelete?.let { req ->
        AlertDialog(
            onDismissRequest = { requestPendingDelete = null },
            title = { Text("Remove User Record?") },
            text = { Text("Delete access record for @${req.handle} (${req.email})?") },
            confirmButton = {
                Button(
                    onClick = {
                        val uid = req.userId
                        requestPendingDelete = null
                        onDeleteRequest(uid)
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text("Remove")
                }
            },
            dismissButton = {
                TextButton(onClick = { requestPendingDelete = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}

@Composable
private fun AccessRequestCard(
    req: AccessRequest,
    isSelf: Boolean,
    isBusy: Boolean,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    NeonGlassCard(
        shape = RoundedCornerShape(20.dp),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = req.displayName.ifBlank { "Chato User" },
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "@${req.handle} · ${req.email}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                val (badgeBg, badgeFg) = when (req.status) {
                    "approved" -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
                    "rejected" -> MaterialTheme.colorScheme.errorContainer to MaterialTheme.colorScheme.onErrorContainer
                    else -> MaterialTheme.colorScheme.secondaryContainer to MaterialTheme.colorScheme.onSecondaryContainer
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = badgeBg
                ) {
                    Text(
                        text = if (req.status == "rejected") "SUSPENDED" else req.status.uppercase(),
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = badgeFg,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }

            if (req.note.isNotBlank()) {
                Text(
                    text = "Note: ${req.note}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (!isSelf) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Button(
                        onClick = onApprove,
                        enabled = !isBusy && req.status != "approved",
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("approve_${req.userId}")
                    ) {
                        Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (req.status == "rejected") "Re-approve" else "Approve")
                    }
                    OutlinedButton(
                        onClick = onReject,
                        enabled = !isBusy && req.status != "rejected",
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reject_${req.userId}")
                    ) {
                        Icon(Icons.Filled.Block, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(if (req.status == "approved") "Suspend" else "Reject")
                    }
                    IconButton(
                        onClick = onDelete,
                        enabled = !isBusy,
                        modifier = Modifier.testTag("delete_user_${req.userId}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = "Remove user record",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

