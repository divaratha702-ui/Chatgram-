package com.example.ui

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.graphics.SurfaceTexture
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraDevice
import android.hardware.camera2.CameraManager
import android.media.AudioManager
import android.view.Surface
import android.view.TextureView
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Call
import androidx.compose.material.icons.filled.CallEnd
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.MicOff
import androidx.compose.material.icons.filled.Videocam
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import com.example.data.CallSession
import kotlinx.coroutines.delay

@Composable
fun CallOverlayScreen(
    callSession: CallSession,
    currentUserId: String,
    onAnswerCall: (CallSession) -> Unit,
    onEndCall: (CallSession, Long, Boolean) -> Unit
) {
    val context = LocalContext.current
    val audioManager = remember(context) {
        context.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    }

    val isIncomingRinging = callSession.status == "ringing" && callSession.calleeId == currentUserId
    val isActive = callSession.status == "active"
    val isVideo = callSession.callType == "video"
    val peerName = if (callSession.callerId == currentUserId) callSession.calleeName else callSession.callerName

    var micMuted by remember(callSession.id) { mutableStateOf(false) }
    var speakerOn by remember(callSession.id) { mutableStateOf(isVideo) }
    var elapsedSec by remember(callSession.id) { mutableLongStateOf(0L) }
    var hasCameraPermission by remember {
        mutableStateOf(
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        )
    }

    val permissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        hasCameraPermission = results[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(callSession.id, isVideo) {
        val perms = buildList {
            add(Manifest.permission.RECORD_AUDIO)
            if (isVideo) add(Manifest.permission.CAMERA)
        }
        permissionLauncher.launch(perms.toTypedArray())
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
        @Suppress("DEPRECATION")
        val prevSpeaker = audioManager.isSpeakerphoneOn
        val prevMute = audioManager.isMicrophoneMute
        @Suppress("DEPRECATION")
        audioManager.isSpeakerphoneOn = isVideo
        onDispose {
            audioManager.isMicrophoneMute = prevMute
            @Suppress("DEPRECATION")
            audioManager.isSpeakerphoneOn = prevSpeaker
        }
    }

    val statusLabel = when {
        isIncomingRinging -> if (isVideo) "Incoming Video Call" else "Incoming Voice Call"
        callSession.status == "ringing" -> "Ringing…"
        isActive -> "%02d:%02d".format(elapsedSec / 60L, elapsedSec % 60L)
        else -> callSession.status.replaceFirstChar { it.uppercase() }
    }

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
                            modifier = Modifier.size(40.dp)
                        )
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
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

            if (isVideo && isActive && hasCameraPermission) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = Color.Black,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(260.dp)
                        .border(2.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.6f), RoundedCornerShape(24.dp))
                        .clip(RoundedCornerShape(24.dp))
                ) {
                    LocalCameraPreviewBox()
                }
            }

            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(20.dp),
                modifier = Modifier.padding(bottom = 20.dp)
            ) {
                if (!isIncomingRinging) {
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        CallControlChip(
                            icon = if (micMuted) Icons.Filled.MicOff else Icons.Filled.Mic,
                            label = if (micMuted) "Unmute" else "Mute",
                            active = micMuted,
                            onClick = {
                                micMuted = !micMuted
                                audioManager.isMicrophoneMute = micMuted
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

@SuppressLint("MissingPermission")
@Composable
private fun LocalCameraPreviewBox() {
    val context = LocalContext.current
    var cameraDevice by remember { mutableStateOf<CameraDevice?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            try {
                cameraDevice?.close()
            } catch (_: Exception) {
            }
        }
    }

    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                surfaceTextureListener = object : TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surfaceTexture: SurfaceTexture, width: Int, height: Int) {
                        try {
                            val manager = context.getSystemService(Context.CAMERA_SERVICE) as CameraManager
                            val frontId = manager.cameraIdList.firstOrNull { id ->
                                manager.getCameraCharacteristics(id)
                                    .get(CameraCharacteristics.LENS_FACING) == CameraCharacteristics.LENS_FACING_FRONT
                            } ?: manager.cameraIdList.firstOrNull() ?: return

                            if (ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) != PackageManager.PERMISSION_GRANTED) {
                                return
                            }
                            manager.openCamera(frontId, object : CameraDevice.StateCallback() {
                                override fun onOpened(camera: CameraDevice) {
                                    cameraDevice = camera
                                    val surface = Surface(surfaceTexture)
                                    val request = camera.createCaptureRequest(CameraDevice.TEMPLATE_PREVIEW).apply {
                                        addTarget(surface)
                                    }
                                    @Suppress("DEPRECATION")
                                    camera.createCaptureSession(
                                        listOf(surface),
                                        object : CameraCaptureSession.StateCallback() {
                                            override fun onConfigured(session: CameraCaptureSession) {
                                                try {
                                                    session.setRepeatingRequest(request.build(), null, null)
                                                } catch (_: Exception) {
                                                }
                                            }
                                            override fun onConfigureFailed(session: CameraCaptureSession) {}
                                        },
                                        null
                                    )
                                }
                                override fun onDisconnected(camera: CameraDevice) { camera.close() }
                                override fun onError(camera: CameraDevice, error: Int) { camera.close() }
                            }, null)
                        } catch (_: Exception) {
                        }
                    }
                    override fun onSurfaceTextureSizeChanged(st: SurfaceTexture, w: Int, h: Int) {}
                    override fun onSurfaceTextureDestroyed(st: SurfaceTexture): Boolean = true
                    override fun onSurfaceTextureUpdated(st: SurfaceTexture) {}
                }
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
