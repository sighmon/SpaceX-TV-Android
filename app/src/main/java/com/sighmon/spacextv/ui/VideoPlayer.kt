package com.sighmon.spacextv.ui

import android.view.View
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.media3.common.AudioAttributes
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import com.sighmon.spacextv.data.ResolvedBroadcast
import kotlinx.coroutines.delay

@androidx.annotation.OptIn(UnstableApi::class)
@Composable
internal fun VideoPlayer(
    stream: ResolvedBroadcast,
    onPlaybackStarted: () -> Unit,
    onPlaybackEnded: () -> Unit,
    onLiveChanged: (Boolean) -> Unit,
    onFailure: (String) -> Unit,
) = key(stream.streamUrl) {
    val context = LocalContext.current
    val started by rememberUpdatedState(onPlaybackStarted)
    val ended by rememberUpdatedState(onPlaybackEnded)
    val liveChanged by rememberUpdatedState(onLiveChanged)
    val failed by rememberUpdatedState(onFailure)
    var controlsVisible by remember { mutableStateOf(false) }
    var behind by remember { mutableStateOf(false) }
    var liveFocused by remember { mutableStateOf(false) }
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setAudioAttributes(AudioAttributes.DEFAULT, true)
            setHandleAudioBecomingNoisy(true)
        }
    }

    DisposableEffect(player) {
        val listener = object : Player.Listener {
            private val start = PlaybackStart()
            private var recovering = false

            override fun onTimelineChanged(timeline: Timeline, reason: Int) {
                if (reason != Player.TIMELINE_CHANGE_REASON_SOURCE_UPDATE || timeline.isEmpty) return
                val window = timeline.getWindow(0, Timeline.Window())
                if (window.isPlaceholder) return
                val live = window.isLive && window.isDynamic
                liveChanged(live)
                start.initialSeekMs(live, window.isSeekable, window.durationMs, window.defaultPositionMs)
                    ?.let { player.seekTo(it) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) recovering = false
                if (playbackState == Player.STATE_ENDED) ended()
            }

            override fun onRenderedFirstFrame() = started()

            override fun onPlayerError(error: PlaybackException) {
                if (!recovering && error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                    recovering = true
                    player.seekToLivePosition()
                    player.prepare()
                } else {
                    failed("Couldn’t play this stream. Please reopen it or refresh the broadcasts.")
                }
            }
        }
        player.addListener(listener)
        val item = MediaItem.Builder().setUri(stream.streamUrl).apply {
            // Some live CDN endpoints have no file extension.
            val path = stream.streamUrl.substringBefore('?')
            if (stream.isLive == true && !path.endsWith(".mp4", ignoreCase = true)) {
                setMimeType(MimeTypes.APPLICATION_M3U8)
            }
        }.build()
        player.setMediaItem(item)
        player.prepare()
        onDispose {
            player.removeListener(listener)
            player.release()
        }
    }
    var resume by remember { mutableStateOf(true) }
    LifecycleStartEffect(player) {
        player.playWhenReady = resume
        onStopOrDispose {
            resume = player.playWhenReady
            player.pause()
        }
    }
    LaunchedEffect(controlsVisible) {
        while (controlsVisible) {
            behind = canGoLive(player.currentPosition, player.livePosition())
            delay(500)
        }
    }
    Box(Modifier.fillMaxSize()) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = {
                PlayerView(it).apply {
                    this.player = player
                    keepScreenOn = true
                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    setControllerVisibilityListener(PlayerView.ControllerVisibilityListener { visibility ->
                        controlsVisible = visibility == View.VISIBLE
                    })
                    requestFocus()
                }
            },
            update = { it.controllerShowTimeoutMs = if (liveFocused) 0 else 3_000 },
            onRelease = { it.player = null },
        )
        if (controlsVisible && behind) {
            DisposableEffect(Unit) { onDispose { liveFocused = false } }
            TvButton(
                text = "Go Live",
                onClick = {
                    player.seekToLivePosition()
                    player.play()
                },
                modifier = Modifier.align(Alignment.TopEnd).padding(24.dp).onFocusChanged { liveFocused = it.hasFocus },
            )
        }
    }
}

private fun Player.livePosition(): Long? {
    if (!isCurrentMediaItemLive || !isCurrentMediaItemDynamic || !isCurrentMediaItemSeekable) return null
    val window = currentTimeline.getWindow(currentMediaItemIndex, Timeline.Window())
    return liveStartMs(window.durationMs, window.defaultPositionMs)
}

private fun Player.seekToLivePosition() {
    val position = livePosition()
    if (position == null) seekToDefaultPosition() else seekTo(position)
}
