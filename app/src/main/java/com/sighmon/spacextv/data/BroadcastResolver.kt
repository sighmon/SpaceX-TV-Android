package com.sighmon.spacextv.data

import org.json.JSONObject
import java.net.URI
import java.net.URLEncoder

class BroadcastResolver(private val http: HttpClient = HttpClient()) {
    private data class XWebConfiguration(
        val bearerToken: String,
        val tweetResultByRestIdQueryId: String?,
    )

    suspend fun resolve(broadcast: Broadcast): ResolvedBroadcast {
        return when (broadcast.sourceKind) {
            SourceKind.HLS -> ResolvedBroadcast(broadcast.title, broadcast.sourceUrl, broadcast.thumbnailUrl, broadcast.isLive)
            SourceKind.YOUTUBE -> throw IllegalStateException("YouTube launch pages open outside the native player.")
            SourceKind.X_BROADCAST -> {
                val stream = broadcast.streamUrl
                if (stream != null) {
                    ResolvedBroadcast(broadcast.title, highestQualityStreamUrl(stream), broadcast.thumbnailUrl, broadcast.isLive)
                } else {
                    val resolved = resolveStatusUrl(broadcast.sourceUrl)
                    resolved.copy(title = broadcast.title, thumbnailUrl = broadcast.thumbnailUrl ?: resolved.thumbnailUrl)
                }
            }
        }
    }

    suspend fun resolveStatusUrl(statusUrl: String): ResolvedBroadcast {
        val broadcastId = xBroadcastId(statusUrl)
        if (broadcastId != null) return xBroadcastStream(broadcastId)

        val body = normalizePageBody(http.getString(statusUrl, userAgentHeaders()))
        val stream = Regex("""https://[^"'<>\s\\]+\.(?:m3u8|mp4)(?:\?[^"'<>\s\\]+)?""", RegexOption.IGNORE_CASE)
            .findAll(body)
            .map { it.value }
            .firstOrNull { it.contains("pscp.tv") || it.substringBefore('?').endsWith(".m3u8") }
            ?: throw IllegalStateException("No playable HLS or MP4 stream was found for this status.")

        return ResolvedBroadcast(null, highestQualityStreamUrl(stream), pageThumbnailUrl(body))
    }

    private suspend fun xBroadcastStream(broadcastId: String): ResolvedBroadcast {
        val webConfiguration = xWebConfiguration()
        val bearer = webConfiguration.bearerToken
        val guest = xGuestToken(bearer)
        try {
            val broadcast = xBroadcast(broadcastId, bearer, guest)
            if (broadcast.hasNotStarted()) {
                throw NotStartedException(notStartedMessage(broadcast.scheduledStart()))
            }
            val mediaKey = broadcast.optString("media_key")
            if (mediaKey.isBlank()) throw IllegalStateException("No playable HLS or MP4 stream was found for this broadcast.")
            val source = xLiveVideoSource(mediaKey, bearer, guest)
            val stream = source.optString("noRedirectPlaybackUrl").ifBlank { source.optString("location") }
            if (stream.isBlank()) throw IllegalStateException("No playable HLS or MP4 stream was found for this broadcast.")
            val thumbnail = bestThumbnailUrl(broadcast)
                ?: source.optString("thumbnail_url").ifBlank { null }
                ?: runCatching { broadcastPageThumbnailUrl(broadcastId) }.getOrNull()
            return ResolvedBroadcast(
                title = broadcast.optString("status").ifBlank { null },
                streamUrl = highestQualityStreamUrl(stream),
                thumbnailUrl = thumbnail,
                isLive = broadcast.runningState(),
            )
        } catch (error: NotStartedException) {
            throw error
        } catch (error: Exception) {
            if (!broadcastId.all { it.isDigit() }) throw error
            return xTweetBroadcastStream(broadcastId, bearer, guest, webConfiguration.tweetResultByRestIdQueryId)
        }
    }

    private suspend fun xTweetBroadcastStream(tweetId: String, bearer: String, guest: String, queryId: String?): ResolvedBroadcast {
        val broadcast = xTweetBroadcast(tweetId, bearer, guest, queryId)
        if (broadcast.hasNotStarted()) {
            throw NotStartedException(notStartedMessage(broadcast.tweetScheduledStart()))
        }
        val mediaKey = broadcast.optString("media_key")
        if (mediaKey.isBlank()) throw IllegalStateException("No playable HLS or MP4 stream was found for this broadcast.")
        val source = xLiveVideoSource(mediaKey, bearer, guest)
        val stream = source.optString("noRedirectPlaybackUrl").ifBlank { source.optString("location") }
        if (stream.isBlank()) throw IllegalStateException("No playable HLS or MP4 stream was found for this broadcast.")
        val thumbnail = broadcast.optString("thumbnail_url").ifBlank { null } ?: source.optString("thumbnail_url").ifBlank { null }
        return ResolvedBroadcast(
            title = broadcast.optString("status").ifBlank { null },
            streamUrl = highestQualityStreamUrl(stream),
            thumbnailUrl = thumbnail,
            isLive = broadcast.runningState(),
        )
    }

    private suspend fun xGuestToken(bearer: String): String {
        val data = http.postBytes(
            "https://api.x.com/1.1/guest/activate.json",
            xWebHeaders(bearer),
        )
        return JSONObject(data.decodeToString()).getString("guest_token")
    }

    private suspend fun xBroadcast(id: String, bearer: String, guest: String): JSONObject {
        val body = http.getString(
            "https://api.x.com/1.1/broadcasts/show.json?ids=$id",
            xWebHeaders(bearer, guest),
        )
        return JSONObject(body).getJSONObject("broadcasts").getJSONObject(id)
    }

    private suspend fun xTweetBroadcast(tweetId: String, bearer: String, guest: String, queryId: String?): JSONObject {
        if (queryId.isNullOrBlank()) throw IllegalStateException("The app could not resolve X web playback credentials.")
        val url = "https://x.com/i/api/graphql/$queryId/TweetResultByRestId" +
            "?variables=${urlEncode(jsonQueryValue(tweetResultVariables(tweetId)))}"
        val body = http.getString(url, xWebHeaders(bearer, guest))
        val bindingValues = tweetBindingValues(body)
        val values = (0 until bindingValues.length()).associate {
            val item = bindingValues.getJSONObject(it)
            item.getString("key") to item.getJSONObject("value")
        }
        return JSONObject().apply {
            values["broadcast_media_key"]?.optString("string_value")?.ifBlank { null }?.let { put("media_key", it) }
            values["broadcast_title"]?.optString("string_value")?.ifBlank { null }?.let { put("status", it) }
            values["broadcast_state"]?.optString("string_value")?.ifBlank { null }?.let { put("state", it) }
            values["broadcast_scheduled_start_time"]?.optString("string_value")?.ifBlank { null }?.let { put("scheduled_start_ms", it) }
            listOf(
                values["broadcast_thumbnail_original"]?.optJSONObject("image_value")?.optString("url"),
                values["broadcast_thumbnail_x_large"]?.optJSONObject("image_value")?.optString("url"),
                values["broadcast_thumbnail"]?.optJSONObject("image_value")?.optString("url"),
                values["broadcast_pre_live_slate_x_large"]?.optJSONObject("image_value")?.optString("url"),
            ).firstOrNull { !it.isNullOrBlank() }?.let { put("thumbnail_url", it) }
        }
    }

    private suspend fun xLiveVideoSource(mediaKey: String, bearer: String, guest: String): JSONObject {
        val body = http.getString(
            "https://api.x.com/1.1/live_video_stream/status/$mediaKey",
            xWebHeaders(bearer, guest),
        )
        return JSONObject(body).getJSONObject("source")
    }

    private suspend fun xWebBearerToken(): String {
        return xWebConfiguration().bearerToken
    }

    private suspend fun xWebConfiguration(): XWebConfiguration {
        val home = http.getString("https://x.com/", userAgentHeaders())
        var bearerToken = webBearerToken(home)
        var tweetResultQueryId = tweetResultByRestIdQueryId(home)
        var candidates = webScriptUrls(home)
        val visited = linkedSetOf<String>()

        while (candidates.isNotEmpty() && visited.size < 15 && (bearerToken == null || tweetResultQueryId == null)) {
            val scriptUrl = candidates.first()
            candidates = candidates.drop(1)
            if (!visited.add(scriptUrl)) continue
            val script = runCatching { http.getString(scriptUrl, userAgentHeaders()) }.getOrNull() ?: continue
            if (bearerToken == null) bearerToken = webBearerToken(script)
            if (tweetResultQueryId == null) tweetResultQueryId = tweetResultByRestIdQueryId(script)
            candidates = nextWebScriptCandidates(webScriptUrls(script, scriptUrl), candidates, visited)
        }

        if (bearerToken == null) throw IllegalStateException("The app could not resolve X web playback credentials.")
        return XWebConfiguration(bearerToken, tweetResultQueryId)
    }

    private fun xWebHeaders(bearer: String, guest: String? = null): Map<String, String> = buildMap {
        put("Authorization", "Bearer $bearer")
        put("x-twitter-client-language", "en")
        put("x-twitter-active-user", "yes")
        guest?.let { put("x-guest-token", it) }
    }

    private fun xBroadcastId(url: String): String? {
        val marker = "/broadcasts/"
        val index = url.indexOf(marker)
        if (index < 0) return null
        return url.substring(index + marker.length).substringBefore('/').substringBefore('?').takeIf { it.isNotBlank() }
    }

    private fun normalizePageBody(body: String): String = body
        .replace("\\/", "/")
        .replace("\\\\u002F", "/")
        .replace("\\u002F", "/")
        .replace("%2F", "/")
        .replace("%3A", ":")
        .replace("%3F", "?")
        .replace("%3D", "=")
        .replace("%26", "&")
        .replace("&amp;", "&")

    private fun pageThumbnailUrl(body: String): String? {
        val patterns = listOf(
            """"og:image"\s+content="([^"]+)"""",
            """"thumbnailUrl"\s*:\s*"([^"]+)"""",
        )
        return patterns.firstNotNullOfOrNull { pattern ->
            Regex(pattern).find(body)?.groupValues?.getOrNull(1)?.replace("\\/", "/")
        }
    }

    internal fun webScriptUrls(body: String, baseUrl: String? = null): List<String> {
        val seen = linkedSetOf<String>()
        Regex("""https://abs\.twimg\.com/(?:responsive-web/client-web|x-web/x-web)/[^"'<>\s`]+\.js\b""")
            .findAll(body)
            .forEach { seen += it.value }
        if (baseUrl != null) {
            Regex("""["'`]((?:\./|\.\./)?(?:assets/)?[^"'<>\s`]+\.js)["'`]""")
                .findAll(body)
                .map { it.groupValues[1] }
                .filter { it.startsWith("./") || it.startsWith("../") || it.startsWith("assets/") }
                .forEach { relative -> resolveWebScriptUrl(relative, baseUrl)?.let { seen += it } }
        }
        return prioritizeWebScripts(seen.toList())
    }

    private fun webBearerToken(body: String): String? {
        val patterns = listOf("""Bearer ([A-Za-z0-9%._-]+)""", """["'`](AAAAAAAA[A-Za-z0-9%._-]+)["'`]""")
        return patterns.firstNotNullOfOrNull { Regex(it).find(body)?.groupValues?.getOrNull(1) }
    }

    internal fun tweetResultByRestIdQueryId(body: String): String? =
        Regex("""queryId:"([^"]+)",operationName:"TweetResultByRestId"""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""operationName:"TweetResultByRestId",queryId:"([^"]+)"""").find(body)?.groupValues?.getOrNull(1)
            ?: Regex("""[{,]id:["'`]([^"'`]{1,80})["'`][^"'`]{0,80}name:["'`]TweetResultByRestId["'`]""").find(body)?.groupValues?.getOrNull(1)

    private fun resolveWebScriptUrl(relative: String, baseUrl: String): String? {
        return runCatching {
            if (relative.startsWith("assets/")) {
                URI(xWebPackageRoot(baseUrl)).resolve(relative).toString()
            } else {
                URI(baseUrl).resolve(relative).toString()
            }
        }.getOrNull()
    }

    private fun xWebPackageRoot(url: String): String {
        val uri = URI(url)
        val path = uri.path
        val rootPath = if (path.contains("/assets/")) {
            path.substringBefore("/assets/") + "/"
        } else {
            path.substringBeforeLast('/', "") + "/"
        }
        return URI(uri.scheme, uri.authority, rootPath, null, null).toString()
    }

    private fun prioritizeWebScripts(urls: List<String>): List<String> =
        urls.distinct().sortedWith(compareBy<String> { webScriptPriority(it) }.thenBy { it })

    private fun webScriptPriority(url: String): Int {
        val name = url.substringAfterLast('/')
        return when {
            name.startsWith("guest-token-") -> 0
            name.startsWith("startup-") && !name.startsWith("startup-vendor") -> 1
            name.startsWith("main.") -> 2
            name.startsWith("entry-") || name.contains("entry-client") -> 3
            name.contains("prefetch-tweet-result") || name.contains("TweetResultByRestId") -> 4
            else -> 9
        }
    }

    internal fun nextWebScriptCandidates(discovered: List<String>, queued: List<String>, visited: Set<String>): List<String> {
        val fresh = discovered.filterNot { it in visited }.distinct()
        if (fresh.size <= 8) {
            val front = prioritizeWebScripts(fresh)
            val back = queued.filterNot { it in visited || it in front }
            // Stable sorting keeps small-module imports ahead of equal-priority backlog.
            return (front + back).sortedBy(::webScriptPriority)
        }
        val interesting = fresh.filter { webScriptPriority(it) <= 4 }
        val tail = prioritizeWebScripts(fresh.filter { webScriptPriority(it) > 4 }).take(5)
        return (prioritizeWebScripts(interesting + queued) + tail).distinct().filterNot { it in visited }
    }

    internal fun tweetResultVariables(tweetId: String): Map<String, Any> = mapOf(
        "restId" to tweetId,
        "withFocalTweet" to true,
    ) + tweetResultRelayVariables

    internal fun tweetBindingValues(body: String): org.json.JSONArray {
        val data = JSONObject(body).optJSONObject("data")
        val result = (data?.optJSONObject("tweetResult") ?: data?.optJSONObject("tweet_result_by_rest_id"))
            ?.optJSONObject("result")
        return result?.optJSONObject("card")?.optJSONObject("legacy")?.optJSONArray("binding_values")
            ?: throw IllegalStateException("No playable HLS or MP4 stream was found for this broadcast.")
    }

    private fun jsonQueryValue(value: Map<String, Any>): String = JSONObject(value).toString()

    private fun urlEncode(value: String): String = URLEncoder.encode(value, "UTF-8")

    private suspend fun broadcastPageThumbnailUrl(broadcastId: String): String? {
        val body = normalizePageBody(http.getString("https://x.com/i/broadcasts/$broadcastId", userAgentHeaders()))
        return pageThumbnailUrl(body)
    }

    private fun bestThumbnailUrl(broadcast: JSONObject): String? {
        val direct = listOf(
            "image_url_original",
            "image_url_large",
            "image_url_medium",
            "image_url",
            "image_url_small",
            "thumbnail_url_large",
            "thumbnail_url_medium",
            "thumbnail_url",
            "thumbnail_url_small",
            "pre_live_slate_url",
        ).firstNotNullOfOrNull { key -> broadcast.optString(key).ifBlank { null } }
        if (direct != null) return direct
        val widths = broadcast.optJSONObject("image_x_sizes") ?: return null
        return widths.keys().asSequence()
            .mapNotNull { key -> key.toIntOrNull()?.let { it to widths.optString(key) } }
            .filter { it.second.isNotBlank() }
            .maxByOrNull { it.first }
            ?.second
    }

    private suspend fun highestQualityStreamUrl(url: String): String {
        // Keep HLS playback on the master playlist. Signed variant URLs can expire during long sessions.
        return url
    }
}

internal class NotStartedException(message: String) : IllegalStateException(message)

private val tweetResultRelayVariables: Map<String, Any> = mapOf(
    "__relay_internal__pv__xclientsfeaturesappviewerisloggedinrelayprovider" to false,
    "__relay_internal__pv__xclientsfeaturestweetcomponentsgrokanalyzepostrelayprovider" to false,
    "__relay_internal__pv__xclientsfeaturestranslationnoteautotranslationenabledrelayprovider" to false,
    "__relay_internal__pv__xclientsfeaturestranslationgroktranslatedpostenabledrelayprovider" to false,
    "__relay_internal__pv__sportspostcontextenabledrelayprovider" to false,
)

internal fun JSONObject.runningState(): Boolean? =
    (opt("state") as? String)?.takeIf { it.isNotBlank() }?.equals("running", ignoreCase = true)

private fun JSONObject.hasNotStarted(): Boolean = when (optString("state").lowercase()) {
    "not_started", "pre_published" -> true
    else -> false
}

private fun JSONObject.scheduledStart(): java.time.Instant? {
    val raw = opt("scheduled_start_ms") ?: return null
    val millis = when (raw) {
        is Number -> raw.toLong()
        is String -> raw.toLongOrNull()
        else -> null
    } ?: return null
    return java.time.Instant.ofEpochMilli(millis)
}

private fun JSONObject.tweetScheduledStart(): java.time.Instant? = scheduledStart()

private fun notStartedMessage(scheduledStart: java.time.Instant?): String {
    if (scheduledStart == null) return "This livestream has not started yet. Check back closer to the scheduled start time."
    return if (scheduledStart.isAfter(java.time.Instant.now())) {
        "Live coverage is scheduled to start $scheduledStart."
    } else {
        "Live coverage was scheduled for $scheduledStart and should begin soon."
    }
}
