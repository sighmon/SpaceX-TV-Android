package com.sighmon.spacextv.data

import kotlinx.coroutines.CancellationException
import org.json.JSONObject
import java.time.Instant

// Match the hosted X cache's version 5 post identity, including quoted media.
internal fun broadcastFingerprint(
    post: JSONObject,
    link: String,
    media: List<JSONObject>,
    referencedMedia: List<JSONObject>,
): String = buildList {
    add("id:${post.getString("id")}")
    post.optString("text").trim().takeIf { it.isNotEmpty() }?.let { add("t:$it") }
    post.optString("created_at").toInstantOrNull()?.let { add("at:${it.epochSecond}") }
    add("lnk:$link")
    if (media.isNotEmpty()) add("m:${media.fingerprints()}")
    post.objects("referenced_tweets").firstOrNull { it.optString("type") in listOf("quoted", "retweeted") }?.let {
        add("r:${it.optString("type")}:${it.optString("id")}")
    }
    if (referencedMedia.isNotEmpty()) add("rm:${referencedMedia.fingerprints()}")
}.joinToString("|")

private fun JSONObject.objects(key: String): List<JSONObject> {
    val values = optJSONArray(key) ?: return emptyList()
    return (0 until values.length()).mapNotNull { values.optJSONObject(it) }
}

private fun JSONObject.field(key: String) = if (isNull(key)) "" else optString(key)

private fun List<JSONObject>.fingerprints() = map { media ->
    val variants = media.objects("variants").map {
        "${it.field("url")}:${it.field("content_type")}:${it.field("bit_rate")}"
    }.sorted().joinToString(",")
    listOf(media.field("media_key"), media.field("type"), variants, media.field("preview_image_url"),
        media.field("url"), media.field("width"), media.field("height"), media.field("alt_text")).joinToString(":")
}.sorted().joinToString(",")

internal data class BroadcastCheck(
    val stream: String?,
    val thumbnail: String?,
    val live: Boolean?,
    val checked: Instant,
    val expires: Instant,
) {
    val upcoming get() = live == false && stream == null
}

internal fun JSONObject.hostedCheck(postId: String, fingerprint: String): BroadcastCheck? {
    if (optInt("version") != 5) return null
    val entry = optJSONObject("entries")?.optJSONObject("post:$postId") ?: return null
    if (entry.optString("fingerprint") != fingerprint || !entry.optBoolean("hasUsableContent")) return null
    val stream = entry.field("streamURL").ifBlank { null }
    val live = entry.opt("isLive") as? Boolean
    if (stream == null && live != false) return null
    if (stream != null && !stream.startsWith("https://")) return null
    return BroadcastCheck(
        stream, entry.field("thumbnailURL").ifBlank { null }, live,
        entry.optString("lastChecked").toInstantOrNull() ?: return null,
        entry.optString("expiresAt").toInstantOrNull() ?: return null,
    )
}

internal class BroadcastChecks {
    private val checks = mutableMapOf<String, BroadcastCheck>()

    fun clear() = checks.clear()

    fun record(fingerprint: String, result: BroadcastCheck) {
        if ((checks[fingerprint]?.checked ?: Instant.MIN) > result.checked) return
        checks[fingerprint] = result
        if (checks.size > 400) checks.remove(checks.keys.first())
    }

    suspend fun lookup(
        fingerprint: String,
        hosted: BroadcastCheck?,
        now: Instant = Instant.now(),
        probe: suspend () -> ResolvedBroadcast,
    ): BroadcastCheck {
        val previous = listOfNotNull(checks[fingerprint], hosted).maxByOrNull { it.checked }
        if (previous != null && previous.expires > now) {
            record(fingerprint, previous)
            return previous
        }
        val result = try {
            val resolved = probe()
            val ttl = if (resolved.isLive == false) 7 * 86400L else 900L
            BroadcastCheck(resolved.streamUrl, resolved.thumbnailUrl, resolved.isLive, now, now.plusSeconds(ttl))
        } catch (error: CancellationException) {
            throw error
        } catch (_: NotStartedException) {
            BroadcastCheck(null, null, false, now, now.plusSeconds(900))
        } catch (_: Exception) {
            // Preserve a playable result without extending its expiry. A failed
            // probe alone says nothing about whether the broadcast has started.
            if (previous?.stream != null) return previous
            return BroadcastCheck(null, null, null, now, now)
        }
        record(fingerprint, result)
        return checks[fingerprint] ?: result
    }
}
