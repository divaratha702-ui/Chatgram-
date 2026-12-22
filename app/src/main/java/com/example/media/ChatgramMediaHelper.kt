package com.example.media

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Base64
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.FileProvider
import com.example.MainActivity
import com.example.R
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max

data class PickedFilePayload(
    val fileName: String,
    val mimeType: String,
    val base64: String,
    val sizeBytes: Int
)

data class PickedMediaMeta(
    val fileName: String,
    val mimeType: String,
    val sizeBytes: Long,
    val durationSec: Long,
    val thumbnailBase64: String
)

object ChatgramMediaHelper {

    fun formatFileSize(bytes: Long): String {
        if (bytes <= 0L) return ""
        val kb = 1024.0
        val mb = kb * 1024.0
        val gb = mb * 1024.0
        return when {
            bytes >= gb -> String.format("%.1f GB", bytes / gb)
            bytes >= mb -> String.format("%.1f MB", bytes / mb)
            bytes >= kb -> String.format("%.0f KB", bytes / kb)
            else -> "$bytes B"
        }
    }

    fun openAppSettings(context: Context) {
        val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", context.packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(intent) }
    }

    fun createCameraCaptureUri(context: Context, isVideo: Boolean): Uri {
        val dir = File(context.cacheDir, "camera_media").apply { mkdirs() }
        val ext = if (isVideo) "mp4" else "jpg"
        val file = File(dir, "capture_${System.currentTimeMillis()}.$ext")
        return FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
    }

    fun inspectMediaUri(context: Context, uri: Uri, forceVideo: Boolean = false): Result<PickedMediaMeta> {
        return try {
            val resolver = context.contentResolver
            var displayName = if (forceVideo) "video_${System.currentTimeMillis()}.mp4" else "attachment"
            var sizeBytes = 0L
            resolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                null,
                null,
                null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val nameIdx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (nameIdx >= 0) {
                        val candidate = cursor.getString(nameIdx)?.take(100).orEmpty()
                        if (candidate.isNotBlank()) displayName = candidate
                    }
                    val sizeIdx = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIdx >= 0 && !cursor.isNull(sizeIdx)) {
                        sizeBytes = cursor.getLong(sizeIdx).coerceAtLeast(0L)
                    }
                }
            }
            if (sizeBytes <= 0L) {
                sizeBytes = runCatching {
                    resolver.openAssetFileDescriptor(uri, "r")?.use { it.length } ?: 0L
                }.getOrDefault(0L).coerceAtLeast(0L)
            }
            val rawMime = resolver.getType(uri)?.take(75).orEmpty()
            val mimeType = when {
                rawMime.isNotBlank() -> rawMime
                forceVideo -> "video/mp4"
                displayName.endsWith(".mp4", true) || displayName.endsWith(".mkv", true) || displayName.endsWith(".mov", true) || displayName.endsWith(".3gp", true) -> "video/mp4"
                else -> "application/octet-stream"
            }
            val isVideo = forceVideo || mimeType.startsWith("video/")
            var durationSec = 0L
            var thumbB64 = ""
            if (isVideo) {
                val retriever = MediaMetadataRetriever()
                runCatching {
                    retriever.setDataSource(context, uri)
                    val durMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
                    durationSec = (durMs / 1000L).coerceIn(0L, 86400L)
                    val frame = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                        ?: retriever.frameAtTime
                    if (frame != null) {
                        val scale = minOf(1f, 480f / max(frame.width, frame.height).toFloat())
                        val scaled = if (scale < 1f) {
                            Bitmap.createScaledBitmap(
                                frame,
                                (frame.width * scale).toInt().coerceAtLeast(1),
                                (frame.height * scale).toInt().coerceAtLeast(1),
                                true
                            ).also { if (it != frame) frame.recycle() }
                        } else frame
                        val out = ByteArrayOutputStream()
                        scaled.compress(Bitmap.CompressFormat.JPEG, 70, out)
                        scaled.recycle()
                        val b64 = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                        if (b64.length <= 120_000) thumbB64 = b64
                    }
                }
                runCatching { retriever.release() }
            }
            Result.success(
                PickedMediaMeta(
                    fileName = displayName,
                    mimeType = mimeType,
                    sizeBytes = sizeBytes,
                    durationSec = durationSec,
                    thumbnailBase64 = thumbB64
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openLocalFile(context: Context, file: File, mimeType: String): Result<Unit> {
        return try {
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open ${file.name}"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun decodeBase64ToImageBitmap(base64: String): ImageBitmap? {
        if (base64.isBlank()) return null
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size)?.asImageBitmap()
        } catch (_: Exception) {
            null
        }
    }

    fun compressImageUriToBase64(
        context: Context,
        uri: Uri,
        maxDimension: Int = 720,
        maxBase64Length: Int = 420_000
    ): Result<String> {
        return try {
            val resolver = context.contentResolver
            val boundsOpts = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, boundsOpts)
            }
            val origW = boundsOpts.outWidth.coerceAtLeast(1)
            val origH = boundsOpts.outHeight.coerceAtLeast(1)
            var sampleSize = 1
            while (max(origW, origH) / sampleSize > maxDimension * 2) {
                sampleSize *= 2
            }

            val decodeOpts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            val rawBitmap = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return Result.failure(IllegalStateException("Could not decode selected image."))

            val scale = minOf(
                1f,
                maxDimension.toFloat() / max(rawBitmap.width, rawBitmap.height).toFloat()
            )
            val scaledBitmap = if (scale < 1f) {
                val targetW = (rawBitmap.width * scale).toInt().coerceAtLeast(1)
                val targetH = (rawBitmap.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(rawBitmap, targetW, targetH, true).also {
                    if (it != rawBitmap) rawBitmap.recycle()
                }
            } else {
                rawBitmap
            }

            var quality = 78
            var encoded = ""
            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                scaledBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val candidate = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                encoded = candidate
                if (candidate.length <= maxBase64Length) break
                quality -= 12
            }
            scaledBitmap.recycle()

            if (encoded.isBlank() || encoded.length > 520_000) {
                Result.failure(IllegalArgumentException("Image is too large even after compression. Choose a smaller photo."))
            } else {
                Result.success(encoded)
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun readDocumentUriToBase64(
        context: Context,
        uri: Uri,
        maxRawBytes: Int = 320_000
    ): Result<PickedFilePayload> {
        return try {
            val resolver = context.contentResolver
            var displayName = "attachment"
            resolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                    if (idx >= 0) {
                        displayName = cursor.getString(idx)?.take(100).orEmpty().ifBlank { "attachment" }
                    }
                }
            }
            val mimeType = resolver.getType(uri)?.take(75) ?: "application/octet-stream"
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Could not open selected file."))

            if (bytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Selected file is empty."))
            }
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success(PickedFilePayload(displayName, mimeType, base64, bytes.size))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun openFileFromBase64(
        context: Context,
        fileName: String,
        mimeType: String,
        base64: String
    ): Result<Unit> {
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val safeName = fileName.replace(Regex("[^a-zA-Z0-9._-]"), "_").ifBlank { "attachment.bin" }
            val outDir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
            val outFile = File(outDir, safeName)
            outFile.writeBytes(bytes)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", outFile)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, mimeType.ifBlank { "*/*" })
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(Intent.createChooser(intent, "Open $safeName"))
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}

class VoiceNoteRecorder(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private var startTimeMs: Long = 0L

    fun startRecording(): Result<Unit> {
        return try {
            stopAndDiscard()
            val file = File(context.cacheDir, "voice_${System.currentTimeMillis()}.m4a")
            outputFile = file
            val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioChannels(1)
                setAudioSamplingRate(16000)
                setAudioEncodingBitRate(24000)
                setMaxDuration(45_000)
                setOutputFile(file.absolutePath)
                prepare()
                start()
            }
            recorder = mediaRecorder
            startTimeMs = System.currentTimeMillis()
            Result.success(Unit)
        } catch (e: Exception) {
            stopAndDiscard()
            Result.failure(e)
        }
    }

    fun stopAndEncode(): Result<Pair<String, Long>> {
        return try {
            val activeRecorder = recorder
                ?: return Result.failure(IllegalStateException("Recorder not running"))
            try {
                activeRecorder.stop()
            } catch (_: RuntimeException) {
                // Handle very short press
            } finally {
                activeRecorder.release()
                recorder = null
            }
            val file = outputFile
                ?: return Result.failure(IllegalStateException("No audio recorded"))
            val elapsedSec = ((System.currentTimeMillis() - startTimeMs) / 1000L).coerceIn(1L, 60L)
            val bytes = file.readBytes()
            file.delete()
            outputFile = null
            if (bytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Voice note is empty"))
            }
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            if (base64.length > 520_000) {
                return Result.failure(IllegalArgumentException("Voice note too long for cloud sync (max ~45s)."))
            }
            Result.success(base64 to elapsedSec)
        } catch (e: Exception) {
            stopAndDiscard()
            Result.failure(e)
        }
    }

    fun stopAndDiscard() {
        try {
            recorder?.apply {
                try { stop() } catch (_: Exception) {}
                release()
            }
        } catch (_: Exception) {
        } finally {
            recorder = null
        }
        outputFile?.delete()
        outputFile = null
    }
}

class VoiceNotePlayer(private val context: Context) {
    private var player: MediaPlayer? = null
    private var currentPlayingId: String? = null

    fun togglePlayback(
        messageId: String,
        base64: String,
        onStateChanged: (playingMessageId: String?) -> Unit
    ) {
        if (currentPlayingId == messageId) {
            stop()
            onStateChanged(null)
            return
        }
        stop()
        try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            val tempFile = File(context.cacheDir, "play_$messageId.m4a")
            tempFile.writeBytes(bytes)
            val mediaPlayer = MediaPlayer().apply {
                setDataSource(tempFile.absolutePath)
                prepare()
                setOnCompletionListener {
                    stop()
                    tempFile.delete()
                    onStateChanged(null)
                }
                start()
            }
            player = mediaPlayer
            currentPlayingId = messageId
            onStateChanged(messageId)
        } catch (_: Exception) {
            stop()
            onStateChanged(null)
        }
    }

    fun stop() {
        try {
            player?.apply {
                if (isPlaying) stop()
                release()
            }
        } catch (_: Exception) {
        } finally {
            player = null
            currentPlayingId = null
        }
    }
}

object ChatgramNotificationHelper {
    private const val CHANNEL_MESSAGES = "chatgram_messages"
    private const val CHANNEL_CALLS = "chatgram_calls"
    private const val CHANNEL_BACKGROUND_SYNC = "chatgram_background_sync"

    fun ensureChannels(context: Context) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val nm = context.getSystemService(NotificationManager::class.java) ?: return
            val msgChannel = NotificationChannel(
                CHANNEL_MESSAGES,
                "Chat Messages",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts for new Chato messages and admin requests"
                enableVibration(true)
            }
            val callChannel = NotificationChannel(
                CHANNEL_CALLS,
                "Voice & Video Calls",
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Incoming Chato voice and video calls"
                enableVibration(true)
            }
            val syncChannel = NotificationChannel(
                CHANNEL_BACKGROUND_SYNC,
                "Background Message Alerts",
                NotificationManager.IMPORTANCE_MIN
            ).apply {
                description = "Keeps real-time message and call notifications active outside the app"
                setShowBadge(false)
            }
            nm.createNotificationChannel(msgChannel)
            nm.createNotificationChannel(callChannel)
            nm.createNotificationChannel(syncChannel)
        }
    }

    fun buildSyncNotification(context: Context): Notification {
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            8001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        return NotificationCompat.Builder(context, CHANNEL_BACKGROUND_SYNC)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle("Chato")
            .setContentText("Ready for new messages & calls")
            .setPriority(NotificationCompat.PRIORITY_MIN)
            .setOngoing(true)
            .setSilent(true)
            .setContentIntent(pending)
            .build()
    }

    fun canPostNotifications(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        } else {
            true
        }
    }

    fun showMessageNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setAutoCancel(true)
            .setContentIntent(pending)
        try {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun showCallNotification(
        context: Context,
        callerName: String,
        callType: String
    ) {
        if (!canPostNotifications(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val pending = PendingIntent.getActivity(
            context,
            9001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val label = if (callType == "video") "Incoming Video Call" else "Incoming Voice Call"
        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.mipmap.ic_launcher_round)
            .setContentTitle(label)
            .setContentText("$callerName is calling on Chato")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setAutoCancel(true)
            .setContentIntent(pending)
        try {
            NotificationManagerCompat.from(context).notify(9001, builder.build())
        } catch (_: SecurityException) {
        }
    }
}

object ChatgramBiometricHelper {
    fun isAvailable(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) return false
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            val bm = context.getSystemService(BiometricManager::class.java) ?: return false
            val res = bm.canAuthenticate(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.BIOMETRIC_WEAK or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            res == BiometricManager.BIOMETRIC_SUCCESS
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            @Suppress("DEPRECATION")
            val bm = context.getSystemService(BiometricManager::class.java) ?: return false
            @Suppress("DEPRECATION")
            bm.canAuthenticate() == BiometricManager.BIOMETRIC_SUCCESS
        } else {
            context.packageManager.hasSystemFeature(PackageManager.FEATURE_FINGERPRINT)
        }
    }

    fun authenticate(
        context: Context,
        title: String,
        subtitle: String,
        onSuccess: () -> Unit,
        onError: (String) -> Unit
    ) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.P) {
            onError("Biometric unlock requires Android 9 or higher. Use your PIN.")
            return
        }
        try {
            val executor = ContextCompat.getMainExecutor(context)
            val cancellationSignal = CancellationSignal()
            val builder = BiometricPrompt.Builder(context)
                .setTitle(title)
                .setSubtitle(subtitle)

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                builder.setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                        BiometricManager.Authenticators.BIOMETRIC_WEAK or
                        BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
            } else {
                builder.setNegativeButton("Use PIN", executor) { _, _ ->
                    onError("Enter your Chato PIN instead.")
                }
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                builder.setConfirmationRequired(false)
            }

            val prompt = builder.build()
            prompt.authenticate(
                cancellationSignal,
                executor,
                object : BiometricPrompt.AuthenticationCallback() {
                    override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult?) {
                        onSuccess()
                    }

                    override fun onAuthenticationError(errorCode: Int, errString: CharSequence?) {
                        if (errorCode != BiometricPrompt.BIOMETRIC_ERROR_CANCELED &&
                            errorCode != BiometricPrompt.BIOMETRIC_ERROR_USER_CANCELED
                        ) {
                            onError(errString?.toString().orEmpty().ifBlank { "Biometric verification unavailable." })
                        }
                    }

                    override fun onAuthenticationFailed() {
                        // System prompt keeps listening until succeeded or canceled
                    }
                }
            )
        } catch (e: Exception) {
            onError(e.localizedMessage ?: "Could not start biometric prompt")
        }
    }
}
