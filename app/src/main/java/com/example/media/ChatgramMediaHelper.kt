package com.example.media

import android.Manifest
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.ClipData
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.Matrix
import android.graphics.Paint
import android.hardware.biometrics.BiometricManager
import android.hardware.biometrics.BiometricPrompt
import android.media.ExifInterface
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.os.CancellationSignal
import android.os.Environment
import android.provider.MediaStore
import android.provider.OpenableColumns
import android.provider.Settings
import android.util.Base64
import android.webkit.MimeTypeMap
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
import java.io.FileInputStream
import java.io.FileOutputStream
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

    fun resolveMimeType(fileName: String, rawMime: String): String {
        val cleanRaw = rawMime.trim().lowercase()
        if (cleanRaw.isNotBlank() && cleanRaw != "application/octet-stream" && cleanRaw != "*/*") {
            return rawMime.trim()
        }
        val ext = fileName.substringAfterLast('.', "").lowercase()
        if (ext.isNotBlank()) {
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext)?.let { return it }
            when (ext) {
                "mkv" -> return "video/x-matroska"
                "mp4", "m4v" -> return "video/mp4"
                "mov" -> return "video/quicktime"
                "3gp" -> return "video/3gpp"
                "webm" -> return "video/webm"
                "pdf" -> return "application/pdf"
                "jpg", "jpeg" -> return "image/jpeg"
                "png" -> return "image/png"
                "webp" -> return "image/webp"
                "gif" -> return "image/gif"
                "mp3" -> return "audio/mpeg"
                "m4a" -> return "audio/mp4"
                "wav" -> return "audio/wav"
                "txt", "log", "md" -> return "text/plain"
                "json" -> return "application/json"
                "csv" -> return "text/csv"
                "zip" -> return "application/zip"
                "apk" -> return "application/vnd.android.package-archive"
            }
        }
        return cleanRaw.ifBlank { "application/octet-stream" }
    }

    fun ensureFileNameWithExtension(
        fileName: String,
        mimeType: String,
        fallbackBase: String = "attachment"
    ): String {
        val sanitized = fileName
            .replace(Regex("[^a-zA-Z0-9._-]"), "_")
            .trim('_')
            .ifBlank { fallbackBase }
        val extPart = sanitized.substringAfterLast('.', "")
        val hasValidExt = sanitized.contains('.') && extPart.length in 1..6 && extPart.all { it.isLetterOrDigit() }
        if (hasValidExt) return sanitized
        val resolvedMime = resolveMimeType(sanitized, mimeType)
        val ext = MimeTypeMap.getSingleton().getExtensionFromMimeType(resolvedMime)
            ?: when {
                resolvedMime.startsWith("video/") -> "mp4"
                resolvedMime == "image/png" -> "png"
                resolvedMime == "image/webp" -> "webp"
                resolvedMime.startsWith("image/") -> "jpg"
                resolvedMime == "application/pdf" -> "pdf"
                resolvedMime.startsWith("text/") -> "txt"
                resolvedMime.startsWith("audio/") -> "m4a"
                resolvedMime == "application/zip" -> "zip"
                else -> "bin"
            }
        return "$sanitized.$ext"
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
            val inferredMime = resolveMimeType(displayName, if (forceVideo && rawMime.isBlank()) "video/mp4" else rawMime)
            val mimeType = if (forceVideo && !inferredMime.startsWith("video/")) "video/mp4" else inferredMime
            val finalName = ensureFileNameWithExtension(
                fileName = displayName,
                mimeType = mimeType,
                fallbackBase = if (forceVideo) "video_${System.currentTimeMillis()}" else "attachment"
            )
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
                    fileName = finalName,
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
            if (!file.exists() || file.length() <= 0L) {
                return Result.failure(IllegalStateException("File not ready or empty."))
            }
            val resolved = resolveMimeType(file.name, mimeType)
            val intentMime = if (resolved == "application/octet-stream") "*/*" else resolved
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, intentMime)
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Open ${file.name}").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun shareLocalFile(context: Context, file: File, mimeType: String): Result<Unit> {
        return try {
            if (!file.exists() || file.length() <= 0L) {
                return Result.failure(IllegalStateException("File not ready or empty."))
            }
            val resolved = resolveMimeType(file.name, mimeType)
            val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = resolved
                putExtra(Intent.EXTRA_STREAM, uri)
                clipData = ClipData.newRawUri(file.name, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            val chooser = Intent.createChooser(intent, "Share ${file.name}").apply {
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(chooser)
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun saveFileToDownloads(
        context: Context,
        sourceFile: File,
        displayName: String,
        mimeType: String
    ): Result<String> {
        return try {
            if (!sourceFile.exists() || sourceFile.length() <= 0L) {
                return Result.failure(IllegalStateException("Source file is missing or empty."))
            }
            val resolvedMime = resolveMimeType(displayName.ifBlank { sourceFile.name }, mimeType)
            val finalName = ensureFileNameWithExtension(
                fileName = displayName.ifBlank { sourceFile.name },
                mimeType = resolvedMime
            )
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                val resolver = context.contentResolver
                val values = ContentValues().apply {
                    put(MediaStore.Downloads.DISPLAY_NAME, finalName)
                    put(MediaStore.Downloads.MIME_TYPE, resolvedMime)
                    put(MediaStore.Downloads.RELATIVE_PATH, "${Environment.DIRECTORY_DOWNLOADS}/Chato")
                    put(MediaStore.Downloads.IS_PENDING, 1)
                }
                val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values)
                    ?: return Result.failure(IllegalStateException("Could not create file in Downloads."))
                try {
                    resolver.openOutputStream(uri)?.use { out ->
                        FileInputStream(sourceFile).use { input ->
                            input.copyTo(out)
                        }
                    } ?: throw IllegalStateException("Could not write to Downloads.")
                    values.clear()
                    values.put(MediaStore.Downloads.IS_PENDING, 0)
                    resolver.update(uri, values, null, null)
                } catch (e: Exception) {
                    runCatching { resolver.delete(uri, null, null) }
                    throw e
                }
                Result.success("Downloads/Chato/$finalName")
            } else {
                val dir = File(
                    context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS) ?: context.filesDir,
                    "Chato"
                ).apply { mkdirs() }
                val dest = File(dir, finalName)
                FileInputStream(sourceFile).use { input ->
                    FileOutputStream(dest).use { out ->
                        input.copyTo(out)
                    }
                }
                Result.success(dest.absolutePath)
            }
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

    fun decodeFileToImageBitmap(file: File, maxDimension: Int = 1800): ImageBitmap? {
        if (!file.exists() || file.length() <= 0L) return null
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeFile(file.absolutePath, bounds)
            val w = bounds.outWidth
            val h = bounds.outHeight
            if (w <= 0 || h <= 0) return null
            var sample = 1
            while (max(w, h) / sample > maxDimension) {
                sample *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sample }
            BitmapFactory.decodeFile(file.absolutePath, opts)?.asImageBitmap()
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

    fun decodeUriToOrientedBitmap(
        context: Context,
        uri: Uri,
        maxDimension: Int = 1600
    ): Result<Bitmap> {
        return try {
            val resolver = context.contentResolver
            val orientation = runCatching {
                resolver.openInputStream(uri)?.use { stream ->
                    ExifInterface(stream).getAttributeInt(
                        ExifInterface.TAG_ORIENTATION,
                        ExifInterface.ORIENTATION_NORMAL
                    )
                } ?: ExifInterface.ORIENTATION_NORMAL
            }.getOrDefault(ExifInterface.ORIENTATION_NORMAL)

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
            val raw = resolver.openInputStream(uri)?.use { stream ->
                BitmapFactory.decodeStream(stream, null, decodeOpts)
            } ?: return Result.failure(IllegalStateException("Could not decode selected image."))

            val exifMatrix = Matrix().apply {
                when (orientation) {
                    ExifInterface.ORIENTATION_ROTATE_90 -> postRotate(90f)
                    ExifInterface.ORIENTATION_ROTATE_180 -> postRotate(180f)
                    ExifInterface.ORIENTATION_ROTATE_270 -> postRotate(270f)
                    ExifInterface.ORIENTATION_FLIP_HORIZONTAL -> postScale(-1f, 1f)
                    ExifInterface.ORIENTATION_FLIP_VERTICAL -> postScale(1f, -1f)
                    ExifInterface.ORIENTATION_TRANSPOSE -> {
                        postRotate(90f)
                        postScale(-1f, 1f)
                    }
                    ExifInterface.ORIENTATION_TRANSVERSE -> {
                        postRotate(270f)
                        postScale(-1f, 1f)
                    }
                }
            }

            val oriented = if (!exifMatrix.isIdentity) {
                Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, exifMatrix, true).also {
                    if (it != raw) raw.recycle()
                }
            } else {
                raw
            }

            val scale = minOf(1f, maxDimension.toFloat() / max(oriented.width, oriented.height).toFloat())
            val finalBmp = if (scale < 1f) {
                val tw = (oriented.width * scale).toInt().coerceAtLeast(1)
                val th = (oriented.height * scale).toInt().coerceAtLeast(1)
                Bitmap.createScaledBitmap(oriented, tw, th, true).also {
                    if (it != oriented) oriented.recycle()
                }
            } else {
                oriented
            }
            Result.success(finalBmp)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun renderWallpaperCropToBase64(
        source: Bitmap,
        viewportWidthPx: Int,
        viewportHeightPx: Int,
        userScale: Float,
        panOffsetX: Float,
        panOffsetY: Float,
        brightnessAdjust: Float = 0f,
        maxOutputDim: Int = 1080,
        maxBase64Length: Int = 390_000
    ): Result<String> {
        return try {
            val vw = viewportWidthPx.coerceAtLeast(360).toFloat()
            val vh = viewportHeightPx.coerceAtLeast(640).toFloat()
            val bw = source.width.coerceAtLeast(1).toFloat()
            val bh = source.height.coerceAtLeast(1).toFloat()

            val baseScale = maxOf(vw / bw, vh / bh)
            val safeScale = userScale.coerceIn(1f, 4f)
            val totalScale = baseScale * safeScale
            val maxPanX = ((bw * totalScale - vw) / 2f).coerceAtLeast(0f)
            val maxPanY = ((bh * totalScale - vh) / 2f).coerceAtLeast(0f)
            val clampedX = panOffsetX.coerceIn(-maxPanX, maxPanX)
            val clampedY = panOffsetY.coerceIn(-maxPanY, maxPanY)

            val outScale = minOf(1f, maxOutputDim.toFloat() / max(vw, vh))
            val outW = (vw * outScale).toInt().coerceAtLeast(180)
            val outH = (vh * outScale).toInt().coerceAtLeast(320)

            val outBitmap = Bitmap.createBitmap(outW, outH, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(outBitmap)
            val matrix = Matrix().apply {
                postTranslate(-bw / 2f, -bh / 2f)
                postScale(totalScale * outScale, totalScale * outScale)
                postTranslate(outW / 2f + clampedX * outScale, outH / 2f + clampedY * outScale)
            }
            val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
            val shift = brightnessAdjust.coerceIn(-0.45f, 0.45f) * 255f
            if (kotlin.math.abs(shift) > 0.5f) {
                paint.colorFilter = ColorMatrixColorFilter(
                    ColorMatrix(
                        floatArrayOf(
                            1f, 0f, 0f, 0f, shift,
                            0f, 1f, 0f, 0f, shift,
                            0f, 0f, 1f, 0f, shift,
                            0f, 0f, 0f, 1f, 0f
                        )
                    )
                )
            }
            canvas.drawBitmap(source, matrix, paint)

            var quality = 84
            var encoded = ""
            while (quality >= 35) {
                val out = ByteArrayOutputStream()
                outBitmap.compress(Bitmap.CompressFormat.JPEG, quality, out)
                val candidate = Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
                encoded = candidate
                if (candidate.length <= maxBase64Length) break
                quality -= 10
            }
            outBitmap.recycle()

            if (encoded.isBlank() || encoded.length > 445_000) {
                Result.failure(IllegalArgumentException("Wallpaper image too large. Try zooming less or a smaller photo."))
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
            val rawMime = resolver.getType(uri)?.take(75).orEmpty()
            val mimeType = resolveMimeType(displayName, rawMime)
            val finalName = ensureFileNameWithExtension(displayName, mimeType)
            val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Could not open selected file."))

            if (bytes.isEmpty()) {
                return Result.failure(IllegalArgumentException("Selected file is empty."))
            }
            val base64 = Base64.encodeToString(bytes, Base64.NO_WRAP)
            Result.success(PickedFilePayload(finalName, mimeType, base64, bytes.size))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun materializeBase64ToFile(
        context: Context,
        messageId: String,
        fileName: String,
        mimeType: String,
        base64: String
    ): Result<File> {
        return try {
            val bytes = Base64.decode(base64, Base64.DEFAULT)
            if (bytes.isEmpty()) {
                return Result.failure(IllegalStateException("Attachment data is empty."))
            }
            val resolvedMime = resolveMimeType(fileName, mimeType)
            val safeName = ensureFileNameWithExtension(fileName, resolvedMime)
            val outDir = File(context.cacheDir, "shared_docs").apply { mkdirs() }
            val outFile = File(outDir, "${messageId.ifBlank { "doc" }}_$safeName")
            if (!outFile.exists() || outFile.length() != bytes.size.toLong()) {
                outFile.writeBytes(bytes)
            }
            Result.success(outFile)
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
        return materializeBase64ToFile(
            context = context,
            messageId = "inline_${fileName.hashCode()}",
            fileName = fileName,
            mimeType = mimeType,
            base64 = base64
        ).fold(
            onSuccess = { outFile -> openLocalFile(context, outFile, mimeType) },
            onFailure = { Result.failure(it) }
        )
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
    const val EXTRA_OPEN_CHAT_ID = "open_chat_id"
    private const val CHANNEL_MESSAGES = "chatgram_messages"
    private const val CHANNEL_CALLS = "chatgram_calls"
    private const val CHANNEL_BACKGROUND_SYNC = "chatgram_background_sync"
    private const val BRAND_ACCENT_COLOR = 0xFF000000.toInt()

    @Volatile
    private var cachedBrandIcon: Bitmap? = null

    private fun loadBrandLargeIcon(context: Context): Bitmap? {
        cachedBrandIcon?.let { if (!it.isRecycled) return it }
        return runCatching {
            val raw = BitmapFactory.decodeResource(context.resources, R.drawable.chatgram_brand_logo)
                ?: return null
            val scaled = Bitmap.createScaledBitmap(raw, 192, 192, true)
            if (scaled !== raw) raw.recycle()
            cachedBrandIcon = scaled
            scaled
        }.getOrNull()
    }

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
            .setSmallIcon(R.drawable.ic_stat_chato)
            .setColor(BRAND_ACCENT_COLOR)
            .setLargeIcon(loadBrandLargeIcon(context))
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

    fun areAppNotificationsEffectivelyEnabled(context: Context): Boolean {
        if (!canPostNotifications(context)) return false
        return runCatching {
            NotificationManagerCompat.from(context).areNotificationsEnabled()
        }.getOrDefault(true)
    }

    fun openNotificationSettings(context: Context) {
        val packageName = context.packageName
        val appNotifIntent = Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
            putExtra(Settings.EXTRA_APP_PACKAGE, packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val fallbackIntent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
            data = Uri.fromParts("package", packageName, null)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching {
            context.startActivity(appNotifIntent)
        }.onFailure {
            runCatching { context.startActivity(fallbackIntent) }
        }
    }

    fun showMessageNotification(
        context: Context,
        notificationId: Int,
        title: String,
        body: String,
        chatId: String? = null
    ) {
        if (!areAppNotificationsEffectivelyEnabled(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!chatId.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_CHAT_ID, chatId)
            }
        }
        val pending = PendingIntent.getActivity(
            context,
            notificationId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val builder = NotificationCompat.Builder(context, CHANNEL_MESSAGES)
            .setSmallIcon(R.drawable.ic_stat_chato)
            .setColor(BRAND_ACCENT_COLOR)
            .setLargeIcon(loadBrandLargeIcon(context))
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_MESSAGE)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setOnlyAlertOnce(false)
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
        callType: String,
        chatId: String? = null
    ) {
        if (!areAppNotificationsEffectivelyEnabled(context)) return
        ensureChannels(context)
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            if (!chatId.isNullOrBlank()) {
                putExtra(EXTRA_OPEN_CHAT_ID, chatId)
            }
        }
        val pending = PendingIntent.getActivity(
            context,
            9001,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val label = if (callType == "video") "Incoming Video Call" else "Incoming Voice Call"
        val builder = NotificationCompat.Builder(context, CHANNEL_CALLS)
            .setSmallIcon(R.drawable.ic_stat_chato)
            .setColor(BRAND_ACCENT_COLOR)
            .setLargeIcon(loadBrandLargeIcon(context))
            .setContentTitle(label)
            .setContentText("$callerName is calling on Chato")
            .setPriority(NotificationCompat.PRIORITY_MAX)
            .setCategory(NotificationCompat.CATEGORY_CALL)
            .setDefaults(NotificationCompat.DEFAULT_ALL)
            .setWhen(System.currentTimeMillis())
            .setShowWhen(true)
            .setOnlyAlertOnce(false)
            .setAutoCancel(true)
            .setContentIntent(pending)
        try {
            NotificationManagerCompat.from(context).notify(9001, builder.build())
        } catch (_: SecurityException) {
        }
    }

    fun cancelCallNotification(context: Context) {
        runCatching {
            NotificationManagerCompat.from(context).cancel(9001)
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
