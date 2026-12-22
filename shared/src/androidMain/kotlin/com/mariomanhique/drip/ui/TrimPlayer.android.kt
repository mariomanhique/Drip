package com.mariomanhique.drip.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay

@Composable
actual fun TrimPlayer(url: String, startMs: Long, endMs: Long, playing: Boolean, modifier: Modifier, muted: Boolean, seekToMs: Long, seekNonce: Int, onTap: (() -> Unit)?, onPosition: (Long) -> Unit) {
    val context = LocalContext.current
    val player = remember(url) {
        ExoPlayer.Builder(context).build().apply { setMediaItem(MediaItem.fromUri(url)); prepare(); playWhenReady = false }
    }
    LaunchedEffect(muted) { player.volume = if (muted) 0f else 1f }
    LaunchedEffect(seekNonce) { if (seekNonce > 0) player.seekTo(seekToMs.coerceIn(startMs, endMs)) }
    LaunchedEffect(player) { while (true) { onPosition(player.currentPosition); delay(50) } }
    DisposableEffect(player) { onDispose { player.release() } }
    LaunchedEffect(startMs) { player.seekTo(startMs) }
    val firstEnd = remember(player) { booleanArrayOf(true) }
    LaunchedEffect(endMs) { if (firstEnd[0]) firstEnd[0] = false else player.seekTo((endMs - 400).coerceAtLeast(startMs)) }
    LaunchedEffect(playing, startMs, endMs) {
        player.playWhenReady = playing
        if (playing) {
            if (player.currentPosition !in startMs until (endMs - 500).coerceAtLeast(startMs + 1)) player.seekTo(startMs)
            while (true) {
                if (player.currentPosition >= endMs || player.currentPosition < startMs) player.seekTo(startMs)
                delay(50)
            }
        }
    }
    AndroidView(
        factory = { PlayerView(it).apply { useController = false; resizeMode = androidx.media3.ui.AspectRatioFrameLayout.RESIZE_MODE_ZOOM; setShutterBackgroundColor(android.graphics.Color.TRANSPARENT); this.player = player } },
        update = { it.player = player },
        modifier = if (onTap != null) modifier.clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { onTap() } else modifier,
    )
}
