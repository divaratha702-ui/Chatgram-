package com.example.media

import android.content.Context
import com.example.BuildConfig
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.ConnectionPool
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone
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

private data class QueryVariant(
    val query: String,
    val order: String,
    val daysBack: Int?
)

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
    val nextPageToken: String?,
    val effectiveQueryUsed: String
)

object YouTubeReelsRepository {

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectionPool(ConnectionPool(5, 3, TimeUnit.MINUTES))
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(12, TimeUnit.SECONDS)
            .build()
    }

    private const val PREFS_NAME = "chato_reels_prefs"
    private const val KEY_LIKED_IDS = "liked_reel_ids"
    private const val KEY_SAVED_REELS = "saved_reels_json"
    private const val KEY_SEEN_IDS = "seen_reel_ids_json"
    private const val KEY_DATA_SAVER = "reels_data_saver_enabled"
    private const val KEY_VARIANT_PREFIX = "cat_variant_"
    private const val MAX_SEEN_HISTORY = 400

    private val categoryVariants: Map<ReelCategory, List<QueryVariant>> = mapOf(
        ReelCategory.TRENDING to listOf(
            QueryVariant("#shorts trending india viral", "relevance", 30),
            QueryVariant("#shorts trending reels india", "viewCount", 45),
            QueryVariant("#shorts viral videos india", "relevance", 60),
            QueryVariant("#shorts entertainment india", "viewCount", 30),
            QueryVariant("#shorts trending india", "relevance", null)
        ),
        ReelCategory.TAMIL to listOf(
            QueryVariant("#shorts tamil trending", "relevance", 30),
            QueryVariant("#shorts tamil reels", "viewCount", 45),
            QueryVariant("#shorts tamil comedy viral", "relevance", 60),
            QueryVariant("#shorts kollywood reels", "viewCount", 45),
            QueryVariant("#shorts tamil", "relevance", null)
        ),
        ReelCategory.COMEDY to listOf(
            QueryVariant("#shorts comedy funny", "relevance", 30),
            QueryVariant("#shorts tamil comedy", "viewCount", 60),
            QueryVariant("#shorts funny memes viral", "relevance", 45),
            QueryVariant("#shorts standup comedy", "viewCount", 90),
            QueryVariant("#shorts comedy", "relevance", null)
        ),
        ReelCategory.MUSIC to listOf(
            QueryVariant("#shorts tamil songs status", "relevance", 45),
            QueryVariant("#shorts trending music", "viewCount", 45),
            QueryVariant("#shorts bgm aesthetic", "relevance", 60),
            QueryVariant("#shorts anirudh ar rahman", "viewCount", 90),
            QueryVariant("#shorts music", "relevance", null)
        ),
        ReelCategory.GAMING to listOf(
            QueryVariant("#shorts gaming viral", "relevance", 30),
            QueryVariant("#shorts bgmi freefire", "viewCount", 60),
            QueryVariant("#shorts gta5 gaming", "relevance", 60),
            QueryVariant("#shorts gaming clips", "viewCount", 45),
            QueryVariant("#shorts gaming", "relevance", null)
        ),
        ReelCategory.TECH to listOf(
            QueryVariant("#shorts tech gadgets tips", "relevance", 45),
            QueryVariant("#shorts smartphone tricks", "viewCount", 60),
            QueryVariant("#shorts ai tools tech", "relevance", 45),
            QueryVariant("#shorts tech tamil", "viewCount", 90),
            QueryVariant("#shorts tech", "relevance", null)
        ),
        ReelCategory.CRICKET to listOf(
            QueryVariant("#shorts cricket viral", "relevance", 30),
            QueryVariant("#shorts ipl cricket", "viewCount", 90),
            QueryVariant("#shorts dhoni kohli rohit", "relevance", 60),
            QueryVariant("#shorts cricket highlights", "viewCount", 60),
            QueryVariant("#shorts cricket", "relevance", null)
        )
    )

    fun hasConfiguredApiKey(): Boolean {
        val key = BuildConfig.YOUTUBE_API_KEY.trim()
        return key.isNotEmpty() && key != "MY_YOUTUBE_API_KEY"
    }

    suspend fun fetchFreshCategoryShorts(
        context: Context,
        category: ReelCategory,
        dataSaver: Boolean,
        excludeIds: Set<String> = emptySet(),
        pageToken: String? = null,
        lockedQuery: String? = null
    ): Result<YouTubeReelsPage> = withContext(Dispatchers.IO) {
        val variant = if (pageToken == null && lockedQuery == null) {
            nextVariantForCategory(context, category)
        } else {
            QueryVariant(lockedQuery ?: category.query, "relevance", null)
        }
        fetchShortsInternal(
            context = context,
            query = variant.query,
            order = variant.order,
            daysBack = variant.daysBack,
            dataSaver = dataSaver,
            excludeIds = excludeIds,
            pageToken = pageToken
        )
    }

    suspend fun fetchShorts(
        context: Context? = null,
        query: String,
        pageToken: String? = null,
        dataSaver: Boolean = false,
        excludeIds: Set<String> = emptySet()
    ): Result<YouTubeReelsPage> = withContext(Dispatchers.IO) {
        fetchShortsInternal(
            context = context,
            query = query,
            order = if (pageToken == null) "relevance" else "relevance",
            daysBack = null,
            dataSaver = dataSaver,
            excludeIds = excludeIds,
            pageToken = pageToken
        )
    }

    private fun fetchShortsInternal(
        context: Context?,
        query: String,
        order: String,
        daysBack: Int?,
        dataSaver: Boolean,
        excludeIds: Set<String>,
        pageToken: String?
    ): Result<YouTubeReelsPage> {
        val apiKey = BuildConfig.YOUTUBE_API_KEY.trim()
        if (apiKey.isEmpty() || apiKey == "MY_YOUTUBE_API_KEY") {
            return Result.failure(
                IllegalStateException("YouTube API key not configured. Add YOUTUBE_API_KEY in GitHub Actions Secrets or AI Studio Secrets.")
            )
        }

        val effectiveQuery = query.trim().ifBlank { ReelCategory.TRENDING.query }
            .let { q -> if (q.contains("short", ignoreCase = true)) q else "$q #shorts" }

        val maxResults = if (dataSaver) 7 else 12
        val seenHistory = context?.let { loadSeenIds(it) } ?: emptySet()
        val combinedExcluded = seenHistory + excludeIds

        return try {
            var currentToken = pageToken
            val accumulatedFresh = mutableListOf<YouTubeReelItem>()
            val accumulatedFallback = mutableListOf<YouTubeReelItem>()
            var attempts = 0

            while (attempts < 2) {
                attempts++
                val pageResult = executeSearchAndDetails(
                    apiKey = apiKey,
                    effectiveQuery = effectiveQuery,
                    order = order,
                    daysBack = if (currentToken == null) daysBack else null,
                    dataSaver = dataSaver,
                    maxResults = maxResults,
                    pageToken = currentToken
                ).getOrElse { err ->
                    if (accumulatedFresh.isNotEmpty()) {
                        return Result.success(
                            YouTubeReelsPage(
                                items = diversifyChannels(accumulatedFresh),
                                nextPageToken = currentToken,
                                effectiveQueryUsed = effectiveQuery
                            )
                        )
                    }
                    return Result.failure(err)
                }

                currentToken = pageResult.nextPageToken
                accumulatedFallback.addAll(pageResult.items)

                val unseenItems = pageResult.items.filter { it.videoId !in combinedExcluded }
                accumulatedFresh.addAll(unseenItems)

                if (accumulatedFresh.size >= 4 || currentToken.isNullOrBlank()) {
                    break
                }
            }

            val finalItems = if (accumulatedFresh.isNotEmpty()) {
                diversifyChannels(accumulatedFresh.distinctBy { it.videoId })
            } else {
                // If user has watched every top result across retries, shuffle fallback so order stays fresh
                diversifyChannels(
                    accumulatedFallback
                        .distinctBy { it.videoId }
                        .filterNot { it.videoId in excludeIds }
                        .shuffled()
                )
            }

            Result.success(
                YouTubeReelsPage(
                    items = finalItems,
                    nextPageToken = currentToken,
                    effectiveQueryUsed = effectiveQuery
                )
            )
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun executeSearchAndDetails(
        apiKey: String,
        effectiveQuery: String,
        order: String,
        daysBack: Int?,
        dataSaver: Boolean,
        maxResults: Int,
        pageToken: String?
    ): Result<YouTubeReelsPage> {
        val searchUrlBuilder = "https://www.googleapis.com/youtube/v3/search".toHttpUrl().newBuilder()
            .addQueryParameter("part", "snippet")
            .addQueryParameter("type", "video")
            .addQueryParameter("q", effectiveQuery)
            .addQueryParameter("videoDuration", "short")
            .addQueryParameter("videoEmbeddable", "true")
            .addQueryParameter("safeSearch", "moderate")
            .addQueryParameter("regionCode", "IN")
            .addQueryParameter("order", order)
            .addQueryParameter("maxResults", maxResults.coerceIn(5, 20).toString())
            .addQueryParameter(
                "fields",
                "nextPageToken,items(id/videoId,snippet(title,channelTitle,thumbnails/high/url,thumbnails/medium/url))"
            )
            .addQueryParameter("key", apiKey)

        if (!pageToken.isNullOrBlank()) {
            searchUrlBuilder.addQueryParameter("pageToken", pageToken)
        } else if (daysBack != null && daysBack > 0) {
            searchUrlBuilder.addQueryParameter("publishedAfter", isoDaysAgo(daysBack))
        }

        val searchReq = Request.Builder().url(searchUrlBuilder.build()).get().build()
        val searchBody = client.newCall(searchReq).execute().use { resp ->
            val raw = resp.body?.string().orEmpty()
            if (!resp.isSuccessful) {
                return Result.failure(IllegalStateException(parseYouTubeError(resp.code, raw)))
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
            val thumbUrl = extractBestThumbnail(snippet.optJSONObject("thumbnails"), videoId, dataSaver)

            orderedIds.add(videoId)
            fallbackMap[videoId] = YouTubeReelItem(
                videoId = videoId,
                title = title,
                channelTitle = channel,
                thumbnailUrl = thumbUrl
            )
        }

        if (orderedIds.isEmpty()) {
            return Result.success(YouTubeReelsPage(emptyList(), nextToken, effectiveQuery))
        }

        val videosUrl = "https://www.googleapis.com/youtube/v3/videos".toHttpUrl().newBuilder()
            .addQueryParameter("part", "snippet,contentDetails,statistics,status")
            .addQueryParameter("id", orderedIds.joinToString(","))
            .addQueryParameter(
                "fields",
                "items(id,snippet(title,channelTitle,thumbnails/standard/url,thumbnails/high/url,thumbnails/medium/url),contentDetails(duration,definition),statistics(viewCount,likeCount),status/embeddable)"
            )
            .addQueryParameter("key", apiKey)
            .build()

        val detailsBody = client.newCall(Request.Builder().url(videosUrl).get().build()).execute().use { resp ->
            if (resp.isSuccessful) resp.body?.string().orEmpty() else ""
        }

        if (detailsBody.isBlank()) {
            return Result.success(
                YouTubeReelsPage(orderedIds.mapNotNull { fallbackMap[it] }, nextToken, effectiveQuery)
            )
        }

        val detailsJson = JSONObject(detailsBody)
        val detailItems = detailsJson.optJSONArray("items") ?: JSONArray()
        val hdPopular = mutableListOf<YouTubeReelItem>()
        val hdStandard = mutableListOf<YouTubeReelItem>()
        val otherShort = mutableListOf<YouTubeReelItem>()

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
            val isHd = content?.optString("definition").equals("hd", ignoreCase = true)
            val base = fallbackMap[videoId]
            val title = decodeHtmlEntities(snippet?.optString("title").orEmpty())
                .ifBlank { base?.title ?: "YouTube Short" }
            val channel = decodeHtmlEntities(snippet?.optString("channelTitle").orEmpty())
                .ifBlank { base?.channelTitle ?: "YouTube Creator" }
            val thumb = extractBestThumbnail(snippet?.optJSONObject("thumbnails"), videoId, dataSaver)
            val views = stats?.optString("viewCount")?.toLongOrNull() ?: 0L
            val likes = stats?.optString("likeCount")?.toLongOrNull() ?: 0L

            val item = YouTubeReelItem(
                videoId = videoId,
                title = title,
                channelTitle = channel,
                thumbnailUrl = thumb,
                viewCount = views,
                likeCount = likes,
                durationSeconds = durationSec
            )
            if (durationSec in 1..95) {
                if (isHd && views >= 5_000L) {
                    hdPopular.add(item)
                } else if (isHd) {
                    hdStandard.add(item)
                } else {
                    otherShort.add(item)
                }
            } else if (isHd) {
                otherShort.add(item)
            }
        }

        val finalList = (hdPopular + hdStandard + otherShort).ifEmpty {
            orderedIds.mapNotNull { fallbackMap[it] }
        }
        return Result.success(YouTubeReelsPage(finalList, nextToken, effectiveQuery))
    }

    private fun nextVariantForCategory(context: Context, category: ReelCategory): QueryVariant {
        val variants = categoryVariants[category].orEmpty()
        if (variants.isEmpty()) return QueryVariant(category.query, "relevance", null)
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val key = "$KEY_VARIANT_PREFIX${category.name}"
        val prevIdx = prefs.getInt(key, -1)
        val nextIdx = (prevIdx + 1) % variants.size
        prefs.edit().putInt(key, nextIdx).apply()
        return variants[nextIdx]
    }

    private fun diversifyChannels(items: List<YouTubeReelItem>): List<YouTubeReelItem> {
        if (items.size <= 2) return items
        val remaining = items.toMutableList()
        val result = mutableListOf<YouTubeReelItem>()
        while (remaining.isNotEmpty()) {
            val lastChannel = result.lastOrNull()?.channelTitle
            val pickIdx = remaining.indexOfFirst { it.channelTitle != lastChannel }
            val chosen = if (pickIdx >= 0) remaining.removeAt(pickIdx) else remaining.removeAt(0)
            result.add(chosen)
        }
        return result
    }

    fun loadDataSaverEnabled(context: Context): Boolean {
        return context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getBoolean(KEY_DATA_SAVER, false)
    }

    fun persistDataSaverEnabled(context: Context, enabled: Boolean) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putBoolean(KEY_DATA_SAVER, enabled)
            .apply()
    }

    fun loadSeenIds(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SEEN_IDS, null).orEmpty()
        if (raw.isBlank()) return emptySet()
        return try {
            val arr = JSONArray(raw)
            buildSet {
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank()) add(id)
                }
            }
        } catch (_: Exception) {
            emptySet()
        }
    }

    fun markReelSeen(context: Context, videoId: String) {
        val clean = videoId.trim()
        if (clean.isBlank()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val raw = prefs.getString(KEY_SEEN_IDS, null).orEmpty()
        val list = mutableListOf<String>()
        if (raw.isNotBlank()) {
            runCatching {
                val arr = JSONArray(raw)
                for (i in 0 until arr.length()) {
                    val id = arr.optString(i)
                    if (id.isNotBlank() && id != clean) list.add(id)
                }
            }
        }
        list.add(clean)
        val trimmed = if (list.size > MAX_SEEN_HISTORY) list.takeLast(MAX_SEEN_HISTORY) else list
        val out = JSONArray()
        trimmed.forEach { out.put(it) }
        prefs.edit().putString(KEY_SEEN_IDS, out.toString()).apply()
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

    private fun extractBestThumbnail(thumbs: JSONObject?, videoId: String, dataSaver: Boolean): String {
        if (thumbs != null) {
            val keys = if (dataSaver) {
                listOf("high", "medium", "default")
            } else {
                listOf("standard", "high", "medium", "default")
            }
            for (k in keys) {
                val url = thumbs.optJSONObject(k)?.optString("url").orEmpty()
                if (url.isNotBlank()) return url
            }
        }
        return "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"
    }

    private fun isoDaysAgo(days: Int): String {
        val ms = System.currentTimeMillis() - days * 86_400_000L
        val sdf = SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.US)
        sdf.timeZone = TimeZone.getTimeZone("UTC")
        return sdf.format(Date(ms))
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
