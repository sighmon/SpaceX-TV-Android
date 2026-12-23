package com.sighmon.spacextv.ui

// One instance per media item. HLS refreshes its timeline throughout playback.
internal class PlaybackStart {
    private var handled = false

    fun initialSeekMs(live: Boolean, seekable: Boolean, durationMs: Long, defaultMs: Long): Long? {
        if (handled || !live || !seekable) return null
        val start = liveStartMs(durationMs, defaultMs) ?: return null
        handled = true
        return start
    }
}

// Some event playlists explicitly start at zero. Respect normal HLS hold-back
// positions, but avoid starting a long-running event at the first segment.
internal fun liveStartMs(durationMs: Long, defaultMs: Long): Long? {
    if (durationMs <= 0 || defaultMs < 0) return null
    if (defaultMs == 0L && durationMs > 10_000) return durationMs - 6_000
    return if (durationMs - defaultMs > 30_000) durationMs - 6_000 else defaultMs
}

internal fun canGoLive(positionMs: Long, liveStartMs: Long?): Boolean =
    liveStartMs != null && liveStartMs - positionMs > 5_000
