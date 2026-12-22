package com.example.media

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale
import java.util.concurrent.TimeUnit

enum class ReelCategory(val label: String, val query: String) {
    TRENDING("Trending", "#shorts trending india"),
    TAMIL("Tamil", "#shorts tamil"),
    COMEDY("Comedy", "#shorts comedy"),
    MUSIC("Music", "#shorts music"),
    GAMING("Gaming", "#shorts gaming"),
    TECH("Tech", "#shorts tech"),
    CRICKET("Cricket", "#shorts cricket"),
    SAVED("Saved", "")
}

data class YouTubeReelItem(
    val videoId: String,
    val title: String,
    val channelTitle: String,
    val description: String = "",
    val thumbnailUrl: String,
    val viewCount: Long = 0L,
    val likeCount: Long = 0L,
    val durationSeconds: Int = 0
) {
    val shortsUrl: String get() = "https://www.youtube.com/shorts/$videoId"
    val watchUrl: String get() = "https://www.youtube.com/watch?v=$videoId"

    val formattedViews: String get() = formatCompactCount(viewCount)
    val formattedLikes: String get() = formatCompactCount(likeCount)
    val formattedDuration: String
        get() {
            if (durationSeconds <= 0) return "Short"
            val mins = durationSeconds / 60
            val secs = durationSeconds % 60
            return String.format(Locale.US, "%d:%02d", mins, secs)
        }
}

data class YouTubeReelsPage(
    val items: List<YouTubeReelItem>,
    val nextPageToken: String?
)

object YouTubeReelsRepository {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .build()
    }

    private const val PREFS_NAME = "chato_reels_prefs"
    private const val KEY_LIKED_IDS = "liked_reel_ids"
    private const val KEY_SAVED_REELS = "saved_reels_json"

    fun hasConfiguredApiKey(): Boolean {
        val key = BuildConfig.YOUTUBE_API_KEY.trim()
        return key.isNotEmpty() && key != "MY_YOUTUBE_API_KEY"
    }

    suspend fun fetchShorts(
        query: String,
        pageToken: String? = null,
        maxResults: Int = 15
    ): Result<YouTubeReelsPage> = withContext(Dispatchers.IO) {
        val apiKey = BuildConfig.YOUTUBE_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == "MY_YOUTUBE_API_KEY") {
            return@withContext Result.failure(
                IllegalStateException("YouTube API key not configured. Add YOUTUBE_API_KEY in GitHub Actions Secrets or AI Studio Secrets.")
            )
        }

        val effectiveQuery = query.trim().ifBlank { ReelCategory.TRENDING.query }
            .let { q -> if (q.contains("short", ignoreCase = true)) q else "$q #shorts" }

        try {
            val searchUrlBuilder = "https://www.googleapis.com/youtube/v3/search".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet")
                .addQueryParameter("type", "video")
                .addQueryParameter("q", effectiveQuery)
                .addQueryParameter("videoDuration", "short")
                .addQueryParameter("videoEmbeddable", "true")
                .addQueryParameter("safeSearch", "moderate")
                .addQueryParameter("regionCode", "IN")
                .addQueryParameter("maxResults", maxResults.coerceIn(5, 25).toString())
                .addQueryParameter("key", apiKey)
            if (!pageToken.isNullOrBlank()) {
                searchUrlBuilder.addQueryParameter("pageToken", pageToken)
            }

            val searchReq = Request.Builder().url(searchUrlBuilder.build()).get().build()
            val searchBody = client.newCall(searchReq).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException(parseYouTubeError(resp.code, raw)))
                }
                raw
            }

            val searchJson = JSONObject(searchBody)
            val nextToken = searchJson.optString("nextPageToken").takeIf { it.isNotBlank() }
            val searchItems = searchJson.optJSONArray("items") ?: JSONArray()

            val fallbackMap = linkedMapOf<String, YouTubeReelItem>()
            val orderedIds = mutableListOf<String>()

            for (i in 0 until searchItems.length()) {
                val item = searchItems.optJSONObject(i) ?: continue
                val idObj = item.optJSONObject("id") ?: continue
                val videoId = idObj.optString("videoId").trim()
                if (videoId.isBlank()) continue
                val snippet = item.optJSONObject("snippet") ?: continue
                val title = decodeHtmlEntities(snippet.optString("title")).ifBlank { "YouTube Short" }
                val channel = decodeHtmlEntities(snippet.optString("channelTitle")).ifBlank { "YouTube Creator" }
                val desc = decodeHtmlEntities(snippet.optString("description"))
                val thumbUrl = extractBestThumbnail(snippet.optJSONObject("thumbnails"), videoId)

                orderedIds.add(videoId)
                fallbackMap[videoId] = YouTubeReelItem(
                    videoId = videoId,
                    title = title,
                    channelTitle = channel,
                    description = desc,
                    thumbnailUrl = thumbUrl
                )
            }

            if (orderedIds.isEmpty()) {
                return@withContext Result.success(YouTubeReelsPage(emptyList(), nextToken))
            }

            val videosUrl = "https://www.googleapis.com/youtube/v3/videos".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet,contentDetails,statistics,status")
                .addQueryParameter("id", orderedIds.joinToString(","))
                .addQueryParameter("key", apiKey)
                .build()

            val detailsBody = client.newCall(Request.Builder().url(videosUrl).get().build()).execute().use { resp ->
                if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
            }

            if (detailsBody.isBlank()) {
                return@withContext Result.success(
                    YouTubeReelsPage(orderedIds.mapNotNull { fallbackMap[it] }, nextToken)
                )
            }

            val detailsJson = JSONObject(detailsBody)
            val detailItems = detailsJson.optJSONArray("items") ?: JSONArray()
            val enriched = mutableListOf<YouTubeReelItem>()
            val shortFirst = mutableListOf<YouTubeReelItem>()

            for (i in 0 until detailItems.length()) {
                val obj = detailItems.optJSONObject(i) ?: continue
                val videoId = obj.optString("id").trim()
                if (videoId.isBlank()) continue
                val status = obj.optJSONObject("status")
                if (status != null && !status.optBoolean("embeddable", true)) {
                    continue
                }
                val snippet = obj.optJSONObject("snippet")
                val stats = obj.optJSONObject("statistics")
                val content = obj.optJSONObject("contentDetails")

                val durationSec = parseIsoDurationSeconds(content?.optString("duration").orEmpty())
                val base = fallbackMap[videoId]
                val title = decodeHtmlEntities(snippet?.optString("title").orEmpty())
                    .ifBlank { base?.title ?: "YouTube Short" }
                val channel = decodeHtmlEntities(snippet?.optString("channelTitle").orEmpty())
                    .ifBlank { base?.channelTitle ?: "YouTube Creator" }
                val desc = decodeHtmlEntities(snippet?.optString("description").orEmpty())
                    .ifBlank { base?.description.orEmpty() }
                val thumb = extractBestThumbnail(snippet?.optJSONObject("thumbnails"), videoId)
                val views = stats?.optString("viewCount")?.toLongOrNull() ?: 0L
                val likes = stats?.optString("likeCount")?.toLongOrNull() ?: 0L

                val item = YouTubeReelItem(
                    videoId = videoId,
                    title = title,
                    channelTitle = channel,
                    description = desc,
                    thumbnailUrl = thumb,
                    viewCount = views,
                    likeCount = likes,
                    durationSeconds = durationSec
                )
                if (durationSec in 1..95) {
                    shortFirst.add(item)
                } else {
                    enriched.add(item)
                }
            }

            val finalList = (shortFirst + enriched).ifEmpty {
                orderedIds.mapNotNull { fallbackMap[it] }
            }
            Result.success(YouTubeReelsPage(finalList, nextToken))
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun loadLikedIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        return prefs.getStringSet(KEY_LIKED_IDS, emptySet())?.toSet() ?: emptySet()
    }

    fun persistLikedIds(context: Context, ids: Set<String>) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putStringSet(KEY_LIKED_IDS, ids)
            .apply()
    }

    fun loadSavedReels(context: Context): List<YouTubeReelItem> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SAVED_REELS, null).orEmpty()
        if (raw.isBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val vid = obj.optString("videoId")
                    if (vid.isBlank()) continue
                    add(
                        YouTubeReelItem(
                            videoId = vid,
                            title = obj.optString("title"),
                            channelTitle = obj.optString("channelTitle"),
                            description = obj.optString("description"),
                            thumbnailUrl = obj.optString("thumbnailUrl")
                                .ifBlank { "https://i.ytimg.com/vi/$vid/hqdefault.jpg" },
                            viewCount = obj.optLong("viewCount", 0L),
                            likeCount = obj.optLong("likeCount", 0L),
                            durationSeconds = obj.optInt("durationSeconds", 0)
                        )
                    )
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun persistSavedReels(context: Context, items: List<YouTubeReelItem>) {
        val arr = JSONArray()
        items.take(80).forEach { item ->
            arr.put(
                JSONObject().apply {
                    put("videoId", item.videoId)
                    put("title", item.title)
                    put("channelTitle", item.channelTitle)
                    put("description", item.description)
                    put("thumbnailUrl", item.thumbnailUrl)
                    put("viewCount", item.viewCount)
                    put("likeCount", item.likeCount)
                    put("durationSeconds", item.durationSeconds)
                }
            )
        }
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_SAVED_REELS, arr.toString())
            .apply()
    }

    fun extractYouTubeVideoId(text: String): String? {
        if (text.isBlank()) return null
        val patterns = listOf(
            Regex("""(?:https?://)?(?:www\.|m\.)?youtube\.com/shorts/([A-Za-z0-9_-]{11})"""),
            Regex("""(?:https?://)?(?:www\.|m\.)?youtube\.com/watch\?[^\s]*v=([A-Za-z0-9_-]{11})"""),
            Regex("""(?:https?://)?youtu\.be/([A-Za-z0-9_-]{11})""")
        )
        for (regex in patterns) {
            val match = regex.find(text)
            val id = match?.groupValues?.getOrNull(1)
            if (!id.isNullOrBlank()) return id
        }
        return null
    }

    private fun extractBestThumbnail(thumbs: JSONObject?, videoId: String): String {
        if (thumbs != null) {
            val keys = listOf("maxres", "standard", "high", "medium", "default")
            for (k in keys) {
                val url = thumbs.optJSONObject(k)?.optString("url").orEmpty()
                if (url.isNotBlank()) return url
            }
        }
        return "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }

    private fun parseYouTubeError(code: Int, rawBody: String): String {
        val message = try {
            JSONObject(rawBody).optJSONObject("error")?.optString("message").orEmpty()
        } catch (_: Exception) {
            ""
        }
        return when {
            message.contains("API key not valid", ignoreCase = true) ->
                "Invalid YouTube API Key. Please check YOUTUBE_API_KEY in AI Studio Secrets."
            message.contains("quota", ignoreCase = true) ->
                "Daily YouTube API quota exceeded. Try again tomorrow."
            message.contains("has not been used", ignoreCase = true) ||
                message.contains("disabled", ignoreCase = true) ->
                "YouTube Data API v3 is not enabled for this API key."
            code == 403 || code == 400 ->
                message.ifBlank { "YouTube API request rejected ($code). Verify your API key." }
            else ->
                message.ifBlank { "Could not load YouTube Reels (HTTP $code)." }
        }
    }

    private fun parseIsoDurationSeconds(iso: String): Int {
        if (iso.isBlank()) return 0
        val regex = Regex("""PT(?:(\d+)H)?(?:(\d+)M)?(?:(\d+)S)?""")
        val match = regex.matchEntire(iso.trim()) ?: return 0
        val hours = match.groupValues[1].toIntOrNull() ?: 0
        val mins = match.groupValues[2].toIntOrNull() ?: 0
        val secs = match.groupValues[3].toIntOrNull() ?: 0
        return hours * 3600 + mins * 60 + secs
    }

    private fun decodeHtmlEntities(input: String): String {
        return input
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .trim()
    }
}

fun formatCompactCount(count: Long): String {
    return when {
        count <= 0L -> ""
        count >= 1_000_000_000L -> String.format(Locale.US, "%.1fB", count / 1_000_000_000.0).replace(".0B", "B")
        count >= 1_000_000L -> String.format(Locale.US, "%.1fM", count / 1_000_000.0).replace(".0M", "M")
        count >= 1_000L -> String.format(Locale.US, "%.1fK", count / 1_000.0).replace(".0K", "K")
        else -> count.toString()
    }
}
