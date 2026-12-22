package com.example.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageManager
import android.media.AudioManager
import android.view.WindowManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Cameraswitch
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VideocamOff
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.app.ActivityCompat
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.CallSession
import com.example.data.IceCandidateRecord
import com.example.media.ChatgramMediaHelper
import com.example.media.WebRtcCallManager
import kotlinx.coroutines.delay
import org.webrtc.SurfaceViewRenderer

private tailrec fun Context.findActivity(): Activity? = when (this) {
    is Activity -> this
    is ContextWrapper -> baseContext.findActivity()
    else -> null
}

@Composable
fun CallOverlayScreen(
    callSession: CallSession,
    currentUserId: String,
    iceCandidates: List<IceCandidateRecord>,
    onAnswerCall: (CallSession) -> Unit,
    onSaveOffer: (String, String) -> Unit,
    onSaveAnswer: (String, String) -> Unit,
    onSendIceCandidate: (String, List<String>, String, Int, String) -> Unit,
    onEndCall: (CallSession, Long, Boolean) -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val activity = remember(context) { context.findActivity() }
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    val isCaller = callSession.callerId == currentUserId
    val isIncomingRinging = callSession.status == "ringing" && callSession.calleeId == currentUserId
    val isActive = callSession.status == "active"
    val isVideo = callSession.callType == "video"
    val peerName = if (isCaller) callSession.calleeName else callSession.callerName

    var micMuted by remember(callSession.id) { mutableStateOf(false) }
    var cameraOff by remember(callSession.id) { mutableStateOf(false) }
    var speakerOn by remember(callSession.id) { mutableStateOf(isVideo) }
    var elapsedSec by remember(callSession.id) { mutableLongStateOf(0L) }
    var hasAudioPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        )
    }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    // Keep screen ON during the entire active/ringing call so display never sleeps during video or voice calls
    DisposableEffect(view, activity) {
        val prevKeep = view.keepScreenOn
        view.keepScreenOn = true
        activity?.window?.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        onDispose {
            view.keepScreenOn = prevKeep
            activity?.window?.clearFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        }
    }

    var cameraPermissionPermanentlyDenied by remember { mutableStateOf(false) }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasAudioPermission = results[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        if (isVideo && !hasCameraPermission && activity != null) {
            cameraPermissionPermanentlyDenied =
                !ActivityCompat.shouldShowRequestPermissionRationale(activity, Manifest.permission.CAMERA)
        } else if (hasCameraPermission) {
            cameraPermissionPermanentlyDenied = false
        }
    }

    LaunchedEffect(callSession.id, isVideo) {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (isVideo) add(Manifest.permission.CAMERA)
        }
        permissionLauncher.launch(perms.toTypedArray())
    }

    val webRtcManager = remember(callSession.id, hasAudioPermission, hasCameraPermission) {
        if (!hasAudioPermission) null
        else WebRtcCallManager(
            context = context,
            isVideo = isVideo && hasCameraPermission,
            onLocalOffer = { sdp -> onSaveOffer(callSession.id, sdp) },
            onLocalAnswer = { sdp -> onSaveAnswer(callSession.id, sdp) },
            onIceCandidateGenerated = { mid, mLine, candidate ->
                onSendIceCandidate(callSession.id, callSession.participantIds, mid, mLine, candidate)
            }
        )
    }

    DisposableEffect(webRtcManager) {
        onDispose { webRtcManager?.release() }
    }

    val rtcState by (webRtcManager?.connectionState?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf("Connecting") })
    val hasRemoteVideo by (webRtcManager?.hasRemoteVideo?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })
    val videoQualityLabel by (webRtcManager?.videoQualityLabel?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(if (isVideo) "HD" else "") })

    var sentOffer by remember(callSession.id) { mutableStateOf(false) }
    var appliedOffer by remember(callSession.id) { mutableStateOf(false) }
    var appliedAnswer by remember(callSession.id) { mutableStateOf(false) }
    val appliedIceIds = remember(callSession.id) { mutableSetOf<String>() }

    LaunchedEffect(webRtcManager, isCaller, callSession.offerSdp) {
        val mgr = webRtcManager ?: return@LaunchedEffect
        if (isCaller && callSession.offerSdp.isBlank() && !sentOffer) {
            sentOffer = true
            mgr.createAndSendOffer()
        }
    }

    LaunchedEffect(webRtcManager, isCaller, isActive, callSession.offerSdp) {
        val mgr = webRtcManager ?: return@LaunchedEffect
        if (!isCaller && isActive && callSession.offerSdp.isNotBlank() && !appliedOffer) {
            appliedOffer = true
            mgr.setRemoteOfferAndCreateAnswer(callSession.offerSdp)
        }
    }

    LaunchedEffect(webRtcManager, isCaller, callSession.answerSdp) {
        val mgr = webRtcManager ?: return@LaunchedEffect
        if (isCaller && callSession.answerSdp.isNotBlank() && !appliedAnswer) {
            appliedAnswer = true
            mgr.setRemoteAnswer(callSession.answerSdp)
        }
    }

    LaunchedEffect(webRtcManager, iceCandidates.size) {
        val mgr = webRtcManager ?: return@LaunchedEffect
        iceCandidates.forEach { rec ->
            if (rec.id !in appliedIceIds && rec.candidate.isNotBlank()) {
                appliedIceIds.add(rec.id)
                mgr.addRemoteIceCandidate(rec.sdpMid, rec.sdpMLineIndex.toInt(), rec.candidate)
            }
        }
    }

    LaunchedEffect(isActive) {
        if (isActive) {
            while (true) {
                delay(1000L)
                elapsedSec += 1L
            }
        }
    }

    DisposableEffect(callSession.id) {
        val prevMode = audioManager.mode
        @Suppress("DEPRECATION")
        val prevSpeaker = audioManager.isSpeakerphoneOn
        val prevMute = audioManager.isMicrophoneMute
        audioManager.mode = AudioManager.MODE_IN_COMMUNICATION
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = isVideo
        onDispose {
            audioManager.isMicrophoneMute = prevMute
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = prevSpeaker
            audioManager.mode = prevMode
        }
    }

    val statusLabel = when {
        isIncomingRinging -> if (isVideo) "Incoming Video Call" else "Incoming Voice Call"
        callSession.status == "ringing" -> "Ringing…"
        isActive -> "%02d:%02d · %s".format(elapsedSec / 60L, elapsedSec % 60L, rtcState)
        else -> callSession.status.replaceFirstChar { it.uppercase() }
    }

    val showFullscreenVideo = isVideo && isActive && hasCameraPermission && webRtcManager != null

    if (showFullscreenVideo) {
        // Full-Screen Edge-to-Edge Video Call Layout
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
        ) {
            // Remote video fills the entire screen
            AndroidView(
                factory = { ctx ->
                    SurfaceViewRenderer(ctx).also { renderer ->
                        webRtcManager.attachRemoteRenderer(renderer)
                    }
                },
                modifier = Modifier.fillMaxSize()
            )

            if (!hasRemoteVideo) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF140929), Color(0xFF07070F), Color(0xFF1E0B38))
                            )
                        ),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(color = Color.White, strokeWidth = 3.dp)
                        Text(
                            text = "Connecting video with $peerName…",
                            style = MaterialTheme.typography.titleMedium,
                            color = Color(0xFFD8CCFF)
                        )
                    }
                }
            }

            // Top floating scrim with peer name + timer + camera switch
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Black.copy(alpha = 0.72f), Color.Transparent)
                        )
                    )
                    .statusBarsPadding()
                    .padding(horizontal = 20.dp, vertical = 14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = peerName,
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                color = Color.White
                            )
                            if (videoQualityLabel.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(6.dp),
                                    color = if (videoQualityLabel == "HD") {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.85f)
                                    } else {
                                        Color.White.copy(alpha = 0.22f)
                                    }
                                ) {
                                    Text(
                                        text = videoQualityLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = Color.White,
                                        modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }
                        Text(
                            text = statusLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            color = Color(0xFFD8CCFF)
                        )
                    }
                    Surface(
                        shape = CircleShape,
                        color = Color.White.copy(alpha = 0.18f)
                    ) {
                        IconButton(onClick = { webRtcManager.switchCamera() }) {
                            Icon(
                                imageVector = Icons.Filled.Cameraswitch,
                                contentDescription = "Switch camera",
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            // Floating PiP local camera preview
            if (!cameraOff) {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = Color.Black,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(top = 76.dp, end = 16.dp)
                        .size(width = 108.dp, height = 154.dp)
                        .border(1.5.dp, Color.White.copy(alpha = 0.55f), RoundedCornerShape(18.dp))
                ) {
                    AndroidView(
                        factory = { ctx ->
                            SurfaceViewRenderer(ctx).also { renderer ->
                                webRtcManager.attachLocalRenderer(renderer)
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }

            // Bottom floating scrim with call controls
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            listOf(Color.Transparent, Color.Black.copy(alpha = 0.84f))
                        )
                    )
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 24.dp)
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
                    CallControlChip(
                        icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                        label = if (micMuted) "Unmute" else "Mute",
                        active = micMuted,
                        onClick = {
                            micMuted = !micMuted
                            audioManager.isMicrophoneMute = micMuted
                            webRtcManager.setAudioMuted(micMuted)
                        }
                    )
                    CallControlChip(
                        icon = if (cameraOff) Icons.Filled.VideocamOff else Icons.Filled.Videocam,
                        label = if (cameraOff) "Cam Off" else "Camera",
                        active = cameraOff,
                        onClick = {
                            cameraOff = !cameraOff
                            webRtcManager.setVideoEnabled(!cameraOff)
                        }
                    )
                    CallControlChip(
                        icon = Icons.Filled.VolumeUp,
                        label = "Speaker",
                        active = speakerOn,
                        onClick = {
                            speakerOn = !speakerOn
                            @Suppress("DEPRECATION")
                            audioManager.isSpeakerphoneOn = speakerOn
                        }
                    )
                }

                Surface(
                    onClick = { onEndCall(callSession, elapsedSec, false) },
                    shape = CircleShape,
                    color = Color(0xFFDC2626),
                    modifier = Modifier.size(72.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            Icons.Filled.CallEnd,
                            contentDescription = "End Call",
                            tint = Color.White,
                            modifier = Modifier.size(32.dp)
                        )
                    }
                }
            }
        }
    } else {
        // Voice call / Ringing screen
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        listOf(Color(0xFF140929), Color(0xFF07070F), Color(0xFF1E0B38))
                    )
                )
                .safeDrawingPadding()
                .padding(24.dp)
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(top = 24.dp)
                ) {
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        modifier = Modifier.size(92.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = if (isVideo) Icons.Filled.Videocam else Icons.Filled.Call,
                                contentDescription = null,
                                tint = Color.White,
                                modifier = Modifier.size(42.dp)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.height(16.dp))
                    Text(
                        text = peerName,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = Color.White
                    )
                    Spacer(modifier = Modifier.height(6.dp))
                    Text(
                        text = statusLabel,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color(0xFFD8CCFF)
                    )
                }

                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(20.dp),
                    modifier = Modifier.padding(bottom = 16.dp)
                ) {
                    if (isVideo && (!hasCameraPermission || !hasAudioPermission)) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = Color.White.copy(alpha = 0.14f),
                            modifier = Modifier.padding(horizontal = 12.dp)
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                Text(
                                    text = if (!hasCameraPermission) {
                                        "Camera permission is required for video calls"
                                    } else {
                                        "Microphone permission is required for calls"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color.White
                                )
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Button(
                                        onClick = {
                                            if (cameraPermissionPermanentlyDenied) {
                                                ChatgramMediaHelper.openAppSettings(context)
                                            } else {
                                                permissionLauncher.launch(
                                                    arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO)
                                                )
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = MaterialTheme.colorScheme.primary
                                        )
                                    ) {
                                        Text(if (cameraPermissionPermanentlyDenied) "Open Settings" else "Enable Camera")
                                    }
                                }
                            }
                        }
                    }

                    if (!isIncomingRinging) {
                        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                            CallControlChip(
                                icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                                label = if (micMuted) "Unmute" else "Mute",
                                active = micMuted,
                                onClick = {
                                    micMuted = !micMuted
                                    audioManager.isMicrophoneMute = micMuted
                                    webRtcManager?.setAudioMuted(micMuted)
                                }
                            )
                            CallControlChip(
                                icon = Icons.Filled.VolumeUp,
                                label = "Speaker",
                                active = speakerOn,
                                onClick = {
                                    speakerOn = !speakerOn
                                    @Suppress("DEPRECATION")
                                    audioManager.isSpeakerphoneOn = speakerOn
                                }
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(32.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isIncomingRinging) {
                            Surface(
                                onClick = { onEndCall(callSession, 0L, true) },
                                shape = CircleShape,
                                color = Color(0xFFDC2626),
                                modifier = Modifier.size(68.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = "Decline", tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                            }
                            Surface(
                                onClick = { onAnswerCall(callSession) },
                                shape = CircleShape,
                                color = Color(0xFF16A34A),
                                modifier = Modifier.size(68.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.Call, contentDescription = "Accept", tint = Color.White, modifier = Modifier.size(30.dp))
                                }
                            }
                        } else {
                            Surface(
                                onClick = { onEndCall(callSession, elapsedSec, false) },
                                shape = CircleShape,
                                color = Color(0xFFDC2626),
                                modifier = Modifier.size(72.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(Icons.Filled.CallEnd, contentDescription = "End Call", tint = Color.White, modifier = Modifier.size(32.dp))
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CallControlChip(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    active: Boolean,
    onClick: () -> Unit
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Surface(
            onClick = onClick,
            shape = CircleShape,
            color = if (active) Color.White else Color.White.copy(alpha = 0.16f),
            modifier = Modifier.size(56.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (active) Color(0xFF140929) else Color.White,
                    modifier = Modifier.size(24.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(6.dp))
        Text(text = label, style = MaterialTheme.typography.labelSmall, color = Color(0xFFE5DEFF))
    }
}
